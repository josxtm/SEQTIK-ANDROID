"""Parser/policy fixtures, not real APK verification; no cryptographic key."""
import importlib.util,pathlib
p=pathlib.Path(__file__).with_name("verify-signer.py")
s=importlib.util.spec_from_file_location("admission",p);m=importlib.util.module_from_spec(s);s.loader.exec_module(m)
pin="a"*64;log="Verifies\nVerified using v3 scheme (APK Signature Scheme v3): true\nSigner #1 certificate SHA-256 digest: "+pin+"\n"
meta="package: name='org.mwave.seqtik.studio.qa' versionCode='10000' versionName='1.0-qa.1'\n"
assert m.check(log,meta,pin,9999)==10000
print("PASS policy accepts exact public pin, package, monotonic version fixture")
for name,l,b,p,prev in [
 ("wrong signer",log,meta,"b"*64,9999),("old R7 package",log,meta.replace("org.mwave.seqtik.studio.qa","org.mwave.seqtik.nativestudio.r7"),pin,9999),
 ("same version",log,meta,pin,10000),("unverified",log.replace("Verifies","DOES NOT VERIFY"),meta,pin,9999),
 ("multiple signers",log+"Signer #2 certificate SHA-256 digest: "+pin+"\n",meta,pin,9999),("legacy-only",log.replace(": true",": false"),meta,pin,9999)]:
    try:m.check(l,b,p,prev)
    except ValueError:print("PASS reject "+name)
    else:raise AssertionError(name)
print("TOTAL 7/7 parser controls; no real signer or APK authentication executed")
