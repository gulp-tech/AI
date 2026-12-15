set -eu
mkdir -p player-classes player-dex assets
javac --release 8 -cp "$sdk" -d player-classes player/WebApp.java
d8 --lib "$sdk" --min-api 28 --output player-dex player-classes/nova/player/*.class
aapt2 link -I "$sdk" --manifest player/AndroidManifest.xml -o player.apk
zip -j player.apk player-dex/classes.dex
mv player.apk assets/player.bin
javac --release 8 -d tests ApkBuilder.java player/BuildTest.java
java -cp tests tech.gulp.coder.BuildTest
apksigner verify --verbose Snake.apk
aapt dump badging Snake.apk | grep 'Моя Змейка'
unzip -p Snake.apk assets/index.html | cmp - runtime/snake.html
