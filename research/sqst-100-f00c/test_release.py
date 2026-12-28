import hashlib, pathlib, tempfile, unittest, zipfile, struct, os
import qa_release as q
class Tests(unittest.TestCase):
    def setUp(self):
        self.t=tempfile.TemporaryDirectory(); self.p=pathlib.Path(self.t.name)
    def tearDown(self): self.t.cleanup()
    def test_backup_identical(self):
        a,b=self.p/'a',self.p/'b'; a.write_bytes(b'opaque test only'); q.copy_verified(a,b); self.assertEqual(a.read_bytes(),b.read_bytes()); q.copy_verified(a,b)
    def test_no_overwrite(self):
        a,b=self.p/'a',self.p/'b';a.write_bytes(b'a');b.write_bytes(b'b')
        with self.assertRaises(ValueError):q.copy_verified(a,b)
        self.assertEqual(b.read_bytes(),b'b')
    def test_same_file(self):
        a=self.p/'a';a.write_bytes(b'a')
        with self.assertRaises(ValueError):q.copy_verified(a,a)
    def test_symlink(self):
        a,b,c=self.p/'a',self.p/'b',self.p/'c';a.write_bytes(b'a');c.write_bytes(b'a');b.symlink_to(c)
        with self.assertRaises(ValueError):q.copy_verified(a,b)
    def test_certificate(self):
        p='a'*64; log='Verifies\nVerified using v2 scheme (APK Signature Scheme v2): true\nSigner #1 certificate SHA-256 digest: '+p+'\n'
        q.verify_cert(log,p)
        for bad in (log.replace(p,'b'*64),log.replace('true','false'),log+log,log.replace('Verifies','DOES NOT VERIFY')):
            with self.assertRaises(ValueError):q.verify_cert(bad,p)
    def test_badging(self):
        good="package: name='org.mwave.seqtik.studio.qa' versionCode='10000' versionName='1.0-qa.1'\nsdkVersion:'31'\ntargetSdkVersion:'36'\nnative-code: 'arm64-v8a'\n"
        q.verify_badging(good,10000,'1.0-qa.1',9999)
        for bad in (good.replace('10000','9999'),good.replace('studio.qa','studio.tmp'),good.replace('arm64-v8a','x86_64'),good+"uses-permission: name='android.permission.INTERNET'\n",good.replace('1.0-qa.1','other'),good.replace("sdkVersion:'31'","sdkVersion:'35'")):
            with self.assertRaises(ValueError):q.verify_badging(bad,10000,'1.0-qa.1',9999)
        with self.assertRaises(ValueError):q.verify_badging(good,10000,'1.0-qa.1',10000)
    def test_elf(self):
        ident=b'\x7fELF\x02\x01\x01'+b'\0'*9
        head=struct.pack('<16sHHIQQQIHHHHHH',ident,3,183,1,0,64,0,0,64,56,1,0,0,0)
        ph=lambda a:struct.pack('<IIQQQQQQ',1,5,0,0,0,0,0,a)
        self.assertEqual(q.elf_align(head+ph(16384)),[16384])
        with self.assertRaises(ValueError):q.elf_align(head+ph(4096))
        with self.assertRaises(ValueError):q.elf_align(b'invalid')
    def test_approval(self):
        r={'schema':'seqtik.qa.custody/v1','certificate_sha256':'a'*64,'backup_sha256':'b'*64,'verified_private_key_access_twice':True,'owner_confirmed_offline_independent_media':True}
        q.verify_receipt(r,'a'*64)
        for k,v in [('certificate_sha256','c'*64),('verified_private_key_access_twice',False),('owner_confirmed_offline_independent_media',False)]:
            with self.assertRaises(ValueError):q.verify_receipt(dict(r,**{k:v}),'a'*64)
    def test_bad_cert_pin(self):
        with self.assertRaises(ValueError):q.verify_receipt({},'pending')
if __name__=='__main__':unittest.main(verbosity=2)
