# DriversCorner map packs

Offline map packs for the DriversCorner app: the road network by class, town markers and
administrative boundaries, built from [Geofabrik](https://download.geofabrik.de/)'s
OpenStreetMap extracts. Nothing else (no buildings, POIs, terrain or water).

A scheduled workflow (`.github/workflows/build-packs.yml`) rebuilds every pack once a month and
publishes it as a GitHub Release. The app downloads only when its owner taps to do so, from

```
https://github.com/Zanovadry/Drivers-Corner-Maps/releases/latest/download/index.json
https://github.com/Zanovadry/Drivers-Corner-Maps/releases/latest/download/<id>.pmtiles
```

and checks every pack against the SHA-256 in `index.json` before using it. A pack can also be
copied to the phone by hand.

## Contents

- `packs.json`: which packs to build (`id`, display name, Geofabrik path).
- `src/main/java/com/driverscorner/maps/`: the [Planetiler](https://github.com/onthegomap/planetiler)
  profile. `PackSchema.java` holds every rule on which OSM features go in and from which zoom;
  the app's map style depends on its layer names and attributes (`SCHEMA_VERSION`).
- `scripts/make_test_extract.py`: a tiny made-up OSM extract for testing without a download.
- `scripts/check_pack.py`: checks a built pack before it is published.
- `scripts/write_index.py`: writes `index.json` (size, SHA-256, data date, bounds per pack).

## Pack format (schema 1)

PMTiles, vector tiles (MVT, gzip), zoom 0–14.

| Layer | Geometry | Attributes |
|---|---|---|
| `roads` | line | `class` (motorway, trunk, primary, secondary, tertiary, unclassified, residential, living_street), `link` (1 for slip roads), `ref`, `name` (z12+), `oneway` (1 or -1, z14). At z14 each feature is one OSM way, with the way id as the feature id; below z14 touching pieces are merged |
| `places` | point | `class` (city, town, village, hamlet), `name` (Polish where OSM has it, else the local one, or an international one where that is not in Latin letters), `population`. All places from z12 |
| `boundaries` | line | `admin_level` (2 country, 4 voivodeship, 6 county, 7 municipality) |

## Building on a PC

Needs Java 21, Maven and Python 3.

```
pip install -r requirements.txt
mvn package
curl -o poland.osm.pbf https://download.geofabrik.de/europe/poland-latest.osm.pbf
java -Xmx8g -jar target/map-packs-1-with-deps.jar --osm_path=poland.osm.pbf --output=out/poland.pmtiles --pack_id=poland --pack_name=Polska
python scripts/check_pack.py out/poland.pmtiles
```

## Licence

Map data © OpenStreetMap contributors, available under the
[Open Database License](https://opendatacommons.org/licenses/odbl/). The code in this repository
is MIT licensed.
