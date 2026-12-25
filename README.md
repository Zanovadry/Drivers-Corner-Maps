# DriversCorner map packs

Offline map packs for the DriversCorner app: the road network by class, town markers and
administrative boundaries, built from [Geofabrik](https://download.geofabrik.de/)'s
OpenStreetMap extracts. Nothing else (no buildings, POIs, terrain or water).

A scheduled workflow (`.github/workflows/build-packs.yml`) rebuilds every pack once a month and
publishes them as one GitHub Release. Each country builds on its own machine; one that fails keeps its
pack from the previous release and turns the run red. The app downloads only when its owner taps to do so, from

```
https://github.com/Zanovadry/Drivers-Corner-Maps/releases/latest/download/index.json
https://github.com/Zanovadry/Drivers-Corner-Maps/releases/latest/download/<id>.pmtiles
```

and checks every pack against the SHA-256 in `index.json` before using it. A pack can also be
copied to the phone by hand.

## Contents

- `packs.json`: which packs to build (`id`, display name, Geofabrik path). To add a country, add a
  line; never change a published `id`, because phones match updates by it. A pack must stay under
  2 GiB (GitHub's limit for a release file); split a bigger country into Geofabrik's regions.
- `src/main/java/com/driverscorner/maps/`: the [Planetiler](https://github.com/onthegomap/planetiler)
  profile. `PackSchema.java` holds every rule on which OSM features go in and from which zoom;
  the app's map style depends on its layer names and attributes (`SCHEMA_VERSION`).
- `scripts/make_test_extract.py`: a tiny made-up OSM extract for testing without a download.
- `scripts/check_pack.py`: checks a built pack before it is published.
- `scripts/build_pack.sh`: downloads one country's extract, builds its pack and checks it.
- `scripts/keep_previous_packs.sh`: takes packs that failed to build from the previous release.
- `scripts/write_index.py`: writes `index.json` (size, SHA-256, data date, bounds per pack).

## Pack format (schema 1)

PMTiles, vector tiles (MVT, gzip), zoom 0–14.

| Layer | Geometry | Attributes |
|---|---|---|
| `roads` | line | `class` (motorway, trunk, primary, secondary, tertiary, unclassified, residential, living_street), `link` (1 for slip roads), `ref`, `name` (z12+), `oneway` (1 or -1, z14). At z14 each feature is one OSM way, with the way id as the feature id; below z14 touching pieces are merged |
| `places` | point | `class` (city, town, village, hamlet), `name` (the Polish name, else one in Latin letters: `PlaceName.java`), `population`. All places from z12 |
| `boundaries` | line | `admin_level` (2 country, 4 voivodeship, 6 county, 7 municipality) |

## Building on a PC

Needs Java 21, Maven, Python 3, `curl` and `jq`.

```
pip install -r requirements.txt
mvn package
scripts/build_pack.sh poland
```

To try a build on GitHub without publishing, run the workflow by hand with "Publish" switched off;
the packs are then kept with the run for three days.

## Licence

Map data © OpenStreetMap contributors, available under the
[Open Database License](https://opendatacommons.org/licenses/odbl/). The code in this repository
is MIT licensed.
