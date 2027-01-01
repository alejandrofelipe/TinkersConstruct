package slimeknights.tconstruct.common.data;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * No block or item model JSON of Tinkers or Mantle may use the {@code "shade"} key. 26.3 replaced the element's
 * {@code "shade": false} with {@code "shade_direction_override": "up"} (the direction whose shading the faces take) and
 * ignores the old key without a warning, so an unshaded element silently gets directional shading again. A face-level
 * {@code "shade"} was never read, so it is dead data and goes too.
 */
class ModelShadeKeyTest {
  /** Tinkers runs its tests from its own project folder; Mantle is the composite build next to it ({@code settings.gradle}) */
  private static final List<Path> RESOURCE_ROOTS = List.of(
    Path.of("src/main/resources/assets"),
    Path.of("src/generated/resources/assets"),
    Path.of("../repo/src/main/resources/assets"),
    Path.of("../repo/src/generated/resources/assets"));
  /** The exact key: {@code "shade_direction_override"} does not match, since the quote must follow {@code shade} */
  private static final Pattern SHADE_KEY = Pattern.compile("\"shade\"\\s*:");

  @Test
  void modelsDoNotUseTheRemovedShadeKey() throws IOException {
    assertThat(Path.of("../repo/src/main/resources")).as("Mantle checkout next to Tinkers").isDirectory();
    List<String> hits = new ArrayList<>();
    int scanned = 0;
    for (Path root : RESOURCE_ROOTS) {
      if (!Files.isDirectory(root)) {
        continue;
      }
      try (Stream<Path> files = Files.walk(root)) {
        for (Path file : files.filter(ModelShadeKeyTest::isModel).toList()) {
          scanned++;
          List<String> lines = Files.readAllLines(file);
          for (int i = 0; i < lines.size(); i++) {
            if (SHADE_KEY.matcher(lines.get(i)).find()) {
              hits.add(root.relativize(file) + ":" + (i + 1));
            }
          }
        }
      }
    }
    // control: the walk must reach the models, or an empty pass would prove nothing
    assertThat(scanned).as("model files scanned").isGreaterThan(100);
    assertThat(hits).as("models with \"shade\", use \"shade_direction_override\": \"up\" for \"shade\": false, drop it otherwise").isEmpty();
  }

  /** A JSON file below a {@code models} folder of a namespace */
  private static boolean isModel(Path path) {
    if (!path.toString().endsWith(".json")) {
      return false;
    }
    for (Path segment : path) {
      if ("models".equals(segment.toString())) {
        return true;
      }
    }
    return false;
  }
}
