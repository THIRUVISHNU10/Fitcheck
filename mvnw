#!/bin/sh
set -e
if command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
fi
MVN_BASE="$HOME/.m2/wrapper/dists/apache-maven-3.9.9"
MVN_BIN="$MVN_BASE/apache-maven-3.9.9/bin/mvn"
if [ ! -x "$MVN_BIN" ]; then
  mkdir -p "$MVN_BASE"
  URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip"
  ZIP="$MVN_BASE/apache-maven-3.9.9-bin.zip"
  curl -fsSL "$URL" -o "$ZIP"
  unzip -q -o "$ZIP" -d "$MVN_BASE"
  rm -f "$ZIP"
fi
exec "$MVN_BIN" "$@"
