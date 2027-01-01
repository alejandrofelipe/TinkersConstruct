package slimeknights.tconstruct.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.context.ContextKey;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifierManager;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.resource.NeoForgeReloadListeners;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.block.entity.IRetexturedBlockEntity;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.modifiers.traits.skull.ChrysophiliteModifier;
import slimeknights.tconstruct.tools.data.ModifierIds;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Negative cases for every custom loot condition, function, pool entry and global loot modifier (M9 plan R1 guard S3). MC 26.3 replaces the
 * {@code conditions} / {@code functions} lists of pools, entries, functions and NeoForge loot modifiers with single optional holders; a codec
 * built with optional fields ignores an old key instead of failing, so a condition can vanish and its drop become unconditional while
 * everything still loads. Each case asserts that a false condition stops the drop (or leaves the stack untouched), with a positive control
 * proving the drop or the change happens when the condition is true:
 * <ul>
 *   <li>conditions: a pool guarded by the condition, rolled in a context where it is false and one where it is true;</li>
 *   <li>functions and entries: decoded with a never-true {@code minecraft:random_chance} condition next to an always-true one;</li>
 *   <li>global loot modifiers: the loaded ones, applied to crafted loot in contexts failing each of their conditions.</li>
 * </ul>
 * The JSON in this class is in the 26.3 shape (single {@code condition} / {@code modifier} holders, dispatch key {@code type}). Written in the
 * 26.2 shape ({@code conditions} / {@code functions} lists, keys {@code condition} / {@code function}), every condition, function and entry case
 * turned red on 26.3: the old keys load without an error and the drop becomes unconditional (Phase 3, S3 confirmed).
 */
public class LootConditionGameTests {
  /** Context parameter set allowing every parameter, so a case can build any context */
  private static final ContextKeySet ANY;
  static {
    ContextKeySet.Builder builder = new ContextKeySet.Builder();
    for (ContextKey<?> key : List.<ContextKey<?>>of(LootContextParams.THIS_ENTITY, LootContextParams.LAST_DAMAGE_PLAYER, LootContextParams.DAMAGE_SOURCE,
        LootContextParams.ATTACKING_ENTITY, LootContextParams.DIRECT_ATTACKING_ENTITY, LootContextParams.ORIGIN, LootContextParams.BLOCK_STATE,
        LootContextParams.BLOCK_ENTITY, LootContextParams.TOOL, LootContextParams.EXPLOSION_RADIUS, LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED)) {
      builder.optional(key);
    }
    ANY = builder.build();
  }
  /** Condition that never passes */
  private static final String NEVER = "{\"type\":\"minecraft:random_chance\",\"chance\":0.0}";
  /** Condition that always passes */
  private static final String ALWAYS = "{\"type\":\"minecraft:random_chance\",\"chance\":1.0}";
  /** Rolls of a random function before deciding it never or sometimes changes the stack */
  private static final int RANDOM_ROLLS = 40;
  /** Namespaces whose loot types must have a case */
  private static final Set<String> NAMESPACES = Set.of(TConstruct.MOD_ID, Mantle.modId);

  /* Contexts */

  /** Builds a loot context from the parameters, optionally naming the loot table being rolled */
  private static LootContext context(GameTestHelper helper, @Nullable Identifier table, Consumer<LootParams.Builder> parameters) {
    ServerLevel level = helper.getLevel();
    LootParams.Builder builder = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(new Vec3(2.5, 1, 2.5)));
    parameters.accept(builder);
    LootContext.Builder context = new LootContext.Builder(builder.create(ANY));
    if (table != null) {
      context.withQueriedLootTableId(table);
    }
    return context.create(Optional.empty());
  }

  /** Context with only an origin */
  private static LootContext origin(GameTestHelper helper) {
    return context(helper, null, params -> {});
  }

  /** Context of breaking the block with the tool */
  private static LootContext block(GameTestHelper helper, BlockState state, ItemStack tool) {
    return context(helper, null, params -> params.withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, tool));
  }

  /** Context of breaking the block with the tool, by the entity */
  private static LootContext blockBy(GameTestHelper helper, BlockState state, ItemStack tool, Entity entity) {
    return context(helper, null, params -> params.withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, tool)
                                                 .withParameter(LootContextParams.THIS_ENTITY, entity));
  }

  /** Context of killing the entity with the tool */
  private static LootContext entity(GameTestHelper helper, Entity entity, ItemStack tool) {
    return context(helper, null, params -> params.withParameter(LootContextParams.THIS_ENTITY, entity)
                                                 .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic())
                                                 .withParameter(LootContextParams.TOOL, tool));
  }

  /* Tools */

  /** Rock/wood/wood pickaxe with the given modifiers at level 1 */
  private static ItemStack pickaxe(ModifierId... modifiers) {
    ToolStack tool = ToolStack.createTool(TinkerTools.pickaxe.get(), TinkerTools.pickaxe.get().getToolDefinition(),
      MaterialNBT.of(MaterialVariant.of(MaterialIds.rock, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.wood, "")));
    for (ModifierId modifier : modifiers) {
      tool.addModifier(modifier, 1);
    }
    return tool.createStack();
  }

  /* Loot tables */

  /** Decodes a loot table */
  private static LootTable table(GameTestHelper helper, String json) {
    return LootTable.DIRECT_CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(json)).getOrThrow();
  }

  /** Rolls the table once, without the global loot modifiers (NeoForge runs them in {@code getRandomItems}: lustrous would add nuggets) */
  @SuppressWarnings("deprecation")
  private static List<ItemStack> roll(LootTable table, LootContext context) {
    List<ItemStack> drops = new ArrayList<>();
    table.getRandomItemsRaw(context, drops::add);
    return drops;
  }

  /** Drops as a readable list of {@code count item} */
  private static String describe(List<ItemStack> drops) {
    return drops.stream().map(stack -> stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()) + (stack.getComponentsPatch().isEmpty() ? "" : " " + stack.getComponentsPatch())).toList().toString();
  }

  /** Checks if the two drop lists hold the same stacks */
  private static boolean same(List<ItemStack> a, List<ItemStack> b) {
    if (a.size() != b.size()) {
      return false;
    }
    for (int i = 0; i < a.size(); i++) {
      if (!ItemStack.matches(a.get(i), b.get(i))) {
        return false;
      }
    }
    return true;
  }


  /* Conditions */

  /** A table whose only pool drops a stone, guarded by the condition */
  private static String guardedPool(String condition) {
    return "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:stone\"}],\"condition\":" + condition + "}]}";
  }

  /** Adds a failure unless the pool guarded by the false condition drops nothing and the one guarded by the true condition drops the stone */
  private static void checkCondition(GameTestHelper helper, List<String> problems, String id, String falseCondition, LootContext falseContext, String trueCondition, LootContext trueContext) {
    List<ItemStack> negative = roll(table(helper, guardedPool(falseCondition)), falseContext);
    List<ItemStack> positive = roll(table(helper, guardedPool(trueCondition)), trueContext);
    if (!negative.isEmpty()) {
      problems.add(id + " false still dropped " + describe(negative));
    }
    if (positive.size() != 1 || !positive.getFirst().is(Items.STONE)) {
      problems.add(id + " true dropped " + describe(positive) + ", expected the stone");
    }
  }

  /** Every custom loot condition stops a pool when false and lets it drop when true */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void custom_loot_conditions_stop_drops_when_false(GameTestHelper helper) {
    List<String> problems = new ArrayList<>();
    Set<String> covered = new TreeSet<>();
    BlockState stone = Blocks.STONE.defaultBlockState();
    BlockState log = Blocks.OAK_LOG.defaultBlockState();
    ItemStack plain = pickaxe();
    ItemStack lustrous = pickaxe(ModifierIds.lustrous);
    Entity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 1));

    for (String id : List.of("mantle:tag_filled", "tconstruct:tag_not_empty")) {
      covered.add(id);
      checkCondition(helper, problems, id,
        "{\"type\":\"" + id + "\",\"registry\":\"minecraft:item\",\"tag\":\"tconstruct:gametest/missing_tag\"}", origin(helper),
        "{\"type\":\"" + id + "\",\"registry\":\"minecraft:item\",\"tag\":\"c:nuggets/iron\"}", origin(helper));
    }
    covered.add("mantle:tag_empty");
    checkCondition(helper, problems, "mantle:tag_empty",
      "{\"type\":\"mantle:tag_empty\",\"registry\":\"minecraft:item\",\"tag\":\"c:nuggets/iron\"}", origin(helper),
      "{\"type\":\"mantle:tag_empty\",\"registry\":\"minecraft:item\",\"tag\":\"tconstruct:gametest/missing_tag\"}", origin(helper));
    covered.add("mantle:block_tag");
    String logs = "{\"type\":\"mantle:block_tag\",\"tag\":\"minecraft:logs\"}";
    checkCondition(helper, problems, "mantle:block_tag", logs, block(helper, stone, plain), logs, block(helper, log, plain));
    for (String id : List.of("mantle:has_context_set", "tconstruct:has_context_set")) {
      covered.add(id);
      String entitySet = "{\"type\":\"" + id + "\",\"set\":\"minecraft:entity\"}";
      checkCondition(helper, problems, id, entitySet, block(helper, stone, plain), entitySet, entity(helper, pig, plain));
    }
    covered.add("tconstruct:block_or_entity");
    String blockOrEntity = "{\"type\":\"tconstruct:block_or_entity\"}";
    checkCondition(helper, problems, "tconstruct:block_or_entity", blockOrEntity, origin(helper), blockOrEntity, block(helper, stone, plain));
    covered.add("tconstruct:has_modifier");
    String hasLustrous = "{\"type\":\"tconstruct:has_modifier\",\"modifier\":\"tconstruct:lustrous\"}";
    checkCondition(helper, problems, "tconstruct:has_modifier", hasLustrous, block(helper, stone, plain), hasLustrous, block(helper, stone, lustrous));
    covered.add("tconstruct:config");
    // wither_bone_conversion is always off, wither_bone_drop is on by default
    checkCondition(helper, problems, "tconstruct:config",
      "{\"type\":\"tconstruct:config\",\"prop\":\"wither_bone_conversion\"}", origin(helper),
      "{\"type\":\"tconstruct:config\",\"prop\":\"wither_bone_drop\"}", origin(helper));
    // has_chrysophilite needs equipment change hooks to run: chrysophilite_loot_follows_the_equipment
    covered.add("tconstruct:has_chrysophilite");

    Set<String> registered = BuiltInRegistries.LOOT_CONDITION_TYPE.keySet().stream()
      .filter(id -> NAMESPACES.contains(id.getNamespace())).map(Identifier::toString).collect(Collectors.toCollection(TreeSet::new));
    if (!covered.equals(registered)) {
      problems.add("loot conditions without a case: registered " + registered + ", covered " + covered);
    }
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    helper.succeed();
  }


  /* Functions */

  /** A table dropping the item through the function, which carries the condition */
  private static String functionTable(String item, String function, String condition) {
    String withCondition = condition.isEmpty() ? function : function.substring(0, function.length() - 1) + ",\"condition\":" + condition + "}";
    return "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"" + item + "\",\"modifier\":" + withCondition + "}]}]}";
  }

  /**
   * Adds a failure unless the function guarded by a never-true condition leaves the drop as the plain item, and the one guarded by an
   * always-true condition changes it. Random functions are rolled several times: never changed against changed at least once.
   */
  private static void checkFunction(GameTestHelper helper, List<String> problems, String id, String item, String function, LootContext context) {
    List<ItemStack> plain = roll(table(helper, "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"" + item + "\"}]}]}"), context);
    LootTable never = table(helper, functionTable(item, function, NEVER));
    LootTable always = table(helper, functionTable(item, function, ALWAYS));
    boolean changed = false;
    for (int i = 0; i < RANDOM_ROLLS; i++) {
      List<ItemStack> negative = roll(never, context);
      if (!same(negative, plain)) {
        problems.add(id + " with a false condition changed " + describe(plain) + " into " + describe(negative));
        break;
      }
      if (!same(roll(always, context), plain)) {
        changed = true;
      }
    }
    if (!changed) {
      problems.add(id + " with a true condition never changed " + describe(plain) + " in " + RANDOM_ROLLS + " rolls");
    }
  }

  /** Every custom loot function leaves the stack alone when its condition is false, and changes it when true */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void custom_loot_functions_skip_when_condition_false(GameTestHelper helper) {
    List<String> problems = new ArrayList<>();
    Set<String> covered = new TreeSet<>();
    ServerLevel level = helper.getLevel();

    covered.add("mantle:set_fluid");
    checkFunction(helper, problems, "mantle:set_fluid", "tconstruct:scorched_lantern",
      "{\"type\":\"mantle:set_fluid\",\"fluid\":{\"id\":\"tconstruct:blazing_blood\",\"amount\":50}}", origin(helper));
    covered.add("tconstruct:add_tool_data");
    checkFunction(helper, problems, "tconstruct:add_tool_data", "tconstruct:battlesign",
      "{\"type\":\"tconstruct:add_tool_data\",\"materials\":[{\"type\":\"tconstruct:ancient\"},{\"type\":\"tconstruct:ancient\"}]}", origin(helper));
    covered.add("tconstruct:ancient_tool_trade");
    checkFunction(helper, problems, "tconstruct:ancient_tool_trade", "minecraft:emerald", "{\"type\":\"tconstruct:ancient_tool_trade\"}", origin(helper));
    covered.add("tconstruct:modifier_bonus");
    checkFunction(helper, problems, "tconstruct:modifier_bonus", "minecraft:iron_nugget",
      "{\"type\":\"tconstruct:modifier_bonus\",\"formula\":\"minecraft:ore_drops\",\"include_base\":true,\"modifier\":\"tconstruct:lustrous\"}",
      block(helper, Blocks.IRON_ORE.defaultBlockState(), pickaxe(ModifierIds.lustrous)));

    // retextured block entity for fill_retextured_block
    covered.add("mantle:fill_retextured_block");
    BlockPos stationPos = helper.absolutePos(new BlockPos(3, 1, 3));
    level.setBlockAndUpdate(stationPos, TinkerTables.craftingStation.get().defaultBlockState());
    if (level.getBlockEntity(stationPos) instanceof IRetexturedBlockEntity station) {
      station.updateTexture("minecraft:oak_planks");
      LootContext withStation = context(helper, null, params -> params.withParameter(LootContextParams.BLOCK_STATE, level.getBlockState(stationPos))
                                                                       .withParameter(LootContextParams.BLOCK_ENTITY, level.getBlockEntity(stationPos)));
      checkFunction(helper, problems, "mantle:fill_retextured_block", "tconstruct:crafting_station", "{\"type\":\"mantle:fill_retextured_block\"}", withStation);
    } else {
      problems.add("crafting station has no retextured block entity: " + level.getBlockEntity(stationPos));
    }
    // chrysophilite_bonus needs equipment change hooks to run: chrysophilite_loot_follows_the_equipment
    covered.add("tconstruct:chrysophilite_bonus");

    Set<String> registered = BuiltInRegistries.LOOT_FUNCTION_TYPE.keySet().stream()
      .filter(id -> NAMESPACES.contains(id.getNamespace())).map(Identifier::toString).collect(Collectors.toCollection(TreeSet::new));
    if (!covered.equals(registered)) {
      problems.add("loot functions without a case: registered " + registered + ", covered " + covered);
    }
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    helper.succeed();
  }


  /* Pool entries */

  /** A table whose only pool holds the entry, which carries the condition */
  private static String entryTable(String entry, String condition) {
    return "{\"pools\":[{\"rolls\":1,\"entries\":[" + entry.substring(0, entry.length() - 1) + ",\"condition\":" + condition + "}]}]}";
  }

  /** Every custom pool entry drops nothing when its condition is false, and something when true */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void custom_loot_entries_skip_when_condition_false(GameTestHelper helper) {
    Map<String, String> entries = new TreeMap<>(Map.of(
      "mantle:tag_preference", "{\"type\":\"mantle:tag_preference\",\"tag\":\"c:nuggets/iron\"}",
      "tconstruct:tag_preference", "{\"type\":\"tconstruct:tag_preference\",\"tag\":\"c:nuggets/iron\"}",
      "tconstruct:tool_part", "{\"type\":\"tconstruct:tool_part\",\"tag\":\"tconstruct:parts/bartered\",\"material\":{\"type\":\"tconstruct:random\",\"allow_hidden\":true,\"material\":{\"type\":\"mantle:tag\",\"tag\":\"tconstruct:bartered\"}}}"));
    List<String> problems = new ArrayList<>();
    LootContext context = origin(helper);
    for (Map.Entry<String, String> entry : entries.entrySet()) {
      List<ItemStack> negative = roll(table(helper, entryTable(entry.getValue(), NEVER)), context);
      List<ItemStack> positive = roll(table(helper, entryTable(entry.getValue(), ALWAYS)), context);
      if (!negative.isEmpty()) {
        problems.add(entry.getKey() + " with a false condition dropped " + describe(negative));
      }
      if (positive.isEmpty()) {
        problems.add(entry.getKey() + " with a true condition dropped nothing");
      }
    }
    Set<String> registered = BuiltInRegistries.LOOT_POOL_ENTRY_TYPE.keySet().stream()
      .filter(id -> NAMESPACES.contains(id.getNamespace())).map(Identifier::toString).collect(Collectors.toCollection(TreeSet::new));
    if (!entries.keySet().equals(registered)) {
      problems.add("loot entries without a case: registered " + registered + ", covered " + entries.keySet());
    }
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    helper.succeed();
  }


  /* Global loot modifiers */

  /** The loaded global loot modifier with the id */
  private static IGlobalLootModifier modifier(GameTestHelper helper, String path) {
    LootModifierManager manager = helper.getLevel().getServer().getServerResources().managers().getListener(NeoForgeReloadListeners.LOOT_MODIFIERS_KEY);
    for (IGlobalLootModifier modifier : manager.getSortedModifiers()) {
      if (TConstruct.getResource(path).equals(manager.getId(modifier))) {
        return modifier;
      }
    }
    throw new IllegalStateException("loot modifier tconstruct:" + path + " is not loaded");
  }

  /** Applies the modifier to a copy of the loot */
  private static List<ItemStack> apply(IGlobalLootModifier modifier, LootContext context, ItemStack... loot) {
    ObjectArrayList<ItemStack> list = new ObjectArrayList<>();
    for (ItemStack stack : loot) {
      list.add(stack.copy());
    }
    return modifier.apply(list, context);
  }

  /** Checks if any of the drops is the item */
  private static boolean has(List<ItemStack> drops, net.minecraft.world.item.Item item) {
    return drops.stream().anyMatch(stack -> stack.is(item));
  }

  /**
   * Adds a failure unless the modifier, applied repeatedly, never adds the item in the negative context and adds it at least once in the
   * positive one (the added counts are random)
   */
  private static void checkAdds(GameTestHelper helper, List<String> problems, String name, IGlobalLootModifier modifier, net.minecraft.world.item.Item item,
                                LootContext negative, ItemStack[] negativeLoot, @Nullable LootContext positive, ItemStack... positiveLoot) {
    boolean added = false;
    for (int i = 0; i < RANDOM_ROLLS; i++) {
      List<ItemStack> result = apply(modifier, negative, negativeLoot);
      if (has(result, item)) {
        problems.add(name + ": added " + describe(result));
        return;
      }
      if (positive != null && has(apply(modifier, positive, positiveLoot), item)) {
        added = true;
      }
    }
    if (positive != null && !added) {
      problems.add(name + ": positive control never added " + BuiltInRegistries.ITEM.getKey(item));
    }
  }

  /**
   * The loaded Tinkers global loot modifiers do nothing when one of their conditions fails: lustrous, tasty bacon, the wither bone and the
   * modifier hook (chrysophilite needs equipment hooks: {@link #chrysophilite_loot_follows_the_equipment})
   */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void loot_modifiers_skip_when_a_condition_fails(GameTestHelper helper) {
    List<String> problems = new ArrayList<>();
    ItemStack plain = pickaxe();
    ItemStack lustrousTool = pickaxe(ModifierIds.lustrous);
    BlockState ironOre = Blocks.IRON_ORE.defaultBlockState();
    BlockState stone = Blocks.STONE.defaultBlockState();
    ItemStack rawIron = new ItemStack(Items.RAW_IRON);

    // lustrous (mantle:add_entry, mantle:block_tag, tconstruct:has_modifier, mantle:tag_preference, tconstruct:modifier_bonus, post conditions)
    IGlobalLootModifier lustrous = modifier(helper, "lustrous/iron");
    LootContext ironWithLustrous = block(helper, ironOre, lustrousTool);
    checkAdds(helper, problems, "lustrous/iron without the modifier", lustrous, Items.IRON_NUGGET, block(helper, ironOre, plain), new ItemStack[] {rawIron}, ironWithLustrous, rawIron);
    checkAdds(helper, problems, "lustrous/iron on stone", lustrous, Items.IRON_NUGGET, block(helper, stone, lustrousTool), new ItemStack[] {rawIron}, null);
    checkAdds(helper, problems, "lustrous/iron when the ore itself drops", lustrous, Items.IRON_NUGGET, ironWithLustrous, new ItemStack[] {new ItemStack(Items.IRON_ORE)}, null);

    // tasty bacon (mantle:add_entry, tconstruct:has_context_set, entity_properties, tconstruct:has_modifier)
    IGlobalLootModifier bacon = modifier(helper, "tasty_bacon");
    net.minecraft.world.item.Item baconItem = BuiltInRegistries.ITEM.getValue(TConstruct.getResource("bacon"));
    Entity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 1));
    Entity cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 3));
    ItemStack tasty = pickaxe(ModifierIds.tasty);
    LootContext pigWithTasty = entity(helper, pig, tasty);
    checkAdds(helper, problems, "tasty_bacon without the modifier", bacon, baconItem, entity(helper, pig, plain), new ItemStack[0], pigWithTasty);
    checkAdds(helper, problems, "tasty_bacon on a cow", bacon, baconItem, entity(helper, cow, tasty), new ItemStack[0], null);
    checkAdds(helper, problems, "tasty_bacon without an entity context", bacon, baconItem, blockBy(helper, stone, tasty, pig), new ItemStack[0], null);

    // wither bone (mantle:replace_item, neoforge:loot_table_id, tconstruct:config)
    IGlobalLootModifier witherBone = modifier(helper, "wither_bone");
    net.minecraft.world.item.Item necroticBone = BuiltInRegistries.ITEM.getValue(TConstruct.getResource("necrotic_bone"));
    LootContext skeleton = context(helper, Identifier.withDefaultNamespace("entities/skeleton"), params -> {});
    LootContext witherSkeleton = context(helper, Identifier.withDefaultNamespace("entities/wither_skeleton"), params -> {});
    List<ItemStack> fromSkeleton = apply(witherBone, skeleton, new ItemStack(Items.BONE));
    List<ItemStack> fromWither = apply(witherBone, witherSkeleton, new ItemStack(Items.BONE));
    if (has(fromSkeleton, necroticBone) || !has(fromSkeleton, Items.BONE)) {
      problems.add("wither_bone replaced a skeleton's bone: " + describe(fromSkeleton));
    }
    if (!has(fromWither, necroticBone)) {
      problems.add("wither_bone positive control: a wither skeleton's bone became " + describe(fromWither));
    }

    // modifier hook (tconstruct:modifier_hook, tconstruct:block_or_entity): autosmelt only runs for a block or an entity
    IGlobalLootModifier hook = modifier(helper, "modifier_hook");
    ItemStack autosmelt = pickaxe(ModifierIds.autosmelt);
    List<ItemStack> noBlock = apply(hook, context(helper, null, params -> params.withParameter(LootContextParams.TOOL, autosmelt)), rawIron);
    List<ItemStack> withBlock = apply(hook, block(helper, ironOre, autosmelt), rawIron);
    if (!has(noBlock, Items.RAW_IRON) || has(noBlock, Items.IRON_INGOT)) {
      problems.add("modifier_hook ran without a block or entity: " + describe(noBlock));
    }
    if (!has(withBlock, Items.IRON_INGOT)) {
      problems.add("modifier_hook positive control: autosmelt on iron ore gave " + describe(withBlock));
    }

    // every loot modifier serializer of ours has a case here or in the chrysophilite test
    Set<String> registered = NeoForgeRegistries.GLOBAL_LOOT_MODIFIER_SERIALIZERS.keySet().stream()
      .filter(id -> NAMESPACES.contains(id.getNamespace())).map(Identifier::toString).collect(Collectors.toCollection(TreeSet::new));
    Set<String> covered = new TreeSet<>(Set.of("mantle:add_entry", "mantle:replace_item", "tconstruct:modifier_hook"));
    if (!covered.equals(registered)) {
      problems.add("loot modifier serializers without a case: registered " + registered + ", covered " + covered);
    }
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    helper.succeed();
  }

  /** A helmet carrying the chrysophilite modifier */
  private static ItemStack chrysophiliteHelmet() {
    ItemStack helmet = ToolBuildHandler.buildItemRandomMaterials(TinkerTools.travelersGear.get(ArmorType.HELMET), RandomSource.create(42));
    ToolStack tool = ToolStack.from(helmet);
    tool.addModifier(TinkerModifiers.chrysophilite.getId(), 1);
    return tool.createStack();
  }

  /**
   * {@code tconstruct:has_chrysophilite} and {@code tconstruct:chrysophilite_bonus} read the gold the entity wears, which only the equipment
   * change hooks set: a zombie wears a chrysophilite helmet, another wears nothing. The loaded chrysophilite loot modifier adds gold nuggets
   * to gold ore broken by the first only; the condition and the bonus function skip when false and apply when true.
   */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void chrysophilite_loot_follows_the_equipment(GameTestHelper helper) {
    Zombie golden = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
    Zombie bare = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 1, 3));
    golden.setItemSlot(EquipmentSlot.HEAD, chrysophiliteHelmet());
    // the equipment change is seen on the zombie's next tick
    helper.runAfterDelay(5, () -> {
      List<String> problems = new ArrayList<>();
      int gold = ChrysophiliteModifier.getTotalGold(golden);
      helper.assertTrue(gold > 0, Component.literal("the zombie wearing a chrysophilite helmet has no gold"));
      ItemStack plain = pickaxe();
      BlockState goldOre = Blocks.GOLD_ORE.defaultBlockState();
      BlockState stone = Blocks.STONE.defaultBlockState();

      String condition = "{\"type\":\"tconstruct:has_chrysophilite\"}";
      checkCondition(helper, problems, "tconstruct:has_chrysophilite", condition, blockBy(helper, stone, plain, bare), condition, blockBy(helper, stone, plain, golden));
      checkFunction(helper, problems, "tconstruct:chrysophilite_bonus", "minecraft:gold_nugget",
        "{\"type\":\"tconstruct:chrysophilite_bonus\",\"formula\":\"minecraft:ore_drops\",\"include_base\":true}", blockBy(helper, goldOre, plain, golden));

      IGlobalLootModifier modifier = modifier(helper, "chrysophilite_modifier");
      ItemStack rawGold = new ItemStack(Items.RAW_GOLD);
      checkAdds(helper, problems, "chrysophilite_modifier without gold", modifier, Items.GOLD_NUGGET, blockBy(helper, goldOre, plain, bare), new ItemStack[] {rawGold},
                blockBy(helper, goldOre, plain, golden), rawGold);
      checkAdds(helper, problems, "chrysophilite_modifier on stone", modifier, Items.GOLD_NUGGET, blockBy(helper, stone, plain, golden), new ItemStack[] {rawGold}, null);
      helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
      helper.succeed();
    });
  }
}
