#!/bin/sh
# BT=<build-tools dir> JAR=<android.jar> EX=<photo dir> KS=<keystore> KSPASS=<password> ./build.sh
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/classes out/assets/ex
cp ../index.html out/assets/
cp "$EX"/*.jpg out/assets/ex/
"$BT"/aapt2 compile --dir res -o out/res.zip
"$BT"/aapt2 link -o out/base.apk -I "$JAR" --manifest AndroidManifest.xml -A out/assets out/res.zip
javac -nowarn --release 17 -classpath "$JAR" -d out/classes src/pl/nowasylwetka/*.java
"$BT"/d8 --min-api 29 --lib "$JAR" --output out out/classes/pl/nowasylwetka/*.class
(cd out && zip -q base.apk classes.dex)
"$BT"/zipalign -f 4 out/base.apk out/aligned.apk
"$BT"/apksigner sign --ks "$KS" --ks-pass env:KSPASS --out out/nowa-sylwetka.apk out/aligned.apk
"$BT"/apksigner verify out/nowa-sylwetka.apk
