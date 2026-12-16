#!/usr/bin/env bash
set -euo pipefail
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base=app/src/main/java/fr/intervalle/stepway
javac --release 17 -encoding UTF-8 -d "$out" "$base/Elm.java" "$base/X52.java" "$base/ReadOnlyPolicy.java" tests/ElmTest.java tests/ReadOnlyTest.java
java -cp "$out" fr.intervalle.stepway.ElmTest
java -cp "$out" fr.intervalle.stepway.ReadOnlyTest
