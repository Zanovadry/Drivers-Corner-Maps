"""Writes a tiny made-up OSM extract for checking the pack builder without a real download.

Usage: python scripts/make_test_extract.py out/test.osm.pbf

The area is a 2 km square near 50.0 N, 20.0 E with one of each kind of thing the pack keeps
(and a few it must leave out), so check_pack.py can tell whether the filter works.
"""

import sys

import osmium
from osmium.osm.mutable import Node, Relation, Way

LAT0, LON0 = 50.0, 20.0
STEP = 0.002  # about 140-220 m


def node(node_id, x, y, tags=None):
    return Node(id=node_id, location=(LON0 + x * STEP, LAT0 + y * STEP), tags=tags or {}, version=1)


def main(path):
    header = osmium.io.Header()
    # Real Geofabrik extracts carry this; write_index.py takes the pack's data date from it.
    header.set("osmosis_replication_timestamp", "2026-11-20T21:21:02Z")
    writer = osmium.SimpleWriter(path, header=header, overwrite=True)
    try:
        # OSM readers need nodes sorted by id: the place markers (1..5) first, then a grid of
        # nodes 0..9 x 0..9 with ids 1000 + 10*y + x.
        writer.add_node(node(1, 5, 5, {"place": "town", "name": "Testowo", "population": "12 345"}))
        writer.add_node(node(2, 1, 8, {"place": "village", "name": "Wólka"}))
        writer.add_node(node(3, 8, 1, {"place": "hamlet", "name": "Zagórze"}))
        writer.add_node(node(4, 2, 2, {"place": "island", "name": "Ignored"}))
        writer.add_node(node(5, 8, 8, {"place": "village", "name": "Устилуг", "name:pl": "Uściług"}))
        for y in range(10):
            for x in range(10):
                writer.add_node(node(1000 + 10 * y + x, x, y))

        def row(y, x0, x1):
            return [1000 + 10 * y + x for x in range(x0, x1 + 1)]

        def col(x, y0, y1):
            return [1000 + 10 * y + x for y in range(y0, y1 + 1)]

        ways = [
            (101, row(1, 0, 9), {"highway": "motorway", "ref": "A4", "name": "Autostrada A4"}),
            (102, col(1, 0, 9), {"highway": "primary", "ref": "7", "name": "Zakopiańska"}),
            (103, row(5, 0, 9), {"highway": "residential", "name": "Polna", "oneway": "yes"}),
            (104, col(5, 1, 3), {"highway": "motorway_link"}),
            (105, col(8, 0, 9), {"highway": "service"}),
            (106, col(7, 0, 9), {"highway": "track"}),
            (107, col(9, 0, 9), {"highway": "footway"}),
            (108, row(9, 0, 9), {}),  # boundary member, no tags of its own
            (109, col(0, 0, 9), {}),  # boundary member
        ]
        for way_id, nodes, tags in ways:
            writer.add_way(Way(id=way_id, nodes=nodes, tags=tags, version=1))

        writer.add_relation(
            Relation(
                id=201,
                members=[("w", 108, "outer"), ("w", 109, "outer")],
                tags={"type": "boundary", "boundary": "administrative", "admin_level": "7", "name": "Gmina Testowo"},
                version=1,
            )
        )
        writer.add_relation(
            Relation(
                id=202,
                members=[("w", 109, "outer")],
                tags={"type": "boundary", "boundary": "administrative", "admin_level": "4", "name": "Województwo"},
                version=1,
            )
        )
        writer.add_relation(
            Relation(
                id=203,
                members=[("w", 108, "outer")],
                tags={"type": "boundary", "boundary": "administrative", "admin_level": "9", "name": "Osiedle"},
                version=1,
            )
        )
    finally:
        writer.close()


if __name__ == "__main__":
    main(sys.argv[1])
