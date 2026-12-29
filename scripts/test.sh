#!/bin/sh
set -eu
project=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$project"
: "${ANDROID_HOME:?Set ANDROID_HOME before testing}"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cp="dist/kiosk-plugin-sdk-1.jar:$ANDROID_HOME/platforms/android-35/android.jar"
javac --release 8 -encoding UTF-8 -cp "$cp" -d "$tmp"   tests/stubs/android/os/SystemClock.java src/local/luna/*.java tests/VoiceLifecycleCheck.java tests/RadarMotionCheck.java tests/TextRevealCheck.java tests/TextAlignmentCheck.java tests/SmoothScrollCheck.java tests/ReadingPagesCheck.java tests/TelemetryTextCheck.java
java -cp "$tmp:$cp" local.luna.VoiceLifecycleCheck
java -cp "$tmp:$cp" local.luna.RadarMotionCheck
java -cp "$tmp:$cp" local.luna.TextRevealCheck
java -cp "$tmp:$cp" local.luna.SmoothScrollCheck
java -cp "$tmp:$cp" local.luna.ReadingPagesCheck
java -cp "$tmp:$cp" local.luna.TelemetryTextCheck
java -cp "$tmp:$cp" local.luna.TextAlignmentCheck
node tests/WebBridgeCheck.js
node tests/RadarGridCheck.js
python3 tests/WebPerformanceCheck.py
python3 tests/RadarReferenceCheck.py
