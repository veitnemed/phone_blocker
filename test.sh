#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/test
javac --release 11 -encoding UTF-8 -d build/test app/src/main/java/org/phoneblocker/android/{Rules,Deadline,Secret}.java test/Checks.java
java -cp build/test org.phoneblocker.android.Checks
