#!/data/data/com.termux/files/usr/bin/bash
# Execute once in the owner's Termux, not in cloud. No audio, no networking after dependencies.
set -euo pipefail
umask 077
[ -t 0 ] || { echo "Use the owner's interactive terminal"; exit 1; }
command -v keytool >/dev/null
command -v sha256sum >/dev/null
[ "${TERMUX_VERSION:-}" != "" ] || [ "${PREFIX:-}" = "/data/data/com.termux/files/usr" ] || { echo "Only Termux on the owner tablet"; exit 1; }
private="$HOME/.seqtik-qa-private"
dest="$HOME/storage/downloads/SEQTIK-QA-CIFRADO"
mkdir -p "$private"
chmod 700 "$private"
[ -d "$HOME/storage/downloads" ] || { echo "Run termux-setup-storage first"; exit 1; }
key="$private/SEQTIK-STUDIO-QA.p12"
[ ! -L "$dest" ] || exit 1
if [ -e "$dest" ] && [ ! -e "$key" ]; then echo "Encrypted copy exists; recover original instead of generating another key"; exit 1; fi
[ ! -L "$private" ] && [ ! -L "$key" ] || exit 1
echo "The key remains encrypted. Choose a unique password of at least 20 characters, store it in your private password manager. Never enter it in chat."
if [ ! -e "$key" ]; then
  read -r -p "Create the single permanent QA signing key? Write SI: " answer
  [ "$answer" = SI ] || exit 1
  keytool -genkeypair -storetype PKCS12 -keystore "$key" -alias seqtik-studio-qa -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=SEQTIK Studio QA, O=MWAVE-FM1"
fi
chmod 600 "$key"
tmp="$(mktemp -d "$private/proof.XXXXXXXX")"
trap 'rm -rf -- "$tmp"' EXIT
keytool -exportcert -storetype PKCS12 -keystore "$key" -alias seqtik-studio-qa -file "$tmp/certificate.der"
keytool -certreq -storetype PKCS12 -keystore "$key" -alias seqtik-studio-qa -file "$tmp/original.csr"
mkdir -p "$dest"
# Only encrypted PKCS12 and public proof leave the private app folder.
[ ! -L "$dest/SEQTIK-STUDIO-QA.p12" ] || exit 1
[ -e "$dest/SEQTIK-STUDIO-QA.p12" ] || cp -- "$key" "$dest/SEQTIK-STUDIO-QA.p12"
cmp -- "$key" "$dest/SEQTIK-STUDIO-QA.p12"
keytool -exportcert -storetype PKCS12 -keystore "$dest/SEQTIK-STUDIO-QA.p12" -alias seqtik-studio-qa -file "$tmp/copy.der"
keytool -certreq -storetype PKCS12 -keystore "$dest/SEQTIK-STUDIO-QA.p12" -alias seqtik-studio-qa -file "$tmp/copy.csr"
cmp "$tmp/certificate.der" "$tmp/copy.der"
[ ! -L "$dest/certificate.der" ] || exit 1
[ -e "$dest/certificate.der" ] || cp "$tmp/certificate.der" "$dest/certificate.der"
cmp "$tmp/certificate.der" "$dest/certificate.der"
(cd "$dest"; [ ! -L SHA256SUMS ] || exit 1; [ -e SHA256SUMS ] || sha256sum SEQTIK-STUDIO-QA.p12 certificate.der > SHA256SUMS; sha256sum -c SHA256SUMS)
# Ciphertext only, for the later restricted environment secret. Never send this through chat.
[ ! -L "$dest/KEYSTORE-CIFRADO-BASE64.txt" ] || exit 1
[ -e "$dest/KEYSTORE-CIFRADO-BASE64.txt" ] || base64 -w0 "$key" > "$dest/KEYSTORE-CIFRADO-BASE64.txt"
base64 -d "$dest/KEYSTORE-CIFRADO-BASE64.txt" | cmp "$key" -
echo "Local key and duplicate decrypted and CSR created; hashes checked. Cloud custody is still PENDING."
echo "Upload only the encrypted .p12, public certificate.der and SHA256SUMS to the private SEQTIK folder in Drive. Keep password separated."
echo "The base64 file is only for GitHub's protected environment secret, not a backup or public file."
