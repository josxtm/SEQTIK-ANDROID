"""Contract-only offline probe. No runtime, network, MIDI, audio or product imports."""
import hashlib, json, re
from pathlib import Path

class Reject(ValueError): pass
def require(ok, code):
    if not ok: raise Reject(code)
def unique(pairs):
    out={}
    for k,v in pairs:
        require(k not in out, "DUPLICATE_KEY")
        out[k]=v
    return out
def parse(raw):
    require(len(raw)<=262144,"SIZE")
    try:
        return json.loads(raw, object_pairs_hook=unique,
                          parse_constant=lambda x: (_ for _ in ()).throw(Reject("NONFINITE")))
    except (UnicodeError, json.JSONDecodeError, RecursionError) as e:
        raise Reject("JSON") from e
def digest(raw): return hashlib.sha256(raw).hexdigest()
def keys(x,wanted):
    require(type(x) is dict and set(x)==set(wanted),"FIELDS")
def token(x):
    require(type(x) is str and re.fullmatch(r"[a-z0-9][a-z0-9._-]{0,95}",x) is not None,"ID")
def sha(x):
    require(type(x) is str and re.fullmatch("[0-9a-f]{64}",x) and x!="0"*64,"HASH")
def revision(x):
    require(type(x) is int and 0<=x<=2**53-1,"REVISION")
def enum(x, options, code):
    require(type(x) is str and x in options,code)
def clean(x):
    require(type(x) is str and 0<len(x)<=160 and not any(ord(c)<32 for c in x),"TEXT")
FAMILIES={"drum","bass","lead","pad","pluck","keys","strings","wind","texture","fx","unknown"}
LEVELS={"DOCUMENTED","SOURCE_ONLY","SYNTHETIC"}
RIGHTS={"REVIEW_REQUIRED","RESTRICTED","DOCUMENTED"}
def load_catalog(raw, expected_sha):
    sha(expected_sha);require(digest(raw)==expected_sha,"CATALOG_HASH")
    d=parse(raw);keys(d,["schema","scope","revision","records"])
    require(d["schema"]=="sqst.catalog-preview/v1" and d["scope"]=="SYNTHETIC_ONLY","SCOPE")
    revision(d["revision"])
    require(type(d["records"]) is list and 0<len(d["records"])<=512,"COUNT")
    table={}
    for r in d["records"]:
        keys(r,["id","name","version","imageSha256","imageKind","rights","evidence","sounds","transferProfile"])
        token(r["id"]);clean(r["name"]);clean(r["version"])
        require(r["id"].startswith("fixture-"),"FIXTURE_ID")
        require(r["id"] not in table,"DUPLICATE_FIRMWARE")
        if r["imageSha256"] is not None:sha(r["imageSha256"])
        enum(r["imageKind"],{"FWSC","APP_WASM","UNKNOWN"},"IMAGE_KIND")
        enum(r["rights"],RIGHTS,"EVIDENCE_RIGHTS");enum(r["evidence"],LEVELS,"EVIDENCE_RIGHTS")
        if r["transferProfile"] is not None:token(r["transferProfile"])
        require(type(r["sounds"]) is list and len(r["sounds"])<=128,"SOUND_COUNT")
        sounds=set()
        for s in r["sounds"]:
            keys(s,["id","label","family","patchRef","evidence"])
            token(s["id"]);clean(s["label"])
            require(s["id"] not in sounds,"DUPLICATE_SOUND");sounds.add(s["id"])
            enum(s["family"],FAMILIES,"SOUND_EVIDENCE");enum(s["evidence"],LEVELS,"SOUND_EVIDENCE")
            # This lab cannot claim a real patch locator.
            require(s["patchRef"] is None,"PATCH_UNVERIFIED")
        table[r["id"]]=r
    return table
def inspect_selection(raw_catalog, trusted_sha, project, req):
    # project is a trusted immutable view of Project Core on the control thread.
    keys(project,["id","revision","tracks"])
    token(project["id"]); revision(project["revision"])
    require(type(project["tracks"]) is list,"TRACKS")
    for t in project["tracks"]:token(t)
    require(len(set(project["tracks"]))==len(project["tracks"]),"TRACKS")
    keys(req,["schema","projectId","revision","trackId","catalogSha256","firmwareId","soundId"])
    require(req["schema"]=="sqst.selection-preview/v1","SCOPE")
    require(req["projectId"]==project["id"] and req["revision"]==project["revision"] and type(req["revision"]) is int,"STALE_PROJECT")
    require(req["trackId"] in project["tracks"],"UNKNOWN_TRACK")
    require(req["catalogSha256"]==trusted_sha,"STALE_CATALOG")
    token(req["firmwareId"]);token(req["soundId"])
    rows=load_catalog(raw_catalog,trusted_sha)
    require(req["firmwareId"] in rows,"UNKNOWN_FIRMWARE")
    f=rows[req["firmwareId"]]
    sound=next((x for x in f["sounds"] if x["id"]==req["soundId"]),None)
    require(sound is not None,"UNKNOWN_SOUND")
    return {"state":"PREVIEW_ONLY","projectId":project["id"],"revision":project["revision"],
            "trackId":req["trackId"],"catalogSha256":trusted_sha,"firmwareId":f["id"],"version":f["version"],
            "imageSha256":f["imageSha256"],"soundId":sound["id"],"family":sound["family"],
            "patchRef":None,"transferProfile":f["transferProfile"],"rights":f["rights"],
            "evidence":sound["evidence"],"playable":False,"exportable":False,
            "confidence":None,"selection":"BLOCKED_FOR_SELECTION"}
if __name__=="__main__":
    raw=(Path(__file__).parent/"fixtures/catalog.json").read_bytes()
    print(json.dumps(load_catalog(raw,digest(raw)),indent=2))
