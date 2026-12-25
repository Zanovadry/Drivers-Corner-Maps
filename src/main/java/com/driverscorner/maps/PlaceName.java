package com.driverscorner.maps;

import com.ibm.icu.text.Transliterator;
import java.lang.Character.UnicodeScript;
import java.util.List;
import java.util.Map;

/**
 * The name a town marker gets in the pack: the Polish one, else one in Latin letters. The app's
 * bundled font has no other alphabet, and a place without letters it knows stays off the map.
 */
public final class PlaceName {
  private PlaceName() {}

  /** Tried in this order; the local name wins over English when it can be read. */
  private static final List<String> NAME_TAGS = List.of("name:pl", "name", "name:en", "int_name");

  /**
   * Last resort, mostly small villages. Spacing marks (soft signs, apostrophes: ʹ ʺ ʼ) and
   * combining marks that form no single letter are dropped and letters past Latin
   * Extended-B (ḗ) lose their accents, because the font lacks them.
   */
  private static final String TO_LATIN = "Any-Latin; NFC; [[:Mn:][:Lm:]’] Remove; [[:Latin:]-[\\u0000-\\u024F]] Latin-ASCII";

  // A Transliterator is not safe to share between Planetiler's worker threads.
  private static final ThreadLocal<Transliterator> LATIN =
      ThreadLocal.withInitial(() -> Transliterator.getInstance(TO_LATIN));

  /** The tags must hold a {@code name} (see {@link PackSchema#place}). */
  public static String of(Map<String, Object> tags) {
    for (String tag : NAME_TAGS) {
      if (tags.get(tag) instanceof String name && !name.isBlank() && isLatin(name)) {
        return name.strip();
      }
    }
    return LATIN.get().transliterate((String) tags.get("name")).strip();
  }

  private static boolean isLatin(String name) {
    return name.codePoints()
        .filter(Character::isLetter)
        .allMatch(letter -> UnicodeScript.of(letter) == UnicodeScript.LATIN);
  }
}
