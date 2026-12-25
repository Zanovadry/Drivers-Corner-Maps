"""Writes index.json, the list of packs the app reads before downloading one.

Usage: python scripts/write_index.py packs.json out/ out/index.json

A pack in packs.json without out/<id>.pmtiles is left out of the list, so one country that could not
be built does not hold back the others. The app's parser for this file is
src/maps/packIndex.ts in DriversCorner; keep the two in step and bump FORMAT_VERSION on a change
the app could misread.
"""

import hashlib
import json
import os
import sys

from pmtiles.reader import MmapSource, Reader

FORMAT_VERSION = 1


def sha256_of(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def describe(pack, out_dir):
    file_name = f"{pack['id']}.pmtiles"
    path = os.path.join(out_dir, file_name)
    with open(path, "rb") as f:
        reader = Reader(MmapSource(f))
        header = reader.header()
        metadata = reader.metadata()
    if metadata.get("driverscorner:pack") != pack["id"]:
        raise SystemExit(f"{file_name}: built as pack {metadata.get('driverscorner:pack')!r}")
    # Planetiler stores the extract's replication time; Geofabrik extracts always carry one.
    data_time = metadata.get("planetiler:osm:osmosisreplicationtime", "")
    if not data_time or data_time.startswith("1970"):
        raise SystemExit(f"{file_name}: no OSM data date in metadata")
    bounds = [
        header["min_lon_e7"] / 1e7,
        header["min_lat_e7"] / 1e7,
        header["max_lon_e7"] / 1e7,
        header["max_lat_e7"] / 1e7,
    ]
    return {
        "id": pack["id"],
        "name": pack["name"],
        "file": file_name,
        "sizeBytes": os.path.getsize(path),
        "sha256": sha256_of(path),
        "dataDate": data_time[:10],
        "schemaVersion": int(metadata["driverscorner:schema"]),
        "bounds": [round(value, 5) for value in bounds],
    }


def main(packs_path, out_dir, index_path):
    with open(packs_path, encoding="utf-8") as f:
        packs = json.load(f)["packs"]
    present = [pack for pack in packs if os.path.exists(os.path.join(out_dir, f"{pack['id']}.pmtiles"))]
    if not present:
        raise SystemExit(f"no pack in {out_dir}")
    for pack in packs:
        if pack not in present:
            print(f"WARNING: {pack['id']} has no pack file, left out", file=sys.stderr)
    index = {"formatVersion": FORMAT_VERSION, "packs": [describe(pack, out_dir) for pack in present]}
    with open(index_path, "w", encoding="utf-8") as f:
        json.dump(index, f, ensure_ascii=False, indent=2)
        f.write("\n")
    print(json.dumps(index, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main(*sys.argv[1:4])
