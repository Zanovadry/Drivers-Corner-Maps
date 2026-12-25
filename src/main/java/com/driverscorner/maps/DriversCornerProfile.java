package com.driverscorner.maps;

import com.onthegomap.planetiler.FeatureCollector;
import com.onthegomap.planetiler.FeatureMerge;
import com.onthegomap.planetiler.Profile;
import com.onthegomap.planetiler.VectorTile;
import com.onthegomap.planetiler.geo.GeometryException;
import com.onthegomap.planetiler.reader.SourceFeature;
import com.onthegomap.planetiler.reader.osm.OsmElement;
import com.onthegomap.planetiler.reader.osm.OsmReader;
import com.onthegomap.planetiler.reader.osm.OsmRelationInfo;
import com.onthegomap.planetiler.util.ZoomFunction;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Planetiler profile for DriversCorner packs: roads, town markers and admin boundaries only. */
public final class DriversCornerProfile implements Profile {

  private final String packId;
  private final String packName;

  /**
   * @param packId stable id of the pack (e.g. "poland"); a newer pack with the same id replaces the
   *     older one on the phone, also when copied by hand
   * @param packName name shown in the app (e.g. "Polska")
   */
  public DriversCornerProfile(String packId, String packName) {
    this.packId = packId;
    this.packName = packName;
  }

  /** An administrative boundary relation one of whose member ways we are processing. */
  record AdminRelation(long id, int adminLevel) implements OsmRelationInfo {}

  @Override
  public List<OsmRelationInfo> preprocessOsmRelation(OsmElement.Relation relation) {
    return PackSchema.boundaryAdminLevel(relation.tags())
        .<List<OsmRelationInfo>>map(level -> List.of(new AdminRelation(relation.id(), level)))
        .orElse(null);
  }

  @Override
  public void processFeature(SourceFeature source, FeatureCollector features) {
    if (source.isPoint()) {
      processPlace(source, features);
    } else if (source.canBeLine()) {
      processRoad(source, features);
      processBoundary(source, features);
    }
  }

  private static void processPlace(SourceFeature source, FeatureCollector features) {
    Optional<PackSchema.Place> place = PackSchema.place(source.tags());
    if (place.isEmpty()) {
      return;
    }
    long population = PackSchema.population(source.tags());
    features
        .point(PackSchema.PLACES_LAYER)
        .setId(source.id())
        .setMinZoom(place.get().minZoom())
        .setAttr("class", place.get().placeClass())
        .setAttr("name", PackSchema.placeName(source.tags()))
        .setAttr("population", population > 0 ? population : null)
        // Bigger places first, so they win the label grid and the renderer's collision checks.
        .setSortKey(place.get().rank() * 1_000_000 - (int) Math.min(population / 10, 999_999))
        // Thin out markers on the overview zooms; from z12 every place stays, because the app
        // reads them back for trip names ("A → B").
        .setPointLabelGridSizeAndLimit(11, 64, 4)
        .setBufferPixels(64);
  }

  private static void processRoad(SourceFeature source, FeatureCollector features) {
    Optional<PackSchema.Road> found = PackSchema.road(source.tags());
    if (found.isEmpty()) {
      return;
    }
    PackSchema.Road road = found.get();
    Optional<Integer> oneway = PackSchema.oneway(source.tags(), road);
    features
        .line(PackSchema.ROADS_LAYER)
        // The OSM way id stays on max zoom tiles: discovered roads (stage 6) are stored per way.
        .setId(source.id())
        .setMinZoom(road.minZoom())
        .setAttr("class", road.roadClass())
        .setAttr("link", road.link() ? 1 : null)
        .setAttr("ref", source.getString("ref"))
        .setAttr("name", ZoomFunction.minZoom(12, source.getString("name")))
        .setAttr("oneway", ZoomFunction.minZoom(PackSchema.MAX_ZOOM, oneway.orElse(null)))
        .setMinPixelSize(0)
        .setPixelToleranceAtMaxZoom(0.125);
  }

  private static void processBoundary(SourceFeature source, FeatureCollector features) {
    if (!source.hasRelationInfo()
        || "yes".equals(source.getString("maritime"))
        || "coastline".equals(source.getString("natural"))) {
      return;
    }
    int minLevel = Integer.MAX_VALUE;
    for (OsmReader.RelationMember<AdminRelation> member :
        source.relationInfo(AdminRelation.class)) {
      minLevel = Math.min(minLevel, member.relation().adminLevel());
    }
    if (minLevel == Integer.MAX_VALUE) {
      return;
    }
    int adminLevel = minLevel;
    PackSchema.boundaryMinZoom(adminLevel)
        .ifPresent(
            minZoom ->
                features
                    .line(PackSchema.BOUNDARIES_LAYER)
                    .setMinZoom(minZoom)
                    .setAttr("admin_level", adminLevel)
                    .setMinPixelSize(0));
  }

  @Override
  public List<VectorTile.Feature> postProcessLayerFeatures(
      String layer, int zoom, List<VectorTile.Feature> items) throws GeometryException {
    if (PackSchema.BOUNDARIES_LAYER.equals(layer)) {
      return FeatureMerge.mergeLineStrings(items, 0.5, 0.1, 4);
    }
    // Below max zoom, way ids are not needed, so touching pieces of the same road are merged to
    // keep the pack small. Max zoom keeps one feature per OSM way.
    if (PackSchema.ROADS_LAYER.equals(layer) && zoom < PackSchema.MAX_ZOOM) {
      return FeatureMerge.mergeLineStrings(items, 0.5, 0.1, 4);
    }
    return items;
  }

  @Override
  public String name() {
    return "DriversCorner";
  }

  @Override
  public String description() {
    return "Roads, town markers and administrative boundaries for the DriversCorner app";
  }

  @Override
  public String attribution() {
    return OSM_ATTRIBUTION;
  }

  @Override
  public String version() {
    return Integer.toString(PackSchema.SCHEMA_VERSION);
  }

  @Override
  public Map<String, String> extraArchiveMetadata() {
    return Map.of(
        "driverscorner:schema", Integer.toString(PackSchema.SCHEMA_VERSION),
        "driverscorner:pack", packId,
        "driverscorner:name", packName);
  }
}
