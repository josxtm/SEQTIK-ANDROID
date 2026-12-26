import copy,json,unittest
from pathlib import Path
from contract_probe import *

class ContractTest(unittest.TestCase):
    def setUp(self):
        self.raw=(Path(__file__).parent/"fixtures/catalog.json").read_bytes()
        self.pin=digest(self.raw)
        self.doc=parse(self.raw)
        self.project={"id":"sqst-synthetic-h21","revision":4,"tracks":["track-a","track-b"]}
        self.req={"schema":"sqst.selection-preview/v1","projectId":self.project["id"],
                  "revision":4,"trackId":"track-a","catalogSha256":self.pin,"firmwareId":"fixture-alpha","soundId":"bass-a"}
    def run_req(self,**changes):
        return inspect_selection(self.raw,self.pin,self.project,dict(self.req,**changes))
    def bad_doc(self,change,code):
        d=copy.deepcopy(self.doc);change(d);r=json.dumps(d).encode()
        with self.assertRaisesRegex(Reject,code):load_catalog(r,digest(r))
    def test_preview(self):
        a=copy.deepcopy(self.project);o=self.run_req()
        self.assertEqual(self.project,a);self.assertEqual(o["state"],"PREVIEW_ONLY")
        self.assertFalse(o["playable"]);self.assertFalse(o["exportable"]);self.assertIsNone(o["confidence"])
    def test_determinism(self):self.assertEqual(self.run_req(),self.run_req())
    def test_separate_track(self):self.assertEqual(self.run_req(trackId="track-b")["trackId"],"track-b")
    def test_stale_revision(self):
        with self.assertRaisesRegex(Reject,"STALE_PROJECT"):self.run_req(revision=3)
    def test_stale_project(self):
        with self.assertRaisesRegex(Reject,"STALE_PROJECT"):self.run_req(projectId="wrong")
    def test_bool_revision(self):
        self.project["revision"]=1
        with self.assertRaisesRegex(Reject,"STALE_PROJECT"):self.run_req(revision=True)
    def test_unknown_track(self):
        with self.assertRaisesRegex(Reject,"UNKNOWN_TRACK"):self.run_req(trackId="wrong")
    def test_stale_catalog(self):
        with self.assertRaisesRegex(Reject,"STALE_CATALOG"):self.run_req(catalogSha256="a"*64)
    def test_altered_raw(self):
        with self.assertRaisesRegex(Reject,"CATALOG_HASH"):load_catalog(self.raw+b" ",self.pin)
    def test_duplicate_key(self):
        r=b'{"schema":"x","schema":"y"}'
        with self.assertRaisesRegex(Reject,"DUPLICATE_KEY"):load_catalog(r,digest(r))
    def test_nonfinite(self):
        r=b'{"revision":NaN}'
        with self.assertRaisesRegex(Reject,"NONFINITE"):load_catalog(r,digest(r))
    def test_limit(self):
        r=b"x"*262145
        with self.assertRaisesRegex(Reject,"SIZE"):load_catalog(r,digest(r))
    def test_live_scope(self):self.bad_doc(lambda d:d.update(scope="REAL"),"SCOPE")
    def test_fake_capability(self):self.bad_doc(lambda d:d["records"][0].update(playable=True),"FIELDS")
    def test_duplicate_firmware(self):self.bad_doc(lambda d:d["records"].append(d["records"][0]),"DUPLICATE_FIRMWARE")
    def test_duplicate_sound(self):self.bad_doc(lambda d:d["records"][0]["sounds"].append(d["records"][0]["sounds"][0]),"DUPLICATE_SOUND")
    def test_unverified_patch(self):self.bad_doc(lambda d:d["records"][0]["sounds"][0].update(patchRef="arbitrary"),"PATCH_UNVERIFIED")
    def test_zero_sha(self):self.bad_doc(lambda d:d["records"][0].update(imageSha256="0"*64),"HASH")
    def test_bad_path(self):self.bad_doc(lambda d:d["records"][0].update(transferProfile="../bad"),"ID")
    def test_unknown_firmware(self):
        with self.assertRaisesRegex(Reject,"UNKNOWN_FIRMWARE"):self.run_req(firmwareId="unknown")
    def test_cross_sound(self):
        with self.assertRaisesRegex(Reject,"UNKNOWN_SOUND"):self.run_req(soundId="drum-b")
    def test_transfer_not_authority(self):
        r=self.run_req(firmwareId="fixture-beta",soundId="drum-b")
        self.assertEqual(r["transferProfile"],"fixture-transfer");self.assertFalse(r["exportable"]);self.assertFalse(r["playable"])
    def test_rights_do_not_grant_execute(self):
        d=copy.deepcopy(self.doc);d["records"][0]["rights"]="DOCUMENTED"
        raw=json.dumps(d).encode(); pin=digest(raw)
        r=inspect_selection(raw,pin,self.project,dict(self.req,catalogSha256=pin))
        self.assertFalse(r["playable"])
    def test_no_unknown_req(self):
        with self.assertRaisesRegex(Reject,"FIELDS"):self.run_req(execute=True)
    def test_malformed_json(self):
        r=b"{ malformed"
        with self.assertRaisesRegex(Reject,"JSON"):load_catalog(r,digest(r))
    def test_type_confusion(self):self.bad_doc(lambda d:d["records"][0].update(rights=[]),"EVIDENCE_RIGHTS")
    def test_no_mutation_on_reject(self):
        a=copy.deepcopy(self.project);b=bytes(self.raw)
        with self.assertRaises(Reject):self.run_req(soundId="wrong")
        self.assertEqual(a,self.project);self.assertEqual(b,self.raw)
if __name__=="__main__":unittest.main(verbosity=2)
