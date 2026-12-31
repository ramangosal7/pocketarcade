#!/usr/bin/env bash
# Compile the pure engines + AllTests on the JVM and run the suite.
set -e
cd "$(dirname "$0")/.."
OUT=/tmp/opencode/patest
rm -rf "$OUT" && mkdir -p "$OUT"
javac -d "$OUT" \
  app/src/main/java/io/github/ramangosal7/pocketarcade/Game.java \
  app/src/main/java/io/github/ramangosal7/pocketarcade/SnakeGame.java \
  tests/AllTests.java
java -cp "$OUT" io.github.ramangosal7.pocketarcade.AllTests
