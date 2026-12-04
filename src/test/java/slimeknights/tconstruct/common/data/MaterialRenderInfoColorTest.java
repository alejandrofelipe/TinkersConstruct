package slimeknights.tconstruct.common.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The generated material render info {@code color} (the tint used where a material has no texture: slimeskull skull, armor
 * and fishing hook fallbacks, tool part fallback) is the material palette's grey 216 color, ARGB like the palette. From
 * 1.21.4 to 3.18.3 the provider swapped red and blue on it (skyslime olive instead of teal); this catches that and a stale regen.
 */
class MaterialRenderInfoColorTest {
  private static final Path MATERIALS = Path.of("src/generated/resources/assets/tconstruct/tinkering/materials");
  /**
   * Materials whose {@code MaterialRenderInfoProvider} entry sets an explicit {@code .color(...)}, which wins over the
   * palette by design (the hand-picked tint differs from the grey 216 color). Paths relative to {@link #MATERIALS}.
   */
  private static final Set<String> EXPLICIT_COLOR = Set.of(
    "amethyst_bronze", "blazing_bone", "bronze", "cobalt", "constantan", "electrum", "enderslime_vine", "flint", "hepatizon",
    "invar", "lead", "leather", "nahuatl", "necronium", "necrotic_bone", "nicrosil", "osmium", "plated_slimewood",
    "scorched_stone", "silver", "skyslime_vine", "slimesteel", "steel", "string", "vine", "wood", "iron/oxidized", "rock/stone",
    "whitestone/composite");

  @Test
  void paletteMaterials_colorIsGrey216() throws IOException {
    List<String> wrong = new ArrayList<>();
    List<String> checked = new ArrayList<>();
    List<String> explicitSeen = new ArrayList<>();
    try (Stream<Path> files = Files.walk(MATERIALS)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
        String name = MATERIALS.relativize(file).toString().replace('\\', '/').replaceAll("\\.json$", "");
        JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        String grey216 = grey216(json);
        if (grey216 == null) {
          continue;
        }
        if (EXPLICIT_COLOR.contains(name)) {
          explicitSeen.add(name);
          continue;
        }
        checked.add(name);
        // the provider drops the palette alpha and writes the color opaque
        String expected = "FF" + grey216.substring(2).toUpperCase(Locale.ROOT);
        String actual = json.has("color") ? json.get("color").getAsString().toUpperCase(Locale.ROOT) : "(none)";
        if (!expected.equals(actual)) {
          wrong.add(name + ": color " + actual + ", palette grey 216 " + grey216);
        }
      }
    }
    assertThat(wrong).as("materials whose color is not their palette's grey 216 color").isEmpty();
    // guard against the walk silently matching nothing (moved folder, changed generator format)
    assertThat(checked).as("palette materials checked").hasSizeGreaterThan(50).contains("skyslime", "blaze", "blood", "enderslime");
    assertThat(explicitSeen).as("explicit color exceptions still present").containsExactlyInAnyOrderElementsOf(EXPLICIT_COLOR);
  }

  /** The grey 216 color of a {@code recolor_sprite} + {@code grey_to_color} generator, or null for any other generator */
  private static String grey216(JsonObject json) {
    if (!json.has("generator")) {
      return null;
    }
    JsonObject transformer = json.getAsJsonObject("generator").getAsJsonObject("transformer");
    if (transformer == null || !"tconstruct:recolor_sprite".equals(transformer.get("type").getAsString())) {
      return null;
    }
    JsonObject mapping = transformer.getAsJsonObject("color_mapping");
    if (!"tconstruct:grey_to_color".equals(mapping.get("type").getAsString())) {
      return null;
    }
    for (JsonElement entry : mapping.getAsJsonArray("palette")) {
      JsonObject pair = entry.getAsJsonObject();
      if (pair.get("grey").getAsInt() == 216) {
        return pair.get("color").getAsString();
      }
    }
    return null;
  }
}
