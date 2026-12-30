#!/bin/sh
# Needs: aapt zipalign apksigner dalvik-exchange android-sdk-platform-23 openjdk-17-jdk (Ubuntu)
set -e
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out; mkdir -p out/classes
javac -nowarn -source 8 -target 8 -bootclasspath $JAR -d out/classes src/com/maar/blocker/*.java
dalvik-exchange --dex --min-sdk-version=24 --output=out/classes.dex out/classes
aapt package -f -M AndroidManifest.xml -S res -I $JAR -F out/u.apk
(cd out && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 out/u.apk out/a.apk
[ -f ../maar.keystore ] || keytool -genkeypair -keystore ../maar.keystore -storepass android -keypass android -alias maar -keyalg RSA -validity 10000 -dname CN=MAAR
apksigner sign --ks ../maar.keystore --ks-pass pass:android --out MAAR-Blocker.apk out/a.apk
apksigner verify MAAR-Blocker.apk
rm -f MAAR-Blocker.apk.idsig
