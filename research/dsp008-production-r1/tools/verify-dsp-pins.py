#!/usr/bin/env python3
"""Mandatory QA APK gate: inspect DEX call sites and execute the real installed
diagnostic against final-APK extracted bytes. Only the Android ARM64 loader
is an explicit host stub; no DSP render or AudioTrack."""
import hashlib,pathlib,re,subprocess,sys,tempfile,zipfile
def require(c,m):
    if not c:raise RuntimeError(m)
def sha(b):return hashlib.sha256(b).hexdigest()
def main():
    require(len(sys.argv)==6,"usage: APK STAGE BUILD_TOOLS ECJ_JAR EXPECTED_DEX")
    apk,s,b,ecj,dex=map(lambda x:pathlib.Path(x).resolve(),sys.argv[1:])
    require(sha(ecj.read_bytes())=="97c566b120009c203a2fc8b291f4a9adbc171cf1ccb70f06f6b4e1828c00ce8e","ECJ pin")
    with tempfile.TemporaryDirectory(prefix="seqtik-pin-gate-") as w:
        w=pathlib.Path(w);libs=w/"libs";libs.mkdir()
        with zipfile.ZipFile(apk) as z:
            names=z.namelist();require(len(names)==len(set(names)) and z.testzip() is None,"APK CRC/duplicates")
            require([n for n in names if re.fullmatch(r"classes\d*\.dex",n)]==["classes.dex"],"DEX topology changed")
            actual=z.read("classes.dex");require(actual==dex.read_bytes(),"APK DEX differs from freshly packaged DEX")
            (w/"classes.dex").write_bytes(actual)
            hashes=[]
            for n in ("libns.so","libsq_dsp008.so"):
                p="lib/arm64-v8a/"+n;data=z.read(p)
                require(data==(s/p).read_bytes(),"APK library differs from audited staging: "+n)
                (libs/n).write_bytes(data);hashes.append(sha(data))
        retired=b"e5ffc70c26d9d488cd60229845493e0d376a4c748af5549dea3a4bdf1dcaba4e"
        require(retired not in actual and b"098f67bfb2e014c4bf5d97a0cec2287781e77fd5ccddf209111a4d01fd11e48a" not in actual,"retired DSP008 pin still present in actual DEX")
        wanted={k:[] for k in ("Dsp008Admission","Dsp008QaUi","ResourcePanel","Dsp008MusicPermit","Dsp008Bus","Dsp008Bus$1","Output")};cur=None
        p=subprocess.Popen([str(b/"dexdump"),"-d",str(w/"classes.dex")],stdout=subprocess.PIPE,text=True,errors="replace")
        for line in p.stdout:
            m=re.search(r"Class descriptor\s*:\s*'Lorg/mwave/seqtik/soundlab/([^;]+);'",line)
            if "Class descriptor" in line:cur=m.group(1) if m and m.group(1) in wanted else None
            if cur:wanted[cur].append(line)
        require(p.wait()==0,"dexdump failed")
        ad,ui,res=("".join(wanted[k]) for k in ("Dsp008Admission","Dsp008QaUi","ResourcePanel"))
        require(all((ad,ui,res)),"missing runtime diagnostic classes")
        for h in hashes:require(re.search(r'const-string[^\n]*"'+h+'"',ad),"actual admission DEX lacks matching pin "+h)
        require("Dsp008Admission.inspectInstalled:" in ad and re.search(r"invoke-static[^\n]*Dsp008Admission;\.inspect:",ad),"central diagnostic not wired to real hash logic")
        require(re.search(r"invoke-static[^\n]*Dsp008Admission;\.inspectInstalled:",ui),"QA UI not using centralized entry")
        require(re.search(r"invoke-static[^\n]*Dsp008QaUi;\.diagnostic:",res),"resource diagnostic not using same QA entry")
        for caller,callee in [("Dsp008MusicPermit","Dsp008QaUi;.diagnostic:"),("Dsp008Bus","Dsp008MusicPermit;.installed:"),("Dsp008Bus$1","Dsp008Bus;.-$$Nest$smopenMusicNative:"),("Dsp008Bus","Dsp008Bus;.openMusicNative:"),("Output","Dsp008Bus;.production:")]:
            block="".join(wanted[caller])
            require(callee in block,"actual production DEX route missing "+caller+" -> "+callee)
        for name,block in [("QA",ui),("Resources",res),("Music","".join(wanted["Dsp008MusicPermit"]))]:
            require(not re.search(r'const-string[^\n]*"[0-9a-f]{64}"',block),name+" still embeds a pin")
            require(not re.search(r"invoke-static[^\n]*Dsp008Admission;\.inspect:",block),name+" still passes arbitrary pins")
        print("PASS actual APK DEX calls centralized diagnostic from both UI entries AND music permit; verified owner-bound production JNI route; native pins exact",flush=True)
        print("Felucca",hashes[0],"DSP008",hashes[1],flush=True)
        h=w/"harness";h.mkdir()
        subprocess.run(["java","-jar",str(ecj),"-17","-proc:none","-nowarn","-cp",str(s/"classes"),"-d",str(h),str(s/"tools/VerifyInstalledPins.java")],check=True)
        subprocess.run(["java","-cp",str(h)+":"+str(s/"classes"),"org.mwave.seqtik.soundlab.VerifyInstalledPins",str(libs)],check=True)
        print("PASS mandatory installed diagnostic host gate; no ARM64 ART or audio run")
if __name__=="__main__":
    try:main()
    except Exception as e:print("NO-GO DSP pin gate:",e,file=sys.stderr);sys.exit(1)
