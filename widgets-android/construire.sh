#!/bin/sh
# Construit l'APK. Outils Ubuntu : aapt, dalvik-exchange, zipalign, apksigner, JDK.
# ANDROID_JAR = android.jar du SDK (ou le jar android-all de Robolectric) ; CLE = keystore ; MDP = son mot de passe.
set -e
cd "$(dirname "$0")"; S=${SORTIE:-/tmp/widgets-build}; rm -rf "$S/res" "$S/gen" "$S/cls"; mkdir -p "$S/res" "$S/gen" "$S/cls"
aapt2 compile --dir res -o "$S/res/r.zip"
aapt2 link -o "$S/base.apk" -I "$ANDROID_JAR" --manifest AndroidManifest.xml -A assets --java "$S/gen" --min-sdk-version 26 --target-sdk-version 35 --version-code ${VC:-1} --version-name ${VN:-1.0} "$S/res/r.zip"
javac -encoding UTF-8 --release 8 -Xlint:-options -nowarn -cp "$ANDROID_JAR" -d "$S/cls" $(find src "$S/gen" -name '*.java')
rm -f "$S/classes.dex"; dalvik-exchange --dex --min-sdk-version=26 --output="$S/classes.dex" "$S/cls"
cp "$S/base.apk" "$S/u.apk"; (cd "$S" && zip -q -j u.apk classes.dex); zipalign -f -p 4 "$S/u.apk" "$S/a.apk"
apksigner sign --ks "$CLE" --ks-pass env:MDP --min-sdk-version 26 --out "$S/NotreBudgetWidgets.apk" "$S/a.apk"
apksigner verify -v "$S/NotreBudgetWidgets.apk" | head -4; ls -l "$S/NotreBudgetWidgets.apk"
