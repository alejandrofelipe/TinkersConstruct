package slimeknights.tconstruct.common.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tool item definitions ({@code assets/tconstruct/items/<tool>.json}) dispatch on every use state the legacy {@code tool_models/<tool>.json}
 * overrides did (1.21.1 {@code ItemOverrides}: the last override whose predicates all hold wins, a predicate holds when the property value is at
 * least its threshold). From 1.21.4 to 3.18.1 the definitions only dispatched on {@code tconstruct:broken}, so the pulling, charging, blocking,
 * throwing, cast and ammo models never showed.
 * <p>
 * For each tool with overrides, the legacy overrides and the generated tree are evaluated on every combination of representative property values
 * (below every threshold, or each threshold). Each legacy model must map to one generated leaf, and distinct legacy models to distinct leaves;
 * each leaf must carry its legacy model's content ({@link #checkLeafContent}), and the {@code tconstruct:} transform models of the leaves (and
 * their parents) must exist.
 */
class ToolItemModelUseStatesTest {
  private static final Path GENERATED = Path.of("src/generated/resources/assets/tconstruct");
  private static final Path MAIN = Path.of("src/main/resources/assets/tconstruct");
  /** Boolean properties, {@code minecraft:condition} in the item definitions; the others are {@code minecraft:range_dispatch} */
  private static final Set<String> CONDITIONAL = Set.of("tconstruct:broken", "tconstruct:cast");
  private static final Set<String> RANGE = Set.of("tconstruct:charging", "tconstruct:charge", "tconstruct:ammo");
  /** Value standing for "below every threshold" (conditional: false) */
  private static final float BELOW = Float.NEGATIVE_INFINITY;
  private static final String BASE = "<base>";
  /** Last name tokens of display only variants, which change no texture */
  private static final Set<String> DISPLAY_TOKENS = Set.of("blocking", "throwing");

  private record LegacyOverride(Map<String,Float> predicate, String model) {}

  private static JsonObject read(Path path) throws IOException {
    return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
  }

  @Test
  void legacyUseStateOverridesAreDispatched() throws IOException {
    List<String> problems = new ArrayList<>();
    int checked = 0;
    List<Path> legacyFiles;
    try (Stream<Path> files = Files.list(MAIN.resolve("tool_models"))) {
      legacyFiles = files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
    }
    for (Path file : legacyFiles) {
      JsonObject legacy = read(file);
      if (!legacy.has("overrides")) {
        continue;
      }
      String name = file.getFileName().toString().replace(".json", "");
      Path itemFile = GENERATED.resolve("items").resolve(name + ".json");
      if (!Files.exists(itemFile)) {
        problems.add(name + ": no item definition");
        continue;
      }
      checked++;
      // legacy overrides and the thresholds of each property
      List<LegacyOverride> overrides = new ArrayList<>();
      Map<String,TreeSet<Float>> thresholds = new TreeMap<>();
      for (JsonElement element : legacy.getAsJsonArray("overrides")) {
        JsonObject override = element.getAsJsonObject();
        Map<String,Float> predicate = new LinkedHashMap<>();
        for (Map.Entry<String,JsonElement> entry : override.getAsJsonObject("predicate").entrySet()) {
          predicate.put(entry.getKey(), entry.getValue().getAsFloat());
          thresholds.computeIfAbsent(entry.getKey(), key -> new TreeSet<>()).add(entry.getValue().getAsFloat());
        }
        overrides.add(new LegacyOverride(predicate, override.get("model").getAsString()));
      }
      JsonElement root = read(itemFile).get("model");

      // every combination of representative values
      List<Map<String,Float>> grid = new ArrayList<>();
      grid.add(new HashMap<>());
      for (Map.Entry<String,TreeSet<Float>> property : thresholds.entrySet()) {
        List<Map<String,Float>> next = new ArrayList<>();
        for (Map<String,Float> point : grid) {
          List<Float> values = new ArrayList<>();
          values.add(BELOW);
          values.addAll(property.getValue());
          for (float value : values) {
            Map<String,Float> extended = new HashMap<>(point);
            extended.put(property.getKey(), value);
            next.add(extended);
          }
        }
        grid = next;
      }

      Map<String,Set<String>> leavesByLegacy = new TreeMap<>();
      List<String> treeProblems = new ArrayList<>();
      for (Map<String,Float> point : grid) {
        String legacyModel = BASE;
        for (LegacyOverride override : overrides) {
          if (override.predicate.entrySet().stream().allMatch(entry -> point.get(entry.getKey()) >= entry.getValue())) {
            legacyModel = override.model;
          }
        }
        String leaf = evaluate(root, point, treeProblems);
        leavesByLegacy.computeIfAbsent(legacyModel, key -> new TreeSet<>()).add(leaf);
      }
      treeProblems.stream().distinct().forEach(problem -> problems.add(name + ": " + problem));

      Map<String,String> legacyByLeaf = new HashMap<>();
      for (Map.Entry<String,Set<String>> entry : leavesByLegacy.entrySet()) {
        if (entry.getValue().size() != 1) {
          problems.add(name + ": " + entry.getKey() + " resolves to " + entry.getValue().size() + " different item models");
        }
        for (String leaf : entry.getValue()) {
          String other = legacyByLeaf.putIfAbsent(leaf, entry.getKey());
          if (other != null) {
            problems.add(name + ": " + other + " and " + entry.getKey() + " resolve to the same item model (use state not dispatched)");
          }
          JsonObject leafJson = JsonParser.parseString(leaf).getAsJsonObject();
          checkTransformModel(name, leafJson, problems);
          checkLeafContent(name, legacy, entry.getKey(), leafJson, problems);
        }
      }
    }
    assertThat(checked).as("tools with legacy overrides").isGreaterThan(30);
    assertThat(problems).as("tool item definitions not dispatching like the legacy overrides").isEmpty();
  }

  /** Walks the item model tree for the property values, returning the selected leaf as a string */
  private static String evaluate(JsonElement element, Map<String,Float> point, List<String> problems) {
    JsonObject node = element.getAsJsonObject();
    String type = node.get("type").getAsString();
    switch (type) {
      case "tconstruct:tool" -> {
        return node.toString();
      }
      case "minecraft:condition" -> {
        String property = node.get("property").getAsString();
        if (!CONDITIONAL.contains(property)) {
          problems.add("unexpected condition property " + property);
        }
        boolean value = point.getOrDefault(property, BELOW) >= 1;
        return evaluate(node.get(value ? "on_true" : "on_false"), point, problems);
      }
      case "minecraft:range_dispatch" -> {
        String property = node.get("property").getAsString();
        if (!RANGE.contains(property)) {
          problems.add("unexpected range property " + property);
        }
        float scale = node.has("scale") ? node.get("scale").getAsFloat() : 1;
        float value = point.getOrDefault(property, BELOW) * scale;
        // vanilla RangeSelectItemModel: the entry with the highest threshold at most the value, else the fallback
        JsonElement selected = node.get("fallback");
        float best = BELOW;
        boolean found = false;
        for (JsonElement entry : node.getAsJsonArray("entries")) {
          float threshold = entry.getAsJsonObject().get("threshold").getAsFloat();
          if (threshold <= value && (!found || threshold >= best)) {
            best = threshold;
            found = true;
            selected = entry.getAsJsonObject().get("model");
          }
        }
        if (selected == null) {
          problems.add("range_dispatch on " + property + " without a fallback (missing model)");
          return "<missing>";
        }
        return evaluate(selected, point, problems);
      }
      default -> {
        problems.add("unexpected item model type " + type);
        return "<" + type + ">";
      }
    }
  }

  /**
   * The leaf must be the legacy model's own content, not just a leaf no other legacy model maps to (two swapped leaves, e.g. longbow
   * {@code pulling_1} and {@code pulling_3}, keep the one to one mapping):
   * <ul>
   *   <li>the base model: the legacy textures, and the legacy parent as transform model;</li>
   *   <li>a display variant (a display model file under {@code models/item/}, generated or hand-written: {@code blocking_2}, {@code throwing}):
   *   that model is the leaf's transform model;</li>
   *   <li>a model whose name ends in a variant token ({@code pulling_2}, {@code charging_3}, {@code cast}, {@code broken}, {@code firework}, and the
   *   display variants {@code blocking_2}, {@code blocking_cast} of such a model): a texture of the leaf ends in {@code _<token>} or
   *   {@code /<token>}. The display only tokens {@code blocking} and {@code throwing} change no texture.</li>
   * </ul>
   */
  private static void checkLeafContent(String name, JsonObject legacy, String legacyModel, JsonObject leaf, List<String> problems) {
    if (BASE.equals(legacyModel)) {
      if (!Objects.equals(legacy.get("textures"), leaf.get("textures")) || !Objects.equals(legacy.get("parent"), leaf.get("transform_model"))) {
        problems.add(name + ": the base model resolves to an item model with other textures or transform model than the legacy model: " + leaf);
      }
      return;
    }
    String transformModel = leaf.get("transform_model").getAsString();
    if (isDisplayModel(legacyModel) && !legacyModel.equals(transformModel)) {
      problems.add(name + ": " + legacyModel + " resolves to an item model with transform model " + transformModel);
    }
    String last = legacyModel.substring(legacyModel.lastIndexOf('/') + 1);
    String token = last.substring(last.lastIndexOf('_') + 1);
    if (!DISPLAY_TOKENS.contains(token)) {
      List<String> textures = leaf.getAsJsonObject("textures").entrySet().stream().map(texture -> texture.getValue().getAsString()).toList();
      if (textures.stream().noneMatch(texture -> texture.endsWith("_" + token) || texture.endsWith("/" + token))) {
        problems.add(name + ": " + legacyModel + " resolves to an item model without a texture of its variant " + token + ": " + textures);
      }
    }
  }

  /** Whether the model is a display model file (generated display variant or hand-written display model) */
  private static boolean isDisplayModel(String model) {
    if (!model.startsWith("tconstruct:")) {
      return false;
    }
    String path = model.substring("tconstruct:".length()) + ".json";
    return Files.exists(GENERATED.resolve("models").resolve(path)) || Files.exists(MAIN.resolve("models").resolve(path));
  }

  /** The leaf's {@code tconstruct:} transform model and its {@code tconstruct:} parents must exist */
  private static void checkTransformModel(String name, JsonObject leaf, List<String> problems) {
    String model = leaf.get("transform_model").getAsString();
    while (model != null && model.startsWith("tconstruct:")) {
      String path = model.substring("tconstruct:".length()) + ".json";
      Path file = Files.exists(GENERATED.resolve("models").resolve(path)) ? GENERATED.resolve("models").resolve(path) : MAIN.resolve("models").resolve(path);
      if (!Files.exists(file)) {
        problems.add(name + ": missing model " + model + " (transform model or parent of " + leaf.get("transform_model").getAsString() + ")");
        return;
      }
      try {
        JsonObject json = read(file);
        model = json.has("parent") ? json.get("parent").getAsString() : null;
      } catch (IOException e) {
        problems.add(name + ": cannot read " + file + ": " + e);
        return;
      }
    }
  }
}
