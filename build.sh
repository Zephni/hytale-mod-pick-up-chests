#!/usr/bin/env bash
# Linux/macOS equivalent of build.ps1 (no install step; copy build/*.jar into your Mods folder yourself).
#   ./build.sh --server-jar PATH [--check-server-jar PATH] [--assets-zip PATH] [--test]
# Compiles against --server-jar; if --check-server-jar is given, also compile-checks against it.
# --test boots the real dedicated server (offline mode) with the native test plugin; needs Assets.zip.
set -euo pipefail
cd "$(dirname "$0")"
NAME=PickUpChestsAndStuff
PROP=pickupchests
VERSION=$(sed -n 's/.*"Version": *"\([^"]*\)".*/\1/p' src/main/resources/manifest.json)
SERVER_JAR=""; CHECK_JAR=""; ASSETS_ZIP=""; TEST=0
while [ $# -gt 0 ]; do
  case "$1" in
    --server-jar) SERVER_JAR=$2; shift 2;;
    --check-server-jar) CHECK_JAR=$2; shift 2;;
    --assets-zip) ASSETS_ZIP=$2; shift 2;;
    --test) TEST=1; shift;;
    *) echo "Unknown option $1" >&2; exit 2;;
  esac
done
[ -f "$SERVER_JAR" ] || { echo "Supply --server-jar (Hytale 0.7.x or 0.8.x HytaleServer.jar / Server-x.y.z.jar)" >&2; exit 1; }
for t in java javac jar; do command -v $t >/dev/null || { echo "Install a JDK 25 (missing: $t)" >&2; exit 1; }; done

server_version() {
  local v
  v=$(unzip -p "$1" META-INF/MANIFEST.MF | tr -d '\r' | sed -n 's/^Implementation-Version: //p')
  # Supported: 0.7.x releases, 0.8.0-pre.7 and later 0.8 pre-releases, 0.8.x releases.
  if [[ "$v" =~ ^0\.7\.[0-9]+$ ]] || [[ "$v" =~ ^0\.8\.[0-9]+$ ]] \
     || { [[ "$v" =~ ^0\.8\.0-pre\.([0-9]+)$ ]] && [ "${BASH_REMATCH[1]}" -ge 7 ]; } \
     || [[ "$v" =~ ^0\.8\.[1-9][0-9]*-pre\.[0-9]+$ ]]; then
    echo "$v"
  else
    echo "This mod targets Hytale >=0.7.0 <0.8.0 || >=0.8.0-pre.7 <0.9.0 (found '$v' in $1)" >&2; return 1
  fi
}

LABEL=$(server_version "$SERVER_JAR")
BUILD=build; CLASSES=$BUILD/classes
rm -rf "$CLASSES"; mkdir -p "$CLASSES"
mapfile -t SOURCES < <(find src/main/java -name '*.java')
echo "Compiling against Hytale $LABEL"
javac --release 25 -Xlint:all -classpath "$SERVER_JAR" -d "$CLASSES" "${SOURCES[@]}"
if [ -n "$CHECK_JAR" ]; then
  CHECK_LABEL=$(server_version "$CHECK_JAR")
  echo "Verifying sources also compile against Hytale $CHECK_LABEL"
  rm -rf "$BUILD/check-classes"
  javac --release 25 -Xlint:all -classpath "$CHECK_JAR" -d "$BUILD/check-classes" "${SOURCES[@]}"
  rm -rf "$BUILD/check-classes"
fi
cp -r src/main/resources/. "$CLASSES/"
if [ -f tools/GenerateFilledChestIcon.java ]; then
  java tools/GenerateFilledChestIcon.java "$CLASSES/Common/Icons/PickUpChests/FilledChest.png"
fi
OUTPUT=$BUILD/$NAME-$VERSION.jar
rm -f "$OUTPUT"
jar --create --file "$OUTPUT" -C "$CLASSES" .

if [ $TEST = 1 ]; then
  TEST_CLASSES=$BUILD/test-classes
  rm -rf "$TEST_CLASSES"; mkdir -p "$TEST_CLASSES"
  mapfile -t TESTS < <(find src/test/java -name '*.java')
  javac --release 25 -classpath "$SERVER_JAR:$CLASSES" -d "$TEST_CLASSES" "${TESTS[@]}"
  [ -f "$ASSETS_ZIP" ] || { echo "Supply --assets-zip (Assets.zip from the Hytale install matching the server)" >&2; exit 1; }
  SERVER=$BUILD/test-server
  rm -rf "$SERVER"; mkdir -p "$SERVER/mods"
  cp -r "$CLASSES/." "$TEST_CLASSES/"
  cp src/test/resources/manifest.json "$TEST_CLASSES/manifest.json"
  jar --create --file "$SERVER/mods/$NAME-Test.jar" -C "$TEST_CLASSES" .
  RESULT=$(realpath -m "$SERVER/result.txt")
  ABS_JAR=$(realpath "$SERVER_JAR"); ABS_ASSETS=$(realpath "$ASSETS_ZIP")
  ( cd "$SERVER" && java --enable-native-access=ALL-UNNAMED -Xmx2G -ea "-D$PROP.testResult=$RESULT" -jar "$ABS_JAR" \
      --assets "$ABS_ASSETS" --bind 127.0.0.1:0 --auth-mode offline --disable-sentry --disable-file-watcher \
      --disable-cpb-build --boot-command stop > test-server.log 2>&1 ) && CODE=0 || CODE=$?
  [ $CODE = 0 ] && [ -f "$RESULT" ] || { echo "Native server tests failed on Hytale $LABEL. See $SERVER/test-server.log" >&2; exit 1; }
  echo "[$LABEL] $(cat "$RESULT")"
fi
echo "Built $OUTPUT"
