package com.driverscorner.maps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PlaceNameTest {

  @Test
  void takesThePolishNameFirst() {
    assertEquals("Drezno", PlaceName.of(Map.of("name", "Dresden", "name:pl", "Drezno")));
    assertEquals("Lwów", PlaceName.of(Map.of("name", "Львів", "name:pl", "Lwów", "name:en", "Lviv")));
  }

  @Test
  void keepsALocalNameInLatinLetters() {
    assertEquals("Görlitz", PlaceName.of(Map.of("name", "Görlitz", "name:en", "Goerlitz")));
    assertEquals("Šiauliai", PlaceName.of(Map.of("name", "Šiauliai")));
    assertEquals("Bautzen - Budyšin", PlaceName.of(Map.of("name", "Bautzen - Budyšin")));
  }

  @Test
  void takesTheEnglishOrInternationalNameForOtherAlphabets() {
    assertEquals("Ustyluh", PlaceName.of(Map.of("name", "Устилуг", "name:en", "Ustyluh", "int_name", "Ustilug")));
    assertEquals("Ustilug", PlaceName.of(Map.of("name", "Устилуг", "int_name", "Ustilug")));
  }

  @Test
  void skipsTranslationsThatAreBlankOrNotLatin() {
    assertEquals("Ustyluh", PlaceName.of(Map.of("name", "Устилуг", "name:pl", " ", "name:en", "Ustyluh")));
    assertEquals("Ustyluh", PlaceName.of(Map.of("name", "Устилуг", "name:pl", "Устилуг", "name:en", "Ustyluh")));
  }

  @Test
  void spellsOutANameWithNoLatinForm() {
    for (String name : new String[] {"Нижанковичі", "Багратионовск", "Стрільськ", "Велике Під’їзне", "Αθήνα"}) {
      String latin = PlaceName.of(Map.of("name", name));
      // Only letters the app's bundled font has: up to Latin Extended-B, no combining marks.
      assertTrue(latin.codePoints().allMatch(c -> c < 0x250), name + " became " + latin);
      assertTrue(latin.length() >= name.length() - 2, name + " became " + latin);
    }
  }
}
