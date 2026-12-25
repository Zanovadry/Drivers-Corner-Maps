package com.driverscorner.maps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PackSchemaTest {

  @Test
  void keepsDrivableRoadsWithTheirClass() {
    assertEquals(
        Optional.of(new PackSchema.Road("motorway", false, 4)),
        PackSchema.road(Map.of("highway", "motorway")));
    assertEquals(
        Optional.of(new PackSchema.Road("residential", false, 12)),
        PackSchema.road(Map.of("highway", "residential")));
  }

  @Test
  void keepsLinksUnderTheirBaseClass() {
    assertEquals(
        Optional.of(new PackSchema.Road("primary", true, 10)),
        PackSchema.road(Map.of("highway", "primary_link")));
  }

  @Test
  void leavesOutServiceRoadsTracksPathsAndAreas() {
    assertTrue(PackSchema.road(Map.of("highway", "service")).isEmpty());
    assertTrue(PackSchema.road(Map.of("highway", "track")).isEmpty());
    assertTrue(PackSchema.road(Map.of("highway", "footway")).isEmpty());
    assertTrue(PackSchema.road(Map.of("highway", "residential", "area", "yes")).isEmpty());
    assertTrue(PackSchema.road(Map.of("building", "yes")).isEmpty());
  }

  @Test
  void readsOnewayIncludingImpliedOnes() {
    PackSchema.Road primary = new PackSchema.Road("primary", false, 7);
    PackSchema.Road motorway = new PackSchema.Road("motorway", false, 4);
    assertEquals(Optional.of(1), PackSchema.oneway(Map.of("oneway", "yes"), primary));
    assertEquals(Optional.of(-1), PackSchema.oneway(Map.of("oneway", "-1"), primary));
    assertEquals(Optional.empty(), PackSchema.oneway(Map.of(), primary));
    assertEquals(Optional.of(1), PackSchema.oneway(Map.of(), motorway));
    assertEquals(Optional.empty(), PackSchema.oneway(Map.of("oneway", "no"), motorway));
    assertEquals(Optional.of(1), PackSchema.oneway(Map.of("junction", "roundabout"), primary));
  }

  @Test
  void keepsNamedTownsVillagesAndHamlets() {
    assertEquals("town", PackSchema.place(Map.of("place", "town", "name", "Wieliczka")).get().placeClass());
    assertEquals("hamlet", PackSchema.place(Map.of("place", "hamlet", "name", "Zagórze")).get().placeClass());
    assertTrue(PackSchema.place(Map.of("place", "village")).isEmpty());
    assertTrue(PackSchema.place(Map.of("place", "island", "name", "Wolin")).isEmpty());
  }

  @Test
  void readsPopulationLeniently() {
    assertEquals(771069, PackSchema.population(Map.of("population", "771069")));
    assertEquals(12345, PackSchema.population(Map.of("population", "12 345")));
    assertEquals(0, PackSchema.population(Map.of("population", "ok. 300")));
    assertEquals(0, PackSchema.population(Map.of()));
  }

  @Test
  void keepsCountryVoivodeshipCountyAndMunicipalityBoundaries() {
    Map<String, Object> county =
        Map.of("type", "boundary", "boundary", "administrative", "admin_level", "6");
    assertEquals(Optional.of(6), PackSchema.boundaryAdminLevel(county));
    Map<String, Object> village =
        Map.of("type", "boundary", "boundary", "administrative", "admin_level", "8");
    assertTrue(PackSchema.boundaryAdminLevel(village).isEmpty());
    Map<String, Object> park =
        Map.of("type", "boundary", "boundary", "national_park", "admin_level", "4");
    assertTrue(PackSchema.boundaryAdminLevel(park).isEmpty());
  }

  @Test
  void placesTakeThePolishNameThenAnyLatinOne() {
    assertEquals("Kraków", PackSchema.placeName(Map.of("name", "Kraków")));
    assertEquals("Lwów", PackSchema.placeName(Map.of("name", "Львів", "name:pl", "Lwów", "name:en", "Lviv")));
    assertEquals("Ustyluh", PackSchema.placeName(Map.of("name", "Устилуг", "name:en", "Ustyluh")));
    assertEquals("Bagrationovsk", PackSchema.placeName(Map.of("name", "Багратионовск", "int_name", "Bagrationovsk")));
    assertEquals("Košice", PackSchema.placeName(Map.of("name", "Košice", "name:en", "Kosice")));
  }

  @Test
  void placesWithNoLatinNameKeepTheirLocalOne() {
    assertEquals("Нове", PackSchema.placeName(Map.of("name", "Нове", "name:pl", " ", "name:en", "Нове")));
  }
}
