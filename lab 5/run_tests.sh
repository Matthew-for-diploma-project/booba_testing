#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ -z "${LITECART_ADMIN_PASSWORD:-}" ]]; then
  read -rsp "LiteCart admin password: " LITECART_ADMIN_PASSWORD
  printf '\n'
fi
export LITECART_ADMIN_PASSWORD
if mvn -B "-Dheadless=${HEADLESS:-true}" "$@" test; then
  result=0
else
  result=$?
fi
echo "Screenshots: target/screenshots/"
echo "JUnit results: target/surefire-reports/"
exit "$result"
