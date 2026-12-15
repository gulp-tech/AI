set -eu
mkdir -p player-classes player-dex assets
javac --release 8 -cp "$sdk" -d player-classes player/WebApp.java
d8 --lib "$sdk" --min-api 28 --output player-dex player-classes/nova/player/*.class
mkdir -p player-res/drawable
echo iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII= | base64 -d >player-res/drawable/badge.png
aapt2 compile --dir player-res -o icons.zip
aapt2 link icons.zip -I "$sdk" --manifest player/AndroidManifest.xml -o player.apk
zip -j player.apk player-dex/classes.dex
mv player.apk assets/player.bin
javac --release 8 -d tests ApkBuilder.java player/BuildTest.java
java -cp tests tech.gulp.coder.BuildTest
apksigner verify --verbose Snake.apk
zipalign -c 4 Snake.apk
aapt dump badging Snake.apk | grep 'Моя Змейка'
unzip -p Snake.apk assets/index.html | cmp - runtime/snake.html
