set -e; : "${PW:?서명 비밀번호를 PW에 넣으세요}"; export PW; cd "$(dirname "$0")"; J=/usr/lib/android-sdk/platforms/android-23/android.jar; rm -rf o; mkdir -p o/g o/c assets; [ -d res ] || unzip -q res.zip
aapt package -f -m -J o/g -M AndroidManifest.xml -S res -A assets -I $J -F o/a.apk
javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath $J -d o/c o/g/kr/malil/R.java src/kr/malil/*.java 2>&1 | grep -v -E '^(Note|warning)' || true
dalvik-exchange --dex --min-sdk-version=26 --output=o/classes.dex o/c
(cd o && aapt add a.apk classes.dex >/dev/null); zipalign -f -p 4 o/a.apk o/b.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -alias malil -keyalg RSA -keysize 2048 -validity 12000 -storepass "$PW" -keypass "$PW" -dname "CN=Malil" 2>/dev/null
apksigner sign --ks key.jks --ks-pass env:PW --min-sdk-version 26 --out ../malil.apk o/b.apk; apksigner verify --min-sdk-version 26 -v ../malil.apk | head -5
aapt dump badging ../malil.apk | grep -E "^package|sdk|target|launchable|label:'|application:"; ls -l ../malil.apk
