package com.driverscorner.maps;

import com.onthegomap.planetiler.Planetiler;
import com.onthegomap.planetiler.config.Arguments;
import java.nio.file.Path;

/**
 * Builds one pack from an OSM extract.
 *
 * <pre>
 * java -Xmx8g -jar target/map-packs-1-with-deps.jar \
 *   --osm_path=data/poland-latest.osm.pbf --output=out/poland.pmtiles \
 *   --pack_id=poland --pack_name=Polska
 * </pre>
 *
 * Any other Planetiler option (--threads, --tmpdir, ...) is passed through.
 */
public final class BuildPack {
  private BuildPack() {}

  public static void main(String[] args) throws Exception {
    Arguments arguments = Arguments.fromArgsOrConfigFile(args).orElse(Arguments.of("maxzoom", PackSchema.MAX_ZOOM));
    Path osmPath = Path.of(arguments.getString("osm_path", "OSM extract (.osm.pbf) to build from", ""));
    Path output = Path.of(arguments.getString("output", "pmtiles file to write", "out/pack.pmtiles"));
    String packId = arguments.getString("pack_id", "stable pack id, e.g. poland", "");
    String packName = arguments.getString("pack_name", "pack name shown in the app", "");
    if (osmPath.toString().isEmpty() || packId.isEmpty() || packName.isEmpty()) {
      throw new IllegalArgumentException("--osm_path, --pack_id and --pack_name are required");
    }
    Planetiler.create(arguments)
        .setProfile(new DriversCornerProfile(packId, packName))
        .addOsmSource("osm", osmPath)
        .overwriteOutput(output)
        .run();
  }
}
