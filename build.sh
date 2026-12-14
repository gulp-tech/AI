set -euxo pipefail
sdk=$ANDROID_HOME/platforms/android-35/android.jar
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
mkdir classes dex
javac --release 8 -encoding UTF-8 -cp "$sdk" -d classes Main.java
d8 --lib "$sdk" --min-api 28 --output dex classes/tech/gulp/coder/*.class
aapt2 link -I "$sdk" --manifest AndroidManifest.xml -o base.apk
zip -j base.apk dex/classes.dex LLAMA-LICENSE
zip base.apk lib/arm64-v8a/libcoder.so
zipalign -f 4 base.apk aligned.apk
keytool -genkeypair -alias preview -keyalg RSA -keystore preview.jks -storepass android -keypass android -validity 3650 -dname CN=GulpPreview
apksigner sign --ks preview.jks --ks-pass pass:android --out Code.apk aligned.apk
apksigner verify Code.apk
