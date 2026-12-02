package slimeknights.tconstruct.library.data;

import net.minecraft.world.item.equipment.ArmorType;

import com.google.common.collect.Streams;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.PackOutput.PathProvider;
import net.minecraft.data.PackOutput.Target;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import slimeknights.tconstruct.library.tools.definition.ModifiableArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import slimeknights.mantle.data.GenericDataProvider;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.registration.object.EnumObject;
import slimeknights.mantle.registration.object.IdAwareObject;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableLauncherItem;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Helper for generating tool item models.
 * PORT 1.21.4: the {@code tconstruct:tool} block-model loader no longer exists, tools render through the inline
 * {@code tconstruct:tool} item model in {@code items/<id>.json}. The legacy source models are read from
 * {@code tool_models/<id>.json} (see {@link #readToolJson}) so the model manager does not try to load them, and the
 * derived legacy models (broken, pulling, charging, blocking...) are only kept in {@link #models} instead of being written.
 * The legacy {@code overrides} are translated into the item definition's dispatch tree ({@link #dispatch}); display variants
 * (blocking...) become generated display models under {@code models/item/} used as the tool's {@code transform_model}.
 */
public abstract class AbstractToolItemModelProvider extends GenericDataProvider {
  /** Legacy override properties in dispatch order: the conditional ones first, then the range ones */
  private static final List<String> DISPATCH_ORDER = List.of("tconstruct:broken", "tconstruct:cast", "tconstruct:charging", "tconstruct:ammo", "tconstruct:charge");
  /** Boolean properties ({@code minecraft:condition}); the others are {@code minecraft:range_dispatch} */
  private static final Set<String> CONDITIONAL_PROPERTIES = Set.of("tconstruct:broken", "tconstruct:cast");

  /** Derived legacy models by path, not written; the overrides resolve to them when building the item definitions */
  protected final Map<String,JsonObject> models = new HashMap<>();
  /** PORT 1.21.4: item-model definitions (assets/<ns>/items/<id>.json), keyed by item id */
  protected final Map<ResourceLocation,JsonObject> itemModels = new HashMap<>();
  /** Tools recorded by {@link #toolItem}, their item definitions are built once every model is added */
  private final Map<ResourceLocation,PendingTool> pendingTools = new LinkedHashMap<>();
  /** Generated display models (models/item/<path>.json): a display variant's display over its parent's transform model */
  private final Map<ResourceLocation,JsonObject> displayModels = new HashMap<>();
  private final PathProvider itemPath;
  private final PathProvider modelPath;
  protected final ResourceManager resourceManager;
  protected final String modId;
  public AbstractToolItemModelProvider(PackOutput packOutput, ResourceManager resourceManager, String modId) {
    super(packOutput, Target.RESOURCE_PACK, "models/item");
    this.itemPath = packOutput.createPathProvider(Target.RESOURCE_PACK, "items");
    this.modelPath = packOutput.createPathProvider(Target.RESOURCE_PACK, "models/item");
    this.resourceManager = resourceManager;
    this.modId = modId;
  }

  /** Add all relevant models */
  protected abstract void addModels() throws IOException;

  @Override
  public CompletableFuture<?> run(CachedOutput cache) {
    try {
      addModels();
      for (Map.Entry<ResourceLocation,PendingTool> entry : pendingTools.entrySet()) {
        itemModels.put(entry.getKey(), buildToolItem(entry.getKey(), entry.getValue()));
      }
    } catch (IOException e) {
      return CompletableFuture.failedFuture(e);
    }
    return allOf(Stream.concat(
      itemModels.entrySet().stream().map((entry) -> DataProvider.saveStable(cache, entry.getValue(), itemPath.json(entry.getKey()))),
      displayModels.entrySet().stream().map((entry) -> DataProvider.saveStable(cache, entry.getValue(), modelPath.json(entry.getKey())))));
  }

  /**
   * Converts a legacy {@code tconstruct:tool} loader model (parent/textures/parts/modifier_maps/overrides) into the 1.21.4
   * {@code tconstruct:tool} {@link net.minecraft.client.renderer.item.ItemModel.Unbaked} object, matching
   * {@code ToolModel.Unbaked.MAP_CODEC}. The legacy {@code modifier_roots} has no codec field (modifier models now resolve
   * via {@code modifier_maps}) and {@code overrides} become the dispatch tree, so both are dropped here.
   */
  protected JsonObject convertToolDef(JsonObject legacy) {
    JsonObject def = new JsonObject();
    def.addProperty("type", "tconstruct:tool");
    if (legacy.has("parent")) {
      def.addProperty("transform_model", GsonHelper.getAsString(legacy, "parent"));
    }
    for (String key : new String[]{"textures", "parts", "modifier_maps", "large", "large_offset", "show_traits"}) {
      if (legacy.has(key)) {
        def.add(key, legacy.get(key));
      }
    }
    // PORT 1.21.4: the legacy loader took first_modifiers as a plain string array, but ToolModel.Unbaked's
    // FirstModifier.CODEC expects objects ({"name": <id>, "forced": <bool>}). Convert each bare string to that form;
    // a string array left as-is fails to parse and the whole item model falls back to the missing (magenta) model.
    if (legacy.has("first_modifiers")) {
      JsonArray converted = new JsonArray();
      for (JsonElement element : legacy.getAsJsonArray("first_modifiers")) {
        if (element.isJsonPrimitive()) {
          JsonObject modifier = new JsonObject();
          modifier.addProperty("name", element.getAsString());
          converted.add(modifier);
        } else {
          converted.add(element);
        }
      }
      def.add("first_modifiers", converted);
    }
    return def;
  }

  /**
   * Emits the {@code items/<id>.json} item-model definition for a tool. The definition is built once every model is added (see {@link #run}):
   * the legacy {@code overrides} of {@code tool_models/<id>.json} become the dispatch tree ({@link #dispatch}); a tool without overrides gets
   * its base model, or a {@code minecraft:condition} on {@code tconstruct:broken} when a broken model is given. A broken model given while no
   * override uses {@code tconstruct:broken} wraps the dispatch tree in that condition.
   * From 1.21.4 until the use state fix only the broken condition was emitted, so no use state model (pulling, blocking, cast...) ever showed.
   */
  protected void toolItem(ResourceLocation id, JsonObject source, @Nullable JsonObject broken) {
    pendingTools.put(id, new PendingTool(source.deepCopy(), broken == null ? null : broken.deepCopy()));
  }

  /** Base and broken model of a tool recorded by {@link #toolItem} */
  private record PendingTool(JsonObject base, @Nullable JsonObject broken) {}

  /** Builds the item definition of a tool recorded by {@link #toolItem} */
  private JsonObject buildToolItem(ResourceLocation id, PendingTool tool) throws IOException {
    JsonObject legacy = readToolJson(id);
    JsonObject model;
    boolean dispatchesBroken = false;
    if (legacy.has("overrides") && !legacy.getAsJsonArray("overrides").isEmpty()) {
      JsonArray overrides = legacy.getAsJsonArray("overrides");
      model = dispatch(id, tool.base, overrides);
      for (JsonElement override : overrides) {
        for (String property : GsonHelper.getAsJsonObject(override.getAsJsonObject(), "predicate").keySet()) {
          dispatchesBroken |= ResourceLocation.parse(property).toString().equals("tconstruct:broken");
        }
      }
    } else {
      model = convertToolDef(tool.base);
    }
    // a broken model without a broken override (e.g. an addon tool model with only use state overrides) still shows when broken, as before the use state fix
    if (tool.broken != null && !dispatchesBroken) {
      JsonObject condition = new JsonObject();
      condition.addProperty("type", "minecraft:condition");
      condition.addProperty("property", "tconstruct:broken");
      condition.add("on_true", convertToolDef(tool.broken));
      condition.add("on_false", model);
      model = condition;
    }
    JsonObject def = new JsonObject();
    def.add("model", model);
    return def;
  }

  /** A legacy override: the model applies when every predicate property is at least its threshold */
  private record LegacyOverride(Map<String,Float> predicate, ResourceLocation model) {
    boolean matches(Map<String,Float> values) {
      for (Map.Entry<String,Float> entry : predicate.entrySet()) {
        if (values.getOrDefault(entry.getKey(), Float.NEGATIVE_INFINITY) < entry.getValue()) {
          return false;
        }
      }
      return true;
    }
  }

  /**
   * Translates a tool's legacy {@code overrides} (1.21.1 {@code ItemOverrides}: the last override whose predicates all hold wins, a predicate
   * holds when the property is at least its threshold) into nested item model nodes: a {@code minecraft:condition} per boolean property and a
   * {@code minecraft:range_dispatch} per range property, in {@link #DISPATCH_ORDER}, with entries at the legacy thresholds. Each leaf is the
   * override selected by the representative values of its branch (the threshold, or below every threshold), the base model when none is;
   * identical sibling branches collapse.
   * @param id         Tool item id
   * @param base       Legacy base tool model
   * @param overrides  Legacy overrides
   * @return  Item model node
   * @throws IOException  if an override uses an unknown property or references a model that cannot be resolved
   */
  protected JsonObject dispatch(ResourceLocation id, JsonObject base, JsonArray overrides) throws IOException {
    List<LegacyOverride> list = new ArrayList<>();
    Map<String,TreeSet<Float>> thresholds = new HashMap<>();
    for (JsonElement element : overrides) {
      JsonObject override = element.getAsJsonObject();
      Map<String,Float> predicate = new HashMap<>();
      for (Map.Entry<String,JsonElement> entry : GsonHelper.getAsJsonObject(override, "predicate").entrySet()) {
        String property = ResourceLocation.parse(entry.getKey()).toString();
        float threshold = entry.getValue().getAsFloat();
        if (!DISPATCH_ORDER.contains(property)) {
          throw new IOException("Unknown override property " + property + " in tool model " + id);
        }
        if (CONDITIONAL_PROPERTIES.contains(property) && (threshold <= 0 || threshold > 1)) {
          throw new IOException("Boolean override property " + property + " needs a threshold in (0, 1], got " + threshold + " in tool model " + id);
        }
        predicate.put(property, threshold);
        thresholds.computeIfAbsent(property, key -> new TreeSet<>()).add(threshold);
      }
      list.add(new LegacyOverride(predicate, ResourceLocation.parse(GsonHelper.getAsString(override, "model"))));
    }
    return dispatchNode(id, base, list, thresholds, 0, Map.of(), new HashMap<>());
  }

  /** Builds the node for the properties from {@code index} on, the earlier ones fixed to {@code values} */
  private JsonObject dispatchNode(ResourceLocation id, JsonObject base, List<LegacyOverride> overrides, Map<String,TreeSet<Float>> thresholds, int index,
                                  Map<String,Float> values, Map<ResourceLocation,JsonObject> leaves) throws IOException {
    if (index == DISPATCH_ORDER.size()) {
      ResourceLocation selected = null;
      for (LegacyOverride override : overrides) {
        if (override.matches(values)) {
          selected = override.model;
        }
      }
      ResourceLocation key = selected == null ? id.withPrefix("item/") : selected;
      JsonObject leaf = leaves.get(key);
      if (leaf == null) {
        leaf = resolveOverrideModel(id, base, key);
        leaves.put(key, leaf);
      }
      return leaf;
    }
    String property = DISPATCH_ORDER.get(index);
    TreeSet<Float> propertyThresholds = thresholds.get(property);
    if (propertyThresholds == null) {
      return dispatchNode(id, base, overrides, thresholds, index + 1, values, leaves);
    }
    JsonObject fallback = dispatchNode(id, base, overrides, thresholds, index + 1, withValue(values, property, Float.NEGATIVE_INFINITY), leaves);
    if (CONDITIONAL_PROPERTIES.contains(property)) {
      JsonObject onTrue = dispatchNode(id, base, overrides, thresholds, index + 1, withValue(values, property, 1), leaves);
      if (onTrue.equals(fallback)) {
        return fallback;
      }
      JsonObject condition = new JsonObject();
      condition.addProperty("type", "minecraft:condition");
      condition.addProperty("property", property);
      condition.add("on_true", onTrue);
      condition.add("on_false", fallback);
      return condition;
    }
    JsonArray entries = new JsonArray();
    JsonObject previous = fallback;
    for (float threshold : propertyThresholds) {
      JsonObject model = dispatchNode(id, base, overrides, thresholds, index + 1, withValue(values, property, threshold), leaves);
      if (!model.equals(previous)) {
        JsonObject entry = new JsonObject();
        entry.addProperty("threshold", threshold);
        entry.add("model", model);
        entries.add(entry);
      }
      previous = model;
    }
    if (entries.isEmpty()) {
      return fallback;
    }
    JsonObject range = new JsonObject();
    range.addProperty("type", "minecraft:range_dispatch");
    range.addProperty("property", property);
    range.add("entries", entries);
    range.add("fallback", fallback);
    return range;
  }

  /** Copy of the values with the property set */
  private static Map<String,Float> withValue(Map<String,Float> values, String property, float value) {
    Map<String,Float> copy = new HashMap<>(values);
    copy.put(property, value);
    return copy;
  }

  /**
   * Resolves a model referenced by a legacy override (or the tool's own legacy model) into a {@code tconstruct:tool} item model node:
   * <ul>
   *   <li>the tool's own legacy model ({@code <ns>:item/<id>}) is the base model;</li>
   *   <li>a derived tool model of {@link #models} ({@link #transformTool}, e.g. {@code pulling_2}) is converted as is;</li>
   *   <li>a derived display variant of {@link #models} ({@link #withDisplay}, e.g. {@code blocking_2}) is its parent's node with a generated
   *   display model as {@code transform_model}: the variant's display over the parent's transform model, so each display context resolves
   *   through the parent chain as the legacy child model did;</li>
   *   <li>a hand-written model (e.g. {@code throwing}) is a display model for the base tool, used as its {@code transform_model}: it must
   *   be parented to a transform model, not to the legacy tool model.</li>
   * </ul>
   */
  private JsonObject resolveOverrideModel(ResourceLocation id, JsonObject base, ResourceLocation model) throws IOException {
    if (model.equals(id.withPrefix("item/"))) {
      return convertToolDef(base);
    }
    if (!model.getPath().startsWith("item/")) {
      throw new IOException("Override model " + model + " of tool " + id + " is not an item model");
    }
    String path = model.getPath().substring("item/".length());
    JsonObject derived = model.getNamespace().equals(modId) ? models.get(path) : null;
    if (derived != null) {
      if (derived.has("textures")) {
        return convertToolDef(derived);
      }
      if (!derived.has("display") || !derived.has("parent")) {
        throw new IOException("Derived model " + model + " of tool " + id + " is neither a tool model nor a display variant");
      }
      JsonObject node = resolveOverrideModel(id, base, ResourceLocation.parse(GsonHelper.getAsString(derived, "parent"))).deepCopy();
      JsonObject display = new JsonObject();
      display.addProperty("parent", GsonHelper.getAsString(node, "transform_model"));
      display.add("display", derived.get("display"));
      displayModels.put(model.withPath(path), display);
      node.addProperty("transform_model", model.toString());
      return node;
    }
    // hand-written display model of the base tool
    JsonObject handWritten = readJson(model.withPath(path));
    String parent = GsonHelper.getAsString(handWritten, "parent", "");
    ResourceLocation parentId = ResourceLocation.tryParse(parent);
    if (parentId != null && (parentId.equals(id.withPrefix("item/"))
                             || (parentId.getNamespace().equals(modId) && parentId.getPath().startsWith("item/") && models.containsKey(parentId.getPath().substring("item/".length()))))) {
      throw new IOException("Override model " + model + " of tool " + id + " is parented to the legacy tool model " + parent
                            + ", which is no model since 1.21.4: parent it to the tool's transform model");
    }
    JsonObject node = convertToolDef(base);
    node.addProperty("transform_model", model.toString());
    return node;
  }


  /* Model types */

  /** Creates models for blocking and broken for the given tool */
  protected void tool(IdAwareObject<ResourceLocation> tool, @Nullable JsonObject blocking, String... brokenParts) throws IOException {
    ResourceLocation id = tool.getId();
    String name = id.getPath();
    JsonObject source = readToolJson(id);
    if (blocking != null) {
      withDisplay("tool/" + name + "/blocking", id, blocking);
    }
    JsonObject broken = transformTool("tool/" + name + "/broken", source, "", false, '_', "broken", brokenParts);
    toolItem(id, source, broken);
  }

  /**
   * Emits the base {@code items/<id>.json} definition for a tool that has no broken/charging/ammo states (e.g. thrown
   * weapons like shuriken, throwing axe, arrow). The legacy source model carries no {@code overrides}.
   */
  protected void basicTool(IdAwareObject<ResourceLocation> tool) throws IOException {
    ResourceLocation id = tool.getId();
    toolItem(id, readToolJson(id), null);
  }

  /** Logic for creating models for the given ammo type */
  @NonExtendable
  protected interface AmmoHandler {
    default void apply(AbstractToolItemModelProvider self, String name, JsonObject base, JsonObject properties, int pullingCount, String[] pullingParts) {
      for (int i = 1; i <= pullingCount; i++) {
        String pulling = "tool/" + name + "/pulling_" + i;
        self.transformTool(pulling, base, "", false, '/', Integer.toString(i), pullingParts);
        self.withDisplay("tool/" + name + "/blocking_" + i, self.resource(pulling), properties);
      }
    }
  }

  /** Default staticly display ammo for bows or crossbows */
  public enum AmmoType implements AmmoHandler {
    CROSSBOW {
      @Override
      public void apply(AbstractToolItemModelProvider self, String name, JsonObject base, JsonObject properties, int pullingCount, String[] pullingParts) {
        // crossbows have two ammo states
        String arrowName = "tool/" + name + "/arrow";
        String fireworkName = "tool/" + name + "/firework";
        JsonObject ammoBase = suffixTextures(base.deepCopy(), "3", pullingParts);
        self.models.put(arrowName, self.addPart(ammoBase.deepCopy(), "ammo", name, "arrow"));
        self.models.put(fireworkName, self.addPart(ammoBase.deepCopy(), "ammo", name, "firework"));
        self.withDisplay("tool/" + name + "/arrow_blocking", self.resource(arrowName), properties);
        self.withDisplay("tool/" + name + "/firework_blocking", self.resource(fireworkName), properties);
        // apply default blocking and pulling
        super.apply(self, name, base, properties, pullingCount, pullingParts);
      }
    },
    BOW {
      @Override
      public void apply(AbstractToolItemModelProvider self, String name, JsonObject base, JsonObject properties, int pullingCount, String[] pullingParts) {
        // create charging tools before adding in the arrow
        String[] pullingWithArrow = Streams.concat(Stream.of("arrow"), Arrays.stream(pullingParts)).toArray(String[]::new);
        // bows have an arrow part that pulls back
        JsonObject withArrow = self.addPart(base.deepCopy(), "arrow", name, "arrow");
        for (int i = 1; i <= pullingCount; i++) {
          String pulling = "tool/" + name + "/pulling_arrow_" + i;
          self.transformTool(pulling, withArrow, "", false, '/', Integer.toString(i), pullingWithArrow);
          self.withDisplay("tool/" + name + "/blocking_arrow_" + i, self.resource(pulling), properties);
        }
        // apply default blocking and pulling
        super.apply(self, name, base, properties, pullingCount, pullingParts);
      }
    },
    NONE;
  }

  /** Serializes the vector to an JSON array */
  private static JsonElement serializeVec2(Vec2 vec2) {
    JsonArray array = new JsonArray();
    array.add(vec2.x);
    array.add(vec2.y);
    return array;
  }

  /** Crossbow displaying ammo as an item stack instead of statically */
  public record CrossbowAmmo(Vec2 ammoOffset, boolean flipAmmo, boolean leftAmmo) implements AmmoHandler {
    @Override
    public void apply(AbstractToolItemModelProvider self, String name, JsonObject base, JsonObject properties, int pullingCount, String[] pullingParts) {
      // crossbows have two ammo states
      String fireworkName = "tool/" + name + "/firework";
      JsonObject ammoBase = suffixTextures(base.deepCopy(), "3", pullingParts);
      self.models.put(fireworkName, self.addPart(ammoBase.deepCopy(), "ammo", name, "firework"));
      self.withDisplay("tool/" + name + "/firework_blocking", self.resource(fireworkName), properties);

      // apply default blocking and pulling
      for (int i = 1; i < pullingCount; i++) {
        String pulling = "tool/" + name + "/pulling_" + i;
        self.transformTool(pulling, base, "", false, '/', Integer.toString(i), pullingParts);
        self.withDisplay("tool/" + name + "/blocking_" + i, self.resource(pulling), properties);
      }
      String pulling = "tool/" + name + "/pulling_" + pullingCount;
      JsonObject arrow = self.transformTool(pulling, base, "", false, '/', Integer.toString(pullingCount), pullingParts);
      self.withDisplay("tool/" + name + "/blocking_" + pullingCount, self.resource(pulling), properties);
      // add the arrow to pulling 3, ToolModel handles not showing it when it has no ammo
      {
        JsonObject ammo = new JsonObject();
        ammo.addProperty("key", ModifiableCrossbowItem.KEY_CROSSBOW_AMMO.toString());
        ammo.addProperty("flip", flipAmmo);
        ammo.addProperty("left", leftAmmo);
        ammo.add("offset", serializeVec2(ammoOffset));
        arrow.add("ammo", ammo);
      }
    }
  }

  /** Longbow displaying ammo on each pulling and blocking variant */
  public record LongbowAmmo(Vec2[] smallOffsets, Vec2[] largeOffsets, boolean flipAmmo, boolean leftAmmo) implements AmmoHandler {
    @Override
    public void apply(AbstractToolItemModelProvider self, String name, JsonObject base, JsonObject properties, int pullingCount, String[] pullingParts) {
      // bows have an arrow part that pulls back
      for (int i = 1; i <= pullingCount; i++) {
        String pulling = "tool/" + name + "/pulling_" + i;
        JsonObject arrow = self.transformTool(pulling, base, "", false, '/', Integer.toString(i), pullingParts);
        {
          JsonObject ammo = new JsonObject();
          ammo.addProperty("key", ModifiableLauncherItem.KEY_DRAWBACK_AMMO.toString());
          ammo.addProperty("flip", flipAmmo);
          ammo.addProperty("left", leftAmmo);
          ammo.add("small_offset", serializeVec2(smallOffsets[i-1]));
          ammo.add("large_offset", serializeVec2(largeOffsets[i-1]));
          arrow.add("ammo", ammo);
        }
        self.withDisplay("tool/" + name + "/blocking_" + i, self.resource(pulling), properties);
      }
    }
  }

  /** Creates a model in the blocking folder with the given copied display */
  protected void bow(IdAwareObject<ResourceLocation> bow, JsonObject properties, boolean crossbow, String... pullingParts) throws IOException {
    bow(bow, properties, crossbow ? AmmoType.CROSSBOW : AmmoType.BOW, pullingParts);
  }

  /** Creates a model in the blocking folder with the given copied display */
  protected void bow(IdAwareObject<ResourceLocation> bow, JsonObject properties, AmmoHandler ammo, String... pullingParts) throws IOException {
    pulling(bow, properties, ammo, "bowstring", 3, pullingParts);
  }

  /** Creates a model in the blocking folder with the given copied display */
  protected void pulling(IdAwareObject<ResourceLocation> bow, JsonObject blocking, AmmoHandler ammo, String brokenPart, int pullingCount, String... pullingParts) throws IOException {
    ResourceLocation id = bow.getId();
    String name = id.getPath();
    JsonObject base = readToolJson(id);
    base.remove("overrides"); // don't need them anywhere, notably ditching for the sake of ammo models
    JsonObject broken = transformTool("tool/" + name + "/broken", base, "", false, '/', "broken", brokenPart);
    withDisplay("tool/" + name + "/blocking", id, blocking);

    // apply ammo specific code
    ammo.apply(this, name, base, blocking, pullingCount, pullingParts);
    // PORT 1.21.4: emit the base + broken items/ definition so the resting (GUI) item renders
    toolItem(id, base, broken);
  }

  /** Creates models for blocking, broken and fully charged for the given tool */
  protected void charged(IdAwareObject<ResourceLocation> bow, JsonObject properties, String... brokenParts) throws IOException {
    ResourceLocation id = bow.getId();
    String name = id.getPath();
    JsonObject base = readToolJson(id);
    base.remove("overrides");
    withDisplay("tool/" + name + "/blocking", id, properties);
    JsonObject broken = transformTool("tool/" + name + "/broken", base, "", false, '/', "broken", brokenParts);
    // PORT 1.21.4: emit the base + broken items/ definition before addPart mutates base with the charged overlay
    toolItem(id, base.deepCopy(), broken);

    addPart(base, "overlay", name, "overlay");

    String charged = "tool/" + name + "/charged";
    transformTool(charged, base, "", false, '/', "charged", "overlay");
    withDisplay("tool/" + name + "/blocking_charged", resource(charged), properties);
  }

  /** Creates a model in the blocking folder with the given copied display */
  protected void staff(IdAwareObject<ResourceLocation> staff, JsonObject properties) throws IOException {
    ResourceLocation id = staff.getId();
    String path = id.getPath();
    String name = path.substring(0, path.length() - "_staff".length());
    JsonObject base = readToolJson(id);
    withDisplay("tool/staff/" + name + "/blocking", id, properties);
    JsonObject broken = transformTool("tool/staff/" + name + "/broken", base, "", true, '/', "broken", "tool");
    for (int i = 1; i <= 5; i++) {
      String charging = "tool/staff/" + name + "/charging_" + i;
      transformTool(charging, base, "tconstruct:item/base/staff_charging", false, '/', Integer.toString(i), "tool");
      withDisplay("tool/staff/" + name + "/blocking_" + i, resource(charging), properties);
    }
    // PORT 1.21.4: emit the base + broken items/ definition so the resting (GUI) item renders
    toolItem(id, base, broken);
  }

  /** Adds broken and blocking models for the shield */
  protected void shield(String setName, IdAwareObject<ResourceLocation> shield, JsonObject properties, String... parts) throws IOException {
    ResourceLocation id = shield.getId();
    JsonObject base = readToolJson(id);
    withDisplay("armor/" + setName + "/shield_blocking", id, Objects.requireNonNull(properties));
    JsonObject broken = transformTool("armor/" + setName + "/shield_broken", base, "", false, '_', "broken", parts);
    // PORT 1.21.4: emit the base + broken items/ definition so the resting (GUI) item renders
    toolItem(id, base, broken);
  }

  /** Adds broken and blocking models for the armor item */
  protected void armor(String overrideName, ResourceLocation itemId, String... textures) throws IOException {
    JsonObject base = readToolJson(itemId);
    JsonObject broken = transformTool("armor/" + overrideName + "_broken", base, "", false, '_', "broken", textures);
    // PORT 1.21.4: emit the base + broken items/ definition so the resting (GUI) item renders
    toolItem(itemId, base, broken);
  }

  /** Adds broken and blocking models for the armor item */
  protected void armor(String overrideName, IdAwareObject<ResourceLocation> item, String... textures) throws IOException {
    armor(overrideName, item.getId(), textures);
  }

  /** Adds broken and blocking models for the armor item */
  protected void armor(String name, EnumObject<ArmorType,? extends Item> armor, ArmorType slot, String... textures) throws IOException {
    armor(name + '/' + slot.getName(), Loadables.ITEM.getKey(armor.get(slot)), textures);
  }

  /** Adds broken and blocking models for the armor set */
  protected void armor(String name, EnumObject<ArmorType,? extends Item> armor, ArmorType[] types, String... textures) throws IOException {
    for (ArmorType slot : types) {
      armor(name, armor, slot, textures);
    }
  }

  /** Adds broken and blocking models for the armor set */
  protected void armor(String name, EnumObject<ArmorType,? extends Item> armor, String... textures) throws IOException {
    armor(name, armor, ModifiableArmorMaterial.ARMOR_SLOTS, textures);
  }

  /** Creates models for fishing rods cast and broken */
  @SuppressWarnings("SameParameterValue") // API
  protected void fishingRod(IdAwareObject<ResourceLocation> tool, @Nullable JsonObject blocking, String[] castParts, String[] brokenParts) throws IOException {
    ResourceLocation id = tool.getId();
    String name = id.getPath();
    JsonObject base = readToolJson(id);
    String cast = "tool/" + name + "/cast";
    transformTool(cast,   base, "", false, '/', "cast", castParts);
    JsonObject broken = transformTool("tool/" + name + "/broken", base, "", false, '/', "broken", brokenParts);
    if (blocking != null) {
      withDisplay("tool/" + name + "/blocking", id, blocking);
      withDisplay("tool/" + name + "/blocking_cast", resource(cast), blocking);
    }
    // PORT 1.21.4: emit the base + broken items/ definition so the resting (GUI) item renders
    toolItem(id, base, broken);
  }

  /* Helpers */

  /** Reads a JSON file */
  protected JsonObject readJson(ResourceLocation path) throws IOException {
    return readResource(ResourceLocation.fromNamespaceAndPath(path.getNamespace(), "models/item/" + path.getPath() + ".json"));
  }

  /** Reads the legacy {@code tconstruct:tool} source model for a tool, kept outside {@code models/} as nothing can load it at runtime */
  protected JsonObject readToolJson(ResourceLocation tool) throws IOException {
    return readResource(ResourceLocation.fromNamespaceAndPath(tool.getNamespace(), "tool_models/" + tool.getPath() + ".json"));
  }

  /** Reads a JSON file at the given full resource path */
  private JsonObject readResource(ResourceLocation fullPath) throws IOException {
    try (BufferedReader reader = resourceManager.getResource(fullPath).orElseThrow(() -> new IOException("Missing model " + fullPath)).openAsReader()) {
      return GsonHelper.parse(reader);
    }
  }

  /** Creates a resource location under this mod */
  @SuppressWarnings("removal")
  protected ResourceLocation resource(String name) {
    return ResourceLocation.fromNamespaceAndPath(modId, name);
  }

  /** Creates a model with display from the given target */
  protected void withDisplay(String destination, ResourceLocation parent, JsonObject properties) {
    JsonObject model = new JsonObject();
    model.addProperty("parent", parent.withPrefix("item/").toString());
    model.add("display", properties.get("display"));
    models.put(destination, model);
  }

  /** Adds a new root to the array with the given suffix */
  protected static JsonArray copyAndSuffixRoot(JsonArray array, String suffix, boolean allRoots) {
    JsonArray newArray = new JsonArray();
    boolean first = true;
    for (JsonElement element : array) {
      if (allRoots || first) {
        newArray.add(element.getAsString() + suffix);
      }
      newArray.add(element);
      first = false;
    }
    return newArray;
  }

  /** Adds a part to the given tool */
  protected JsonObject addPart(JsonObject tool, String part, String toolName, String texture) {
    JsonObject textures = tool.getAsJsonObject("textures");
    // add the texture
    boolean large = GsonHelper.getAsBoolean(tool, "large", false);
    textures.addProperty(part, resource("item/tool/" + toolName + "/" + texture).toString());
    if (large) {
      textures.addProperty("large_" + part, resource("item/tool/" + toolName + "/large/" + texture).toString());
    }
    JsonObject partObject = new JsonObject();
    partObject.addProperty("name", part);
    tool.getAsJsonArray("parts").add(partObject);
    return tool;
  }

  /** Suffixes the passed textures with the given suffix */
  protected static JsonObject suffixTextures(JsonObject tool, String suffix, String... updateTextures) {
    // update parts that we were told to update
    boolean large = GsonHelper.getAsBoolean(tool, "large", false);
    JsonObject textures = tool.getAsJsonObject("textures");
    for (String part : updateTextures) {
      textures.addProperty(part, GsonHelper.getAsString(textures, part) + '_' + suffix);
      if (large) {
        textures.addProperty("large_" + part, GsonHelper.getAsString(textures, "large_" + part) + '_' + suffix);
      }
    }
    return tool;
  }

  /** Transforms the given tool by adding suffixes to listed textures and the modifier roots */
  @Deprecated
  protected JsonObject transformTool(String destination, JsonObject tool, String parent, boolean allRoots, String suffix, String... updateTextures) {
    return transformTool(destination, tool, parent, allRoots, '_', suffix, updateTextures);
  }

  /** Transforms the given tool by adding suffixes to listed textures and the modifier roots */
  protected JsonObject transformTool(String destination, JsonObject tool, String parent, boolean allRoots, char mapSeparator, String suffix, String... updateTextures) {
    JsonObject transformed = tool.deepCopy();
    // set parent if given
    if (!parent.isEmpty()) {
      transformed.addProperty("parent", parent);
    }
    // update parts that we were told to update
    suffixTextures(transformed, suffix, updateTextures);
    // add modifier roots
    if (transformed.has("modifier_roots")) {
      if (GsonHelper.getAsBoolean(transformed, "large", false)) {
        JsonObject roots = transformed.getAsJsonObject("modifier_roots");
        roots.add("small", copyAndSuffixRoot(roots.getAsJsonArray("small"), suffix + '/', allRoots));
        roots.add("large", copyAndSuffixRoot(roots.getAsJsonArray("large"), suffix + '/', allRoots));
      } else {
        transformed.add("modifier_roots", copyAndSuffixRoot(transformed.getAsJsonArray("modifier_roots"), suffix + '/', allRoots));
      }
    }
    if (transformed.has("modifier_maps")) {
      transformed.add("modifier_maps", copyAndSuffixRoot(transformed.getAsJsonArray("modifier_maps"), mapSeparator + suffix, allRoots));
    }
    // delete overrides, no need to nest them
    transformed.remove("overrides");
    models.put(destination, transformed);
    return transformed;
  }
}
