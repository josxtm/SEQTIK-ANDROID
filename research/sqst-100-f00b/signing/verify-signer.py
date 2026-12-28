#!/usr/bin/env python3
"""Read-only release admission. No secrets, no key generation, no signing."""
import argparse,re,subprocess
PACKAGE="org.mwave.seqtik.studio.qa"
def check(certlog,badging,expected,previous):
    if not re.fullmatch(r"[a-f0-9]{64}",expected):raise ValueError("Public certificate pin required")
    if not re.search(r"^Verifies\s*$",certlog,re.M):raise ValueError("Signature not verified")
    if not re.search(r"^Verified using v[23](?:\.1)? scheme .*: true$",certlog,re.M):raise ValueError("Modern APK signature required")
    certs=re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})$",certlog,re.M)
    if len(certs)!=1 or certs[0].lower()!=expected:raise ValueError("Signer mismatch or ambiguity")
    m=re.search(r"^package: name='([^']+)' versionCode='(\d+)'",badging,re.M)
    if not m or m.group(1)!=PACKAGE or int(m.group(2))<10000 or int(m.group(2))<=previous:raise ValueError("Wrong ID or non-increasing versionCode")
    return int(m.group(2))
def main():
    a=argparse.ArgumentParser()
    a.add_argument("apk");a.add_argument("public_cert_sha256");a.add_argument("previous_version",type=int)
    args=a.parse_args()
    log=subprocess.check_output(["apksigner","verify","--verbose","--print-certs",args.apk],text=True)
    metadata=subprocess.check_output(["aapt","dump","badging",args.apk],text=True)
    print("PASS stable QA package, certificate and version",check(log,metadata,args.public_cert_sha256,args.previous_version))
if __name__=="__main__":main()
