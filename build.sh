#!/bin/sh
# Builds out/batteries.apk and out/database.rules.json from config.json: {"url": "https://<your-database>"}
set -e
cd "$(dirname "$0")"
BREW=$(brew --prefix 2>/dev/null || true) # only needed when JAVA_HOME and ANDROID_HOME are not set
export JAVA_HOME=${JAVA_HOME:-$BREW/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}
SDK=${ANDROID_HOME:-$BREW/share/android-commandlinetools}
TOOLS=$SDK/build-tools/34.0.0 JAR=$SDK/platforms/android-34/android.jar
PATH=$JAVA_HOME/bin:$PATH

rm -rf out && mkdir -p out/assets out/gen out/classes
python3 - <<'PY'
import json, os, pathlib, shutil
file = pathlib.Path("config.json")
config = json.loads(file.read_text())
config["url"] = config["url"].rstrip("/")
if "room" not in config:
    config["room"] = os.urandom(16).hex()
    file.write_text(json.dumps(config, indent=2) + "\n")
shutil.copytree("assets", "out/assets", dirs_exist_ok=True)
pathlib.Path("out/assets/config.json").write_text(json.dumps(config))
rules = {"rules": {"r": {config["room"]: {".read": True, "$phone": {".write": True, ".validate": "newData.isString() && newData.val().length < 2000"}}}}}
pathlib.Path("out/database.rules.json").write_text(json.dumps(rules, indent=2) + "\n")
manifest = pathlib.Path("AndroidManifest.xml").read_text()
if config["url"].startswith("http://"):  # local testing only
    manifest = manifest.replace("<application ", '<application android:usesCleartextTraffic="true" ')
pathlib.Path("out/AndroidManifest.xml").write_text(manifest)
PY

"$TOOLS/aapt2" compile --dir res -o out/res.zip
"$TOOLS/aapt2" link -I "$JAR" --manifest out/AndroidManifest.xml -A out/assets --java out/gen -o out/raw.apk out/res.zip
# -parameters: d8 crashes on the unnamed parameters Java 21 writes otherwise
javac --release 11 -parameters -nowarn -Xlint:-options -cp "$JAR" -d out/classes $(find src out/gen -name '*.java')
"$TOOLS/d8" --release --min-api 26 --lib "$JAR" --output out $(find out/classes -name '*.class')
(cd out && zip -qj raw.apk classes.dex)
"$TOOLS/zipalign" -f 4 out/raw.apk out/aligned.apk
KEYSTORE=batteries.keystore
[ -f $KEYSTORE ] || keytool -genkeypair -keystore $KEYSTORE -storepass batteries -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname CN=batteries
"$TOOLS/apksigner" sign --ks $KEYSTORE --ks-pass pass:batteries --out out/batteries.apk out/aligned.apk
rm -rf out/assets out/gen out/classes out/classes.dex out/res.zip out/raw.apk out/aligned.apk out/AndroidManifest.xml out/*.idsig
ls -lh out
