#!/usr/bin/env bash
# Prints the CHANGELOG.md section of a version (the lines under its "## <version>" heading),
# which the Release workflow publishes as the release notes. Fails when the section is missing
# or empty, so a version cannot be released without written notes.
#
#   scripts/release-notes.sh 1.1
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "usage: $0 <version>" >&2
  exit 2
fi
version="$1"
changelog="$(dirname "$0")/../CHANGELOG.md"

notes="$(awk -v heading="## $version" '
  $0 == heading { inside = 1; next }
  inside && /^## / { exit }
  inside { print }
' "$changelog" | sed -e '/./,$!d' | sed -e ':a' -e '/^\n*$/{$d;N;ba' -e '}')"

if [[ -z "${notes//[[:space:]]/}" ]]; then
  echo "error: CHANGELOG.md has no notes under '## $version'" >&2
  exit 1
fi
printf '%s\n' "$notes"
