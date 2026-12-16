set -euxo pipefail
sdk=$ANDROID_HOME/platforms/android-35/android.jar
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
keytool -genkeypair -storetype PKCS12 -alias preview -keyalg RSA -keystore preview.jks -storepass android -keypass android -validity 3650 -dname CN=NovaPreview
source player/build.sh
mkdir classes dex
python3 train.py
python3 router_probe.py
if test -d .git; then git diff --exit-code -- runtime/tasks.tsv; fi
bash runtime.sh
javac --release 8 -d tests ProModel.java ProTest.java TaskRouter.java Prompt.java Rules.java RulesTest.java IntentWeights.java
java -ea -cp tests tech.gulp.coder.RulesTest
java -ea -cp tests tech.gulp.coder.ProTest
javac --release 8 -encoding UTF-8 -cp "$sdk" -d classes Main.java Prompt.java Sheet.java Updates.java Movie.java Art.java DeviceBuild.java ApkBuilder.java Aurora.java Cloud.java NovaService.java ProModel.java TaskRouter.java BrowserFile.java Rules.java ModelImport.java Packs.java IntentWeights.java
d8 --lib "$sdk" --min-api 28 --output dex classes/tech/gulp/coder/*.class
aapt2 compile --dir res -o resources.zip
aapt2 link resources.zip -I "$sdk" --manifest AndroidManifest.xml -o base.apk
zip -j base.apk dex/classes.dex LLAMA-LICENSE
zip base.apk lib/*/libcoder.so
cp runtime/snake.html runtime/tasks.tsv assets/
zip -r base.apk assets/python assets/template.bin assets/player.bin assets/snake.html assets/tasks.tsv
if [[ ${LITE:-0} != 1 ]]; then zip -0 base.apk assets/model.gguf assets/LICENSE assets/source.txt; fi
zipalign -f 4 base.apk aligned.apk
apksigner sign --ks preview.jks --ks-pass pass:android --out NovaAI.apk aligned.apk
apksigner verify NovaAI.apk
