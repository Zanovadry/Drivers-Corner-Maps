#!/usr/bin/env bash
# For every pack in packs.json missing from out/, downloads the one in the newest release, so a
# country that failed to build this time does not disappear from the app's list.
#
# Needs gh with GH_TOKEN. Stops when out/ holds no new pack at all, or when a download fails.
set -euo pipefail

if ! compgen -G "out/*.pmtiles" >/dev/null; then
  echo "no pack was built, nothing to publish"
  exit 1
fi
published=$(gh release view --json assets --jq '.assets[].name')
for id in $(jq -r '.packs[].id' packs.json); do
  file="$id.pmtiles"
  if [ -e "out/$file" ]; then continue; fi
  if grep -qxF "$file" <<<"$published"; then
    echo "::warning::$id was not built, keeping the pack from the previous release"
    gh release download --pattern "$file" --dir out
  else
    echo "::warning::$id was not built and was never published, leaving it out"
  fi
done
