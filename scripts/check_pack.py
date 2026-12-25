"""Checks a built pack and prints what is in it.

Usage:
  python scripts/check_pack.py out/poland.pmtiles            # sanity checks for a real pack
  python scripts/check_pack.py out/test.pmtiles --test-extract  # exact checks for make_test_extract.py

Exits non-zero when a check fails, so the workflow never publishes a broken pack.
"""

import argparse
import collections
import gzip
import json
import os
import sys

import mapbox_vector_tile
from pmtiles.reader import MmapSource, Reader, all_tiles
from pmtiles.tile import Compression

SCHEMA_VERSION = "1"
# MapLibre parses every visible tile on the phone. Tiles over a few hundred KB (compressed) make
# panning stutter on older phones; over this limit the pack is not published.
MAX_TILE_BYTES = 1_000_000
WARN_TILE_BYTES = 400_000
# GitHub refuses release files of 2 GiB and more; a country this big has to be split into regions.
MAX_PACK_BYTES = 2**31 - 1
LAYERS = {"roads", "places", "boundaries"}


def decode(tile_bytes, compression):
    if compression == Compression.GZIP:
        tile_bytes = gzip.decompress(tile_bytes)
    return mapbox_vector_tile.decode(tile_bytes)


def fail(message):
    print(f"FAIL: {message}")
    sys.exit(1)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("path")
    parser.add_argument("--test-extract", action="store_true")
    args = parser.parse_args()

    pack_bytes = os.path.getsize(args.path)
    if pack_bytes > MAX_PACK_BYTES:
        fail(f"the pack is {pack_bytes / 1e6:.0f} MB, too big for a GitHub Release")

    with open(args.path, "rb") as f:
        reader = Reader(MmapSource(f))
        header = reader.header()
        metadata = reader.metadata()
        print("header:", {k: header[k] for k in ("min_zoom", "max_zoom", "tile_type", "tile_compression")})
        print("metadata:", json.dumps({k: v for k, v in metadata.items() if k != "vector_layers"}, ensure_ascii=False))

        if metadata.get("driverscorner:schema") != SCHEMA_VERSION:
            fail(f"driverscorner:schema is {metadata.get('driverscorner:schema')!r}, expected {SCHEMA_VERSION}")
        for key in ("driverscorner:pack", "driverscorner:name"):
            if not metadata.get(key):
                fail(f"{key} missing from metadata")
        layer_ids = {layer["id"] for layer in metadata.get("vector_layers", [])}
        if not layer_ids <= LAYERS:
            fail(f"unexpected layers {sorted(layer_ids - LAYERS)}")
        if header["max_zoom"] != 14:
            fail(f"max zoom is {header['max_zoom']}, expected 14")

        features = collections.defaultdict(list)  # (zoom, layer) -> [feature]
        sizes = collections.defaultdict(list)  # zoom -> [compressed tile bytes]
        biggest = {}  # zoom -> (bytes, x, y)
        for (z, x, y), tile_bytes in all_tiles(reader.get_bytes):
            sizes[z].append(len(tile_bytes))
            if len(tile_bytes) > biggest.get(z, (0,))[0]:
                biggest[z] = (len(tile_bytes), x, y)
            # Decoding every tile of a country takes too long; the feature counts use a sample.
            if not args.test_extract and z >= 10 and (x + y) % 16 != 0:
                continue
            for layer, content in decode(tile_bytes, header["tile_compression"]).items():
                features[(z, layer)].extend(content["features"])

    print("zoom  tiles   total MB   mean KB   biggest KB (x/y)")
    for z in sorted(sizes):
        total = sum(sizes[z])
        size, x, y = biggest[z]
        print(f"z{z:>2} {len(sizes[z]):>7} {total / 1e6:>10.1f} {total / len(sizes[z]) / 1e3:>9.1f} {size / 1e3:>10.1f} ({x}/{y})")
        if size > WARN_TILE_BYTES:
            print(f"WARNING: z{z} tile {x}/{y} is {size / 1e3:.0f} KB")
    worst = max(size for size, _, _ in biggest.values())
    if worst > MAX_TILE_BYTES:
        fail(f"a tile is {worst / 1e3:.0f} KB, over {MAX_TILE_BYTES / 1e3:.0f} KB")

    print("feature counts (z10+ sampled 1 in 16 for real packs):")
    for key in sorted(features):
        classes = collections.Counter(
            f["properties"].get("class", f["properties"].get("admin_level")) for f in features[key]
        )
        print(f"z{key[0]:>2} {key[1]:<10} {len(features[key]):>7} {dict(classes)}")

    for layer in LAYERS:
        if not features.get((14, layer)):
            fail(f"no {layer} at z14")

    if args.test_extract:
        check_test_extract(features)
    print("OK")


def check_test_extract(features):
    roads14 = features[(14, "roads")]
    road_ids = {f["id"] for f in roads14}
    if road_ids != {101, 102, 103, 104}:
        fail(f"z14 road way ids {sorted(road_ids)}, expected motorway, primary, residential, link")
    by_id = {f["id"]: f["properties"] for f in roads14}
    if by_id[101].get("ref") != "A4" or by_id[101].get("oneway") != 1:
        fail(f"motorway attributes {by_id[101]}")
    if by_id[103].get("name") != "Polna" or by_id[103].get("oneway") != 1:
        fail(f"residential attributes {by_id[103]}")
    if by_id[104].get("class") != "motorway" or by_id[104].get("link") != 1:
        fail(f"link attributes {by_id[104]}")
    if "oneway" in by_id[102]:
        fail("two-way primary has oneway")

    if any("residential" == f["properties"]["class"] for f in features.get((11, "roads"), [])):
        fail("residential road below z12")
    if any("name" in f["properties"] for f in features.get((11, "roads"), [])):
        fail("road name below z12")
    if not any(f["properties"]["class"] == "motorway" for f in features.get((6, "roads"), [])):
        fail("no motorway at z6 (the test road is too short to survive merging at z4-5)")

    places = {f["properties"]["name"]: f["properties"] for f in features[(14, "places")]}
    if set(places) != {"Testowo", "Niżankowice", "Ustilug"}:
        fail(f"places {sorted(places)}")
    if places["Testowo"].get("population") != 12345:
        fail(f"population {places['Testowo']}")

    levels = {f["properties"]["admin_level"] for f in features[(14, "boundaries")]}
    if levels != {4, 7}:
        fail(f"boundary levels {sorted(levels)}, expected 4 (shared way) and 7")


if __name__ == "__main__":
    main()
