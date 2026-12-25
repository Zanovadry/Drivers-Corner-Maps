package com.driverscorner.maps;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What goes into a DriversCorner map pack, and from which zoom. Pure rules on OSM tags, kept apart
 * from Planetiler so they can be unit tested.
 *
 * <p>The app's map style reads exactly these layer names and attributes. A change that breaks the
 * style or the app's own tile reading must bump {@link #SCHEMA_VERSION}, which the app checks
 * before using a pack.
 */
public final class PackSchema {
  private PackSchema() {}

  /** Version of the layers and attributes below. The app refuses packs with a newer major. */
  public static final int SCHEMA_VERSION = 1;

  public static final int MAX_ZOOM = 14;

  public static final String ROADS_LAYER = "roads";
  public static final String PLACES_LAYER = "places";
  public static final String BOUNDARIES_LAYER = "boundaries";

  /** A road kept in the pack: its class without the "_link" suffix, and whether it is a link. */
  public record Road(String roadClass, boolean link, int minZoom) {}

  /**
   * Roads a car drives on. Service roads (car parks, driveways) and tracks are left out: they make
   * up a large share of OSM ways and almost never belong to a trip worth recording.
   */
  private static final Map<String, Integer> ROAD_MIN_ZOOM =
      Map.of(
          "motorway", 4,
          "trunk", 5,
          "primary", 7,
          "secondary", 9,
          "tertiary", 10,
          "unclassified", 11,
          "residential", 12,
          "living_street", 13);

  private static final Map<String, Integer> LINK_MIN_ZOOM =
      Map.of(
          "motorway", 9,
          "trunk", 9,
          "primary", 10,
          "secondary", 11,
          "tertiary", 12);

  public static Optional<Road> road(Map<String, Object> tags) {
    Object highway = tags.get("highway");
    if (!(highway instanceof String value)) {
      return Optional.empty();
    }
    if ("yes".equals(tags.get("area"))) {
      return Optional.empty();
    }
    if (value.endsWith("_link")) {
      String base = value.substring(0, value.length() - "_link".length());
      Integer minZoom = LINK_MIN_ZOOM.get(base);
      return minZoom == null ? Optional.empty() : Optional.of(new Road(base, true, minZoom));
    }
    Integer minZoom = ROAD_MIN_ZOOM.get(value);
    return minZoom == null ? Optional.empty() : Optional.of(new Road(value, false, minZoom));
  }

  /** OSM oneway as the pack stores it: 1 along the way, -1 against it, absent when two-way. */
  public static Optional<Integer> oneway(Map<String, Object> tags, Road road) {
    Object oneway = tags.get("oneway");
    if ("yes".equals(oneway) || "1".equals(oneway) || "true".equals(oneway)) {
      return Optional.of(1);
    }
    if ("-1".equals(oneway) || "reverse".equals(oneway)) {
      return Optional.of(-1);
    }
    if ("no".equals(oneway)) {
      return Optional.empty();
    }
    // OSM implies oneway on motorways, their links and roundabouts.
    boolean implied =
        road.roadClass().equals("motorway")
            || "roundabout".equals(tags.get("junction"))
            || "circular".equals(tags.get("junction"));
    return implied ? Optional.of(1) : Optional.empty();
  }

  /** A town marker kept in the pack. */
  public record Place(String placeClass, int minZoom, int rank) {}

  private static final Map<String, Place> PLACES =
      Map.of(
          "city", new Place("city", 4, 1),
          "town", new Place("town", 7, 2),
          "village", new Place("village", 10, 3),
          "hamlet", new Place("hamlet", 12, 4));

  public static Optional<Place> place(Map<String, Object> tags) {
    Object place = tags.get("place");
    if (!(place instanceof String value) || !(tags.get("name") instanceof String)) {
      return Optional.empty();
    }
    return Optional.ofNullable(PLACES.get(value));
  }

  /** Where a place's name is looked for, in this order. */
  private static final List<String> PLACE_NAME_TAGS = List.of("name:pl", "name", "int_name", "name:en");

  /**
   * The name a place is shown under: Polish where OSM has one, then the local one, then an
   * international one. Only names in Latin letters count, because the app's map font has no others
   * and leaves such a place without a name. A place with no Latin name at all keeps its local one.
   */
  public static String placeName(Map<String, Object> tags) {
    for (String tag : PLACE_NAME_TAGS) {
      if (tags.get(tag) instanceof String name && !name.isBlank() && isLatin(name)) {
        return name;
      }
    }
    return (String) tags.get("name");
  }

  private static boolean isLatin(String text) {
    return text.codePoints()
        .filter(Character::isLetter)
        .allMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN);
  }

  /** Population from the OSM tag, or 0 when missing or unreadable (e.g. "ok. 300"). */
  public static long population(Map<String, Object> tags) {
    Object population = tags.get("population");
    if (!(population instanceof String value)) {
      return 0;
    }
    try {
      return Long.parseLong(value.replace(" ", "").replace(",", "").replace(".", ""));
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  /**
   * Administrative levels kept: country (2), voivodeship (4), county (6), municipality (7). These
   * are the Polish meanings; other countries use the same numbers for comparable units.
   */
  public static Optional<Integer> boundaryMinZoom(int adminLevel) {
    return switch (adminLevel) {
      case 2 -> Optional.of(0);
      case 4 -> Optional.of(5);
      case 6 -> Optional.of(8);
      case 7 -> Optional.of(10);
      default -> Optional.empty();
    };
  }

  /** admin_level of an administrative boundary relation, or empty if it is not one we keep. */
  public static Optional<Integer> boundaryAdminLevel(Map<String, Object> relationTags) {
    if (!"boundary".equals(relationTags.get("type"))
        || !"administrative".equals(relationTags.get("boundary"))) {
      return Optional.empty();
    }
    if (!(relationTags.get("admin_level") instanceof String level)) {
      return Optional.empty();
    }
    try {
      int adminLevel = Integer.parseInt(level.trim());
      return boundaryMinZoom(adminLevel).map(minZoom -> adminLevel);
    } catch (NumberFormatException e) {
      return Optional.empty();
    }
  }
}
