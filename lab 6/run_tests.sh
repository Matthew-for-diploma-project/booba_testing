#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if mvn -B "-Dheadless=${HEADLESS:-true}" "$@" test; then
  result=0
else
  result=$?
fi
echo "Screenshots: target/screenshots/"
echo "JUnit results: target/surefire-reports/"
echo "Counts and results: target/results/"
exit "$result"
