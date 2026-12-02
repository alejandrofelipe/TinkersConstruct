package slimeknights.tconstruct.common.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javax.annotation.Nullable;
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
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tool item definitions ({@code assets/tconstruct/items/<tool>.json}) dispatch on every use state the overrides of the legacy tool model
 * ({@code models/item/<tool>.json} with the {@code tconstruct:tool} loader) did (1.21.1 {@code ItemOverrides}: the last override whose predicates all hold wins, a predicate holds when the property value is at
 * least its threshold). From 1.21.4 until the use state fix the definitions only dispatched on {@code tconstruct:broken}, so the pulling, charging, blocking,
 * throwing, cast and ammo models never showed.
 * <p>
 * For each tool with overrides, the legacy overrides and the generated tree are evaluated on every combination of representative property values
 * (below every threshold, each legacy or tree threshold, the midpoints between them and above the last). Each legacy model must map to one generated leaf, and distinct legacy models to distinct leaves;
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
  /** Texture variants whose transform model is not the legacy parent: {@code AbstractToolItemModelProvider#staff} parents the charging models to base/staff_charging */
  private static final Map<Pattern,String> VARIANT_TRANSFORM_MODELS = Map.of(Pattern.compile("tconstruct:item/tool/staff/[a-z_]+/charging_\\d+"), "tconstruct:item/base/staff_charging");

  private record LegacyOverride(Map<String,Float> predicate, String model) {}

  private static JsonObject read(Path path) throws IOException {
    return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
  }

  @Test
  void legacyUseStateOverridesAreDispatched() throws IOException {
    List<String> problems = new ArrayList<>();
    int checked = 0;
    List<Path> legacyFiles;
    try (Stream<Path> files = Files.list(MAIN.resolve("models/item"))) {
      legacyFiles = files.filter(path -> path.toString().endsWith(".json") && isLegacyToolModel(path)).sorted().toList();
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
      // the tree's own thresholds too: an entry at a value no legacy threshold has (e.g. charging 1.5) would be missed on the legacy thresholds alone
      collectTreeThresholds(root, thresholds);

      // every combination of representative values
      List<Map<String,Float>> grid = new ArrayList<>();
      grid.add(new HashMap<>());
      for (Map.Entry<String,TreeSet<Float>> property : thresholds.entrySet()) {
        List<Map<String,Float>> next = new ArrayList<>();
        List<Float> values = representativeValues(property.getKey(), property.getValue());
        for (Map<String,Float> point : grid) {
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
          checkLeafContent(name, legacy, entry.getKey(), leafJson, leavesByLegacy, problems);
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
   *   that model is the leaf's transform model, the rest of the leaf (textures, parts, modifier maps...) is its parent variant's leaf
   *   ({@link #displayParent}: {@code blocking_2} shows {@code pulling_2} with the blocking display), and the display model's parent is the parent
   *   variant's transform model;</li>
   *   <li>a texture variant ({@code pulling_2}, {@code charging_3}, {@code cast}, {@code broken}, {@code firework}...), named by its last token: the
   *   legacy parent as transform model (except {@link #VARIANT_TRANSFORM_MODELS}), a texture ending in {@code _<token>} or {@code /<token>}, every
   *   legacy texture kept or suffixed, the legacy parts first (an added part has a texture), and the legacy modifier maps in order (an added map
   *   ends in the token).</li>
   * </ul>
   */
  private static void checkLeafContent(String name, JsonObject legacy, String legacyModel, JsonObject leaf, Map<String,Set<String>> leavesByLegacy, List<String> problems) {
    if (BASE.equals(legacyModel)) {
      if (!Objects.equals(legacy.get("textures"), leaf.get("textures")) || !Objects.equals(legacy.get("parent"), leaf.get("transform_model"))) {
        problems.add(name + ": the base model resolves to an item model with other textures or transform model than the legacy model: " + leaf);
      }
      return;
    }
    String transformModel = leaf.get("transform_model").getAsString();
    if (isDisplayModel(legacyModel)) {
      if (!legacyModel.equals(transformModel)) {
        problems.add(name + ": " + legacyModel + " resolves to an item model with transform model " + transformModel);
      }
      String parent = displayParent(legacyModel, leavesByLegacy.keySet());
      Set<String> parentLeaves = leavesByLegacy.get(parent);
      if (parentLeaves == null || parentLeaves.size() != 1) {
        problems.add(name + ": the parent variant " + parent + " of the display variant " + legacyModel + " resolves to no single item model");
        return;
      }
      JsonObject parentLeaf = JsonParser.parseString(parentLeaves.iterator().next()).getAsJsonObject();
      JsonObject content = leaf.deepCopy(), parentContent = parentLeaf.deepCopy();
      content.remove("transform_model");
      parentContent.remove("transform_model");
      if (!content.equals(parentContent)) {
        problems.add(name + ": the display variant " + legacyModel + " resolves to an item model with other textures, parts or modifier maps than its parent variant "
                     + parent + ": " + leaf);
      }
      String displayParent = readParent(legacyModel);
      if (!parentLeaf.get("transform_model").getAsString().equals(displayParent)) {
        problems.add(name + ": the display model " + legacyModel + " has the parent " + displayParent + ", not the transform model "
                     + parentLeaf.get("transform_model").getAsString() + " of its parent variant " + parent);
      }
      return;
    }
    // texture variant
    String expectedTransform = legacy.get("parent").getAsString();
    for (Map.Entry<Pattern,String> entry : VARIANT_TRANSFORM_MODELS.entrySet()) {
      if (entry.getKey().matcher(legacyModel).matches()) {
        expectedTransform = entry.getValue();
      }
    }
    if (!expectedTransform.equals(transformModel)) {
      problems.add(name + ": " + legacyModel + " resolves to an item model with transform model " + transformModel + ", expected " + expectedTransform);
    }
    String last = legacyModel.substring(legacyModel.lastIndexOf('/') + 1);
    String token = last.substring(last.lastIndexOf('_') + 1);
    JsonObject leafTextures = leaf.getAsJsonObject("textures");
    List<String> textures = leafTextures.entrySet().stream().map(texture -> texture.getValue().getAsString()).toList();
    if (textures.stream().noneMatch(texture -> texture.endsWith("_" + token) || texture.endsWith("/" + token))) {
      problems.add(name + ": " + legacyModel + " resolves to an item model without a texture of its variant " + token + ": " + textures);
    }
    for (Map.Entry<String,JsonElement> texture : legacy.getAsJsonObject("textures").entrySet()) {
      JsonElement value = leafTextures.get(texture.getKey());
      if (value == null || !value.getAsString().startsWith(texture.getValue().getAsString())) {
        problems.add(name + ": " + legacyModel + " resolves to an item model whose texture " + texture.getKey() + " is " + value + ", not " + texture.getValue() + " or a variant of it");
      }
    }
    JsonArray legacyParts = legacy.has("parts") ? legacy.getAsJsonArray("parts") : new JsonArray(), parts = leaf.has("parts") ? leaf.getAsJsonArray("parts") : new JsonArray();
    boolean partsKept = parts.size() >= legacyParts.size();
    for (int i = 0; partsKept && i < parts.size(); i++) {
      partsKept = i < legacyParts.size() ? legacyParts.get(i).equals(parts.get(i)) : leafTextures.has(parts.get(i).getAsJsonObject().get("name").getAsString());
    }
    if (!partsKept) {
      problems.add(name + ": " + legacyModel + " resolves to an item model whose parts " + parts + " do not start with the legacy parts " + legacyParts
                   + " (an added part needs a texture)");
    }
    List<String> legacyMaps = stringList(legacy.getAsJsonArray("modifier_maps")), maps = stringList(leaf.getAsJsonArray("modifier_maps"));
    int matched = 0;
    for (String map : maps) {
      if (matched < legacyMaps.size() && map.equals(legacyMaps.get(matched))) {
        matched++;
      } else if (!map.endsWith("/" + token) && !map.endsWith("_" + token)) {
        matched = -1;
        break;
      }
    }
    if (matched != legacyMaps.size()) {
      problems.add(name + ": " + legacyModel + " resolves to an item model whose modifier maps " + maps + " are not the legacy maps " + legacyMaps
                   + " with maps of its variant " + token);
    }
  }

  /**
   * The variant a display variant shows with its display, named without the display token: {@code blocking_2} → {@code pulling_2} or
   * {@code charging_2}, {@code blocking_arrow_2} → {@code pulling_arrow_2}, {@code firework_blocking} → {@code firework}, {@code blocking_cast} →
   * {@code cast}; the base model for {@code blocking}, {@code shield_blocking} and {@code throwing}
   */
  private static String displayParent(String displayModel, Set<String> legacyModels) {
    String folder = displayModel.substring(0, displayModel.lastIndexOf('/') + 1);
    String rest = displayModel.substring(folder.length()).replaceFirst("^(shield_)?blocking_?|_blocking$|^throwing$", "");
    if (rest.isEmpty()) {
      return BASE;
    }
    List<String> candidates = legacyModels.stream()
      .filter(model -> model.startsWith(folder) && !isDisplayModel(model) && (model.equals(folder + rest) || model.endsWith("_" + rest)))
      .toList();
    return candidates.size() == 1 ? candidates.getFirst() : "<no single variant for " + displayModel + " among " + candidates + ">";
  }

  /** Thresholds of the range dispatches and conditions of the item model tree, by property */
  private static void collectTreeThresholds(JsonElement element, Map<String,TreeSet<Float>> thresholds) {
    JsonObject node = element.getAsJsonObject();
    switch (node.get("type").getAsString()) {
      case "minecraft:condition" -> {
        thresholds.computeIfAbsent(node.get("property").getAsString(), key -> new TreeSet<>()).add(1f);
        collectTreeThresholds(node.get("on_true"), thresholds);
        collectTreeThresholds(node.get("on_false"), thresholds);
      }
      case "minecraft:range_dispatch" -> {
        float scale = node.has("scale") ? node.get("scale").getAsFloat() : 1;
        TreeSet<Float> set = thresholds.computeIfAbsent(node.get("property").getAsString(), key -> new TreeSet<>());
        for (JsonElement entry : node.getAsJsonArray("entries")) {
          set.add(entry.getAsJsonObject().get("threshold").getAsFloat() / scale);
          collectTreeThresholds(entry.getAsJsonObject().get("model"), thresholds);
        }
        if (node.has("fallback")) {
          collectTreeThresholds(node.get("fallback"), thresholds);
        }
      }
      default -> {}
    }
  }

  /**
   * Values to evaluate a property at: false and true for a condition; for a range, below every threshold, each threshold, the midpoint between two
   * thresholds and a value above the last one
   */
  private static List<Float> representativeValues(String property, TreeSet<Float> thresholds) {
    List<Float> values = new ArrayList<>();
    values.add(BELOW);
    if (CONDITIONAL.contains(property)) {
      values.add(1f);
      return values;
    }
    Float previous = null;
    for (float threshold : thresholds) {
      if (previous != null) {
        values.add((previous + threshold) / 2);
      }
      values.add(threshold);
      previous = threshold;
    }
    if (previous != null) {
      values.add(previous + 0.5f);
    }
    return values;
  }

  /** Strings of a JSON array, empty when absent */
  private static List<String> stringList(@Nullable JsonArray array) {
    List<String> list = new ArrayList<>();
    if (array != null) {
      array.forEach(element -> list.add(element.getAsString()));
    }
    return list;
  }

  /** File of a {@code tconstruct:} model, generated or hand-written */
  private static Path modelFile(String model) {
    String path = model.substring("tconstruct:".length()) + ".json";
    Path generated = GENERATED.resolve("models").resolve(path);
    return Files.exists(generated) ? generated : MAIN.resolve("models").resolve(path);
  }

  /** Parent of a {@code tconstruct:} model file, null if it has none or cannot be read */
  @Nullable
  private static String readParent(String model) {
    try {
      JsonObject json = read(modelFile(model));
      return json.has("parent") ? json.get("parent").getAsString() : null;
    } catch (IOException e) {
      return null;
    }
  }

  /** Whether the file is a legacy tool model: the {@code tconstruct:tool} loader, which no model manager loads since 1.21.4 */
  private static boolean isLegacyToolModel(Path file) {
    try {
      JsonObject json = read(file);
      return json.has("loader") && "tconstruct:tool".equals(json.get("loader").getAsString());
    } catch (IOException e) {
      return false;
    }
  }

  /**
   * Whether the model is a display model file (generated display variant or hand-written display model). The derived legacy tool models (texture
   * variants such as {@code pulling_2}) are written next to them with the {@code tconstruct:tool} loader, so they are not display models.
   */
  private static boolean isDisplayModel(String model) {
    if (!model.startsWith("tconstruct:")) {
      return false;
    }
    Path file = modelFile(model);
    return Files.exists(file) && !isLegacyToolModel(file);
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
