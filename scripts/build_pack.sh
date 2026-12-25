#!/usr/bin/env bash
# Downloads one country's extract, builds its pack into out/<id>.pmtiles and checks it.
#
# Usage: scripts/build_pack.sh <pack id from packs.json>
#
# Needs the built jar (mvn package) and the Python tools (requirements.txt).
set -euo pipefail

id=$1
row=$(jq -ce --arg id "$id" '.packs[] | select(.id == $id)' packs.json)
name=$(jq -r .name <<<"$row")
url="https://download.geofabrik.de/$(jq -r .geofabrik <<<"$row")-latest.osm.pbf"

# Geofabrik now and then refuses a connection for a moment, which curl does not retry on its own.
fetch=(curl -fsSL --retry 10 --retry-delay 30 --retry-all-errors)

mkdir -p data out
echo "$id from $url"
"${fetch[@]}" -o "data/$id.osm.pbf" "$url"
# Geofabrik's checksum names the remote file; compare the hash only.
expected=$("${fetch[@]}" "$url.md5" | cut -d' ' -f1)
actual=$(md5sum "data/$id.osm.pbf" | cut -d' ' -f1)
if [ "$expected" != "$actual" ]; then
  echo "md5 mismatch for $id"
  exit 1
fi
java -Xmx10g -jar target/map-packs-1-with-deps.jar \
  --osm_path="data/$id.osm.pbf" --output="out/$id.pmtiles" --tmpdir="data/tmp-$id" \
  --pack_id="$id" --pack_name="$name"
python scripts/check_pack.py "out/$id.pmtiles"
rm -rf "data/$id.osm.pbf" "data/tmp-$id"
