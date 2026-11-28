#!/usr/bin/env bash
# Makes a throwaway debug signing key and keystore.properties in the repository root. Both are
# git-ignored. A build signed with this key is for testing and is never published.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f keystore.properties ] && exit 0
pw="$(head -c 18 /dev/urandom | base64 | tr -dc 'A-Za-z0-9')"
keytool -genkeypair -keystore throwaway.jks -storetype PKCS12 -storepass "$pw" -keypass "$pw" \
    -alias throwaway -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=throwaway debug key" >/dev/null
cat > keystore.properties <<P
storeFile=throwaway.jks
storePassword=$pw
keyAlias=throwaway
keyPassword=$pw
P
