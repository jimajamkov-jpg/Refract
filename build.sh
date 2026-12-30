set -eu
B=$ANDROID_HOME/build-tools/37.0.0
J=$ANDROID_HOME/platforms/android-37.2/android.jar
mkdir -p out/classes
cat geo/city.[0-9][0-9] > out/city.geo
echo '3d904471d260ef8c6eac59ccd23a6719200bc61c88622da1d46a62929df1dffd  out/city.geo' | sha256sum -c -
mv out/city.geo assets/city.geo
"$B/aapt2" compile --dir res -o out/res.zip
"$B/aapt2" link -0 geo -I "$J" -A assets --manifest AndroidManifest.xml -o out/app.apk out/res.zip
javac --release 11 -cp "$J:zxing.jar" -d out/classes Main.java Atlas.java Sheet.java GeoIndex.java Routes.java Controls.java Smart.java Book.java GlassMotion.java TileProfile.java RefractTile.java QuickTools.java ServerPager.java ClientProfile.java ChImport.java Vault.java Profile.java Subscription.java Tunnel.java api/*/*.java
"$B/d8" --min-api 33 --lib "$J" --output out out/classes/app/refract/vpn/*.class zxing.jar
(cd out && zip -q app.apk classes*.dex)
zip -q out/app.apk classes2.dex classes3.dex lib/arm64-v8a/libgojni.so
"$B/zipalign" -f 4 out/app.apk out/aligned.apk
test -f debug.jks || keytool -genkeypair -alias debug -keystore debug.jks -storepass android -keypass android -keyalg RSA -validity 10000 -dname CN=Refract
"$B/apksigner" sign --ks debug.jks --ks-pass pass:android --out Refract.apk out/aligned.apk
"$B/apksigner" verify --verbose Refract.apk
