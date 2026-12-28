#!/bin/bash
# Baut die Android-App ohne Android Studio.
# Braucht (Ubuntu): aapt apksigner zipalign dalvik-exchange, JDK, dazu das Android-14-Framework von Maven Central:
#   org.robolectric:android-all:14-robolectric-10818077
# Aufruf: ANDROID_JAR=... KEYSTORE=... KEYSTORE_PASS=... ./bauen.sh ziel.apk
# Der Schluessel gehoert NICHT ins Repo. Ohne denselben Schluessel nimmt das Handy keine Updates an.
set -euo pipefail
cd "$(dirname "$0")"
ZIEL=$(realpath -m "$1"); T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
mkdir "$T/gen" "$T/klassen"
aapt package -f -m -J "$T/gen" -M AndroidManifest.xml -S res -I "$ANDROID_JAR" -F "$T/roh.apk"
javac -nowarn -Xlint:-options -encoding UTF-8 --release 8 -cp "$ANDROID_JAR" -d "$T/klassen" $(find src "$T/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output="$T/classes.dex" "$T/klassen"
(cd "$T" && aapt add roh.apk classes.dex >/dev/null)
zipalign -f -p 4 "$T/roh.apk" "$T/aus.apk"
mkdir -p "$(dirname "$ZIEL")"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --v1-signing-enabled true --v2-signing-enabled true --min-sdk-version 26 --out "$ZIEL" "$T/aus.apk"
rm -f "$ZIEL.idsig"
apksigner verify --min-sdk-version 26 "$ZIEL" && ls -l "$ZIEL"
