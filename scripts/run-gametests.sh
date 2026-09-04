#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

log_file="$(mktemp)"
trap 'rm -f "$log_file"' EXIT

./gradlew runGameTestServer | tee "$log_file"
grep -Eq '========= [1-9][0-9]* GAME TESTS COMPLETE' "$log_file"
