import hashlib, pathlib, re, subprocess, zipfile
from pathlib import Path
apk="SEQTIK-STUDIO-R9-arm64.apk"
def ok(label,value):
    if not value: raise ValueError(label)
    print("PASS",label)
def dump(*args):
    return subprocess.check_output(args,text=True)
manifest=dump("aapt","dump","xmltree",apk,"AndroidManifest.xml")
ok("permiso cero","uses-permission" not in manifest)
ok("servicio privado",':offline' in manifest and "0x0" in manifest.split("E: service")[1].split("E: activity")[0])
for attr in ("allowBackup","fullBackupContent","allowAudioPlaybackCapture","usesCleartextTraffic"):
    ok(attr,re.search("android:"+attr+r"\([^\n]*\)0x0$",manifest,re.M))
rules=dump("aapt","dump","xmltree",apk,"res/xml/soundlab_extraction_rules.xml")
ok("exclusiones cloud y D2D", [part.count("E: exclude") for part in rules.split("E: device-transfer")]==[9,9])
elf=Path("out/elf.txt").read_text()
ok("AArch64, NX, RELRO, NOW","AArch64" in elf and "GNU_RELRO" in elf and "NOW" in elf
   and all("E" not in line.split("GNU_STACK")[1] for line in elf.splitlines() if "GNU_STACK" in line))
loads=[line for line in elf.splitlines() if " LOAD " in line]
ok("páginas 16 KiB sin W+X",loads and all(line.endswith("0x4000") and "RWE" not in line for line in loads))
ok("única entrada JNI",re.findall(r"Java_\w+",elf)==["Java_org_mwave_seqtik_soundlab_Engine_run"])
ok("dependencias",set(re.findall(r"Shared library: \[(.*?)\]",elf))=={"libdl.so","liblog.so","libm.so","libc.so"})
with zipfile.ZipFile(apk) as z:
    names=z.namelist()
    ok("CRC y nombres únicos",not z.testzip() and len(set(names))==len(names))
    lib="lib/arm64-v8a/liblab.so"
    ok("inventario cerrado sin FWSC ni muestras",set(names)=={"AndroidManifest.xml","res/xml/soundlab_extraction_rules.xml",
        "resources.arsc","assets/felucca-1.8.4.json","lib/arm64-v8a/libdiscovery.so","assets/FM1-LICENSE","assets/KOTLIN-LICENSE","lib/arm64-v8a/librouted.so",lib,"lib/arm64-v8a/libtimed.so","classes.dex","META-INF/PILOT.SF","META-INF/PILOT.RSA","META-INF/MANIFEST.MF"})
    dex=z.read("classes.dex")
    ok("sin ruta fija en DEX", b"primary:Documents/SEQTIK-SOUND-LAB" not in dex)
    with zipfile.ZipFile("SEQTIK-SOUND-LAB-R5-arm64.apk") as previous:
        ok("motor R5 idéntico", z.read(lib)==previous.read(lib))
    ok("pin nativo incluido en DEX",hashlib.sha256(z.read(lib)).hexdigest().encode() in dex)
    ok("puente y callback DEX",all(s in dex for s in [b"Engine;",b"accept",b"run",b"Worker;",b"Preview;"]))
    ok("sin envío ni red declarados",not any(s in dex for s in [b"android.permission.INTERNET",b"android.intent.action.SEND",b"Ljava/net/Socket;"]))
    ok("DEX y SO corresponden al build",z.read(lib)==Path("out",lib).read_bytes() and dex==Path("out/dex/classes.dex").read_bytes())
    with zipfile.ZipFile("SEQTIK-SOUND-LAB-R1-arm64.apk") as original:
        ok("motor R1 idéntico",z.read(lib)==original.read(lib))
badging=dump("aapt","dump","badging",apk)
ok("Android 16 API 36","targetSdkVersion:'36'" in badging and "compileSdkVersion='36'" in badging)
ok("instalación independiente R9","name='org.mwave.seqtik.soundlab.r9'" in badging and "versionCode='9'" in badging)
timed=Path("out/timed.txt").read_text()
ok("adaptador ARM64 JNI dedicado", "AArch64" in timed and re.findall(r"Java_\w+",timed)==["Java_org_mwave_seqtik_soundlab_Engine_timed"])
ok("adaptador RELRO NOW NX", "GNU_RELRO" in timed and "NOW" in timed and "GNU_STACK" in timed and
    all("E" not in line.split("GNU_STACK")[1] for line in timed.splitlines() if "GNU_STACK" in line))
ok("adaptador páginas 16K sin W+X", " LOAD " in timed and all(line.endswith("0x4000") and "RWE" not in line for line in timed.splitlines() if " LOAD " in line))
with zipfile.ZipFile(apk) as z:
    adapter="lib/arm64-v8a/libtimed.so"
    ok("huella adaptador y compilación",z.read(adapter)==Path("out",adapter).read_bytes() and hashlib.sha256(z.read(adapter)).hexdigest().encode() in dex)
    ok("planificador y bloqueo SQST-015",b"SQST-015" in dex and b"Batch;" in dex)
with zipfile.ZipFile(apk) as z, zipfile.ZipFile("SEQTIK-SOUND-LAB-R5-arm64.apk") as previous:
    ok("adaptador R5 idéntico",z.read(adapter)==previous.read(adapter))
    ok("sin orientación fija","screenOrientation" not in manifest)
    ok("catálogo por destino",all(v in dex for v in [b"catalogo.json",b"_CONTROL",b"TreeStore;"]))
with zipfile.ZipFile(apk) as z, zipfile.ZipFile("SEQTIK-SOUND-LAB-R6-arm64.apk") as previous:
    ok("binarios R6 intactos", all(z.read(path)==previous.read(path) for path in (lib,adapter)))
    route="lib/arm64-v8a/librouted.so"
    ok("canales 2–4 con pin", z.read(route)==Path("out",route).read_bytes() and hashlib.sha256(z.read(route)).hexdigest().encode() in dex)
    ok("Studio privado separado",":studio" in manifest and "soundlab.Studio" in manifest)
    ok("Score, TIK, Runtime y sampler",all(x in dex for x in [b"ScoreInput;",b"MusicalTime;",b"Window;",b"Sampler;",b"StudioOutput;"]))
    elf=Path("out/routed.txt").read_text()
    ok("adaptador de partes ARM64", "AArch64" in elf and re.findall(r"Java_\w+",elf)==["Java_org_mwave_seqtik_soundlab_Engine_routed"])
    ok("adaptador 16 KiB, RELRO, NOW y NX", "GNU_RELRO" in elf and "NOW" in elf and "GNU_STACK" in elf and
        all("E" not in line.split("GNU_STACK")[1] for line in elf.splitlines() if "GNU_STACK" in line) and
        all(line.endswith("0x4000") and "RWE" not in line for line in elf.splitlines() if " LOAD " in line))
with zipfile.ZipFile(apk) as z, zipfile.ZipFile("SEQTIK-STUDIO-R7-arm64.apk") as previous:
    ok("R7 puente idéntico",z.read(route)==previous.read(route))
    for member in ("assets/felucca-1.8.4.json","lib/arm64-v8a/libdiscovery.so"):
        ok("pin R9 "+member,z.read(member)==Path("out",member).read_bytes() and hashlib.sha256(z.read(member)).hexdigest().encode() in dex)
    ok("registro de perfiles", "org.mwave.seqtik.soundlab.StudioApp" in manifest)
    exports=set(re.findall(r"Java_\w+",Path("out/discovery.txt").read_text()))
    ok("JNI diagnóstico y captura",exports=={"Java_org_mwave_seqtik_soundlab_Engine_preset","Java_org_mwave_seqtik_soundlab_FirmwareDiscovery_probe"})
with zipfile.ZipFile(apk) as z, zipfile.ZipFile("SEQTIK-STUDIO-R8-arm64.apk") as r8:
    legacy=hashlib.sha256(r8.read("lib/arm64-v8a/libdiscovery.so")).hexdigest()
    ok("huella histórica de R8 para lectura",legacy.encode() in dex and
        legacy!=hashlib.sha256(z.read("lib/arm64-v8a/libdiscovery.so")).hexdigest())
    ok("catálogo y puentes históricos intactos", all(z.read(path)==r8.read(path) for path in
        ("assets/felucca-1.8.4.json",lib,adapter,route)))
    ok("política de captura de audio",b"setAllowedCapturePolicy" in dex and
        all("AudioAttributes.ALLOW_CAPTURE_BY_NONE" in Path("src",file).read_text() for file in ("StudioOutput.java","Preview.java")))
