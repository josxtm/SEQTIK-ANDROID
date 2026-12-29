from pathlib import Path
import xml.etree.ElementTree as ET
import json
root=Path(__file__).resolve().parents[1]
a='{http://schemas.android.com/apk/res/android}'
m=ET.parse(root/'AndroidManifest.xml').getroot()
assert m.get('package')=='org.mwave.l6studio','Permanent application ID absent'
assert m.get(a+'versionName')=='1.0.0'
assert int(m.get(a+'versionCode'))==10000
assert m.find('application').get(a+'label')=='L6 STUDIO'
assert m.find('application').get(a+'allowBackup')=='false'
assert m.find('uses-permission') is None
p=json.loads((root/'release/identity.json').read_text())
assert p['application_id']==m.get('package')
assert p['version_code']==int(m.get(a+'versionCode'))
assert p['certificate_sha256'].lower()==(root/'release/certificate.sha256').read_text().strip()
assert 'keytool -genkeypair' not in (root/'build.sh').read_text()
assert 'keytool -genkeypair' not in (root/'release/sign-release.sh').read_text()
print('PASS: permanent ID, version, label, public pin, no permissions, no ephemeral signer')
