package slimeknights.tconstruct.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Compostable;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.NumberDispatcher;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.level.storage.loot.providers.number.ints.WeightedListValue;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbility;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.Mantle;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerHookValues;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolActionTransforms;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.smeltery.block.entity.module.SolidFuelModule;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.world.TinkerWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Parity records of the gameplay hooks MC 26.3 turns into data (M9 plan R1 guard S11, decision D-HOOKS): furnace fuel ({@code FuelValues},
 * {@code IItemExtension#getBurnTime}, {@code FurnaceFuelBurnTimeEvent} become the {@code cooking_fuel} component), brewing
 * ({@code PotionBrewing} and {@code RegisterBrewingRecipesEvent} become recipes), composting ({@code ComposterBlock#add} becomes the
 * {@code compostable} component), stripping/tilling/flattening ({@code AxeItem} / {@code HoeItem} / {@code ShovelItem} become block
 * transformers) and mob spawns ({@code MobSpawnSettings} becomes an environment attribute). Each test records the 26.2 values as a sorted
 * string, so the port can prove parity value by value and any difference shows up with numbers. The values were measured on 26.2 (Tinkers
 * 3.18.4) by this suite; on 26.3 each record is measured through the new data path (furnace block entity, composter, brewing recipes, block
 * transformers, environment attribute). The only intended difference is composting: the chances Tinkers registered on 26.2, which did nothing
 * there, are now effective (decision D-HOOKS).
 */
public class HookParityGameTests {
  /** Namespaces whose items and blocks are recorded */
  private static final Set<String> NAMESPACES = Set.of(TConstruct.MOD_ID, Mantle.modId);

  /** Fails unless the measured record equals the expected one; logs the measured record either way, so a changed value can be read */
  private static void expectRecord(GameTestHelper helper, String name, Map<String, ? extends Iterable<String>> measured, String expected) {
    StringBuilder builder = new StringBuilder();
    for (Map.Entry<String, ? extends Iterable<String>> entry : measured.entrySet()) {
      builder.append(entry.getKey()).append(": ").append(String.join(" ", entry.getValue())).append('\n');
    }
    String actual = builder.toString();
    TConstruct.LOG.info("M9 parity record {}:\n{}", name, actual);
    helper.assertTrue(actual.equals(expected), Component.literal(name + " changed; measured:\n" + actual + "expected:\n" + expected));
  }

  /** Groups the entries by value, ids sorted */
  private static <T> Map<String, Set<String>> group(Map<String, T> values, Function<T, String> key) {
    Map<String, Set<String>> grouped = new TreeMap<>();
    values.forEach((id, value) -> grouped.computeIfAbsent(key.apply(value), k -> new TreeSet<>()).add(id));
    return grouped;
  }

  /** Our items, sorted by id */
  private static Map<String, Item> ourItems() {
    Map<String, Item> items = new TreeMap<>();
    for (Map.Entry<net.minecraft.resources.ResourceKey<Item>, Item> entry : BuiltInRegistries.ITEM.entrySet()) {
      if (NAMESPACES.contains(entry.getKey().identifier().getNamespace())) {
        items.put(entry.getKey().identifier().toString(), entry.getValue());
      }
    }
    return items;
  }


  /* Fuel */

  /**
   * Burn time of every Tinkers and Mantle item in a furnace, by time: the values measured on 26.2 (burnable wood items, fluid buckets through
   * the event, tag based vanilla fuels). 26.3: the {@code cooking_fuel} component, resolved by the furnace itself.
   */
  private static final String FUEL = """
    000100: tconstruct:earth_slime_sapling tconstruct:ender_slime_sapling tconstruct:sky_slime_sapling
    000200: tconstruct:bloodshroom_sign tconstruct:enderbark_sign tconstruct:greenheart_sign tconstruct:skyroot_sign
    000800: tconstruct:bloodshroom_hanging_sign tconstruct:enderbark_hanging_sign tconstruct:greenheart_hanging_sign tconstruct:skyroot_hanging_sign
    030000: tconstruct:blazing_blood_bucket
    """;

  /**
   * Burn time the furnace block entity gives the fuel, through its own resolution ({@code AbstractFurnaceBlockEntity#getBurnDuration} with the
   * furnace loot context): a fresh furnace of the given block with raw iron to cook and the fuel, ticked once, then its saved
   * {@code lit_total_time}
   */
  private static int furnaceBurnTime(GameTestHelper helper, Block furnace, BlockPos relative, ItemStack fuel) {
    ServerLevel level = helper.getLevel();
    BlockPos pos = helper.absolutePos(relative);
    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    level.setBlockAndUpdate(pos, furnace.defaultBlockState());
    if (!(level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity entity)) {
      return -1;
    }
    entity.setItem(0, new ItemStack(Items.RAW_IRON));
    entity.setItem(1, fuel.copy());
    AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), entity);
    int time = entity.saveWithoutMetadata(level.registryAccess()).getIntOr("lit_total_time", 0);
    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    return time;
  }

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void fuel_burn_times_parity(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    BlockPos furnacePos = new BlockPos(2, 1, 2);
    // positive control: a vanilla fuel through the same path
    int lava = furnaceBurnTime(helper, Blocks.FURNACE, furnacePos, new ItemStack(Items.LAVA_BUCKET));
    helper.assertTrue(lava == 20000, Component.literal("control: lava bucket burns " + lava + " in a furnace, expected 20000"));
    Map<String, Integer> times = new TreeMap<>();
    List<String> problems = new ArrayList<>();
    ourItems().forEach((id, item) -> {
      ItemStack stack = new ItemStack(item);
      if (!stack.has(DataComponents.COOKING_FUEL)) {
        return;
      }
      int smelting = furnaceBurnTime(helper, Blocks.FURNACE, furnacePos, stack);
      int heater = SolidFuelModule.getBurnTime(level, stack);
      if (smelting != heater) {
        problems.add(id + " burns " + smelting + " in a furnace but " + heater + " in a heater");
      }
      if (smelting > 0) {
        times.put(id, smelting);
      } else {
        // a cooking_fuel component whose provider is missing resolves to 0 silently
        problems.add(id + " has a cooking_fuel component but burns " + smelting);
      }
    });
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    expectRecord(helper, "fuel", group(times, time -> String.format("%06d", time)), FUEL);
    helper.succeed();
  }


  /* Composting */

  /**
   * Compost chance of every Tinkers and Mantle item, by chance. On 26.2 nothing of ours was effectively compostable (NeoForge read only its
   * {@code neoforge:compostables} data map, Tinkers registered its chances through the deprecated {@code ComposterBlock.COMPOSTABLES}): these
   * are the chances Tinkers registered there, which 26.3 makes effective on purpose through the {@code compostable} component (decision D-HOOKS).
   */
  private static final String COMPOST = """
    chance 0.35: tconstruct:blood_slime_grass_seeds tconstruct:blood_slime_sapling tconstruct:blood_slime_tall_grass tconstruct:earth_slime_grass_seeds tconstruct:earth_slime_leaves tconstruct:earth_slime_sapling tconstruct:earth_slime_tall_grass tconstruct:ender_slime_grass_seeds tconstruct:ender_slime_leaves tconstruct:ender_slime_sapling tconstruct:ender_slime_tall_grass tconstruct:ichor_slime_grass_seeds tconstruct:ichor_slime_sapling tconstruct:ichor_slime_tall_grass tconstruct:sky_slime_grass_seeds tconstruct:sky_slime_leaves tconstruct:sky_slime_sapling tconstruct:sky_slime_tall_grass
    chance 0.40: tconstruct:enderbark_roots
    chance 0.50: tconstruct:ender_slime_vine tconstruct:sky_slime_vine
    chance 0.65: tconstruct:blood_slime_fern tconstruct:earth_slime_fern tconstruct:ender_slime_fern tconstruct:ichor_slime_fern tconstruct:sky_slime_fern
    chance 0.85: tconstruct:blood_slime_leaves tconstruct:ichor_slime_leaves
    chance 1.00: tconstruct:blood_cake tconstruct:earth_cake tconstruct:ender_cake tconstruct:ichor_cake tconstruct:magma_cake tconstruct:sky_cake
    """;

  /**
   * Chance in 100 that the compostable provider adds a layer to a non-empty composter, read from the structure the vanilla and Tinkers
   * bootstraps build ({@code NumberDispatcher} with the empty composter case, falling back to a weighted list of 1 and 0; a constant 1 for 100,
   * as {@code ContextIntProviders#compostable} builds {@code compostable/always_add_one}); -1 if it has another shape
   */
  private static int layerChance(ContextIntProvider provider) {
    if (provider instanceof ConstantValue(int value)) {
      return value == 1 ? 100 : -1;
    }
    if (provider instanceof NumberDispatcher dispatcher && dispatcher.defaultValue().value() instanceof WeightedListValue weighted) {
      int total = 0;
      int adding = 0;
      for (Weighted<Holder<ContextIntProvider>> entry : weighted.distribution().unwrap()) {
        total += entry.weight();
        if (entry.value().value() instanceof ConstantValue(int value) && value == 1) {
          adding += entry.weight();
        }
      }
      return total == 100 ? adding : -1;
    }
    return -1;
  }

  /** Resolves the compostable provider of the stack in the server registry, null if the stack has none or its key is missing */
  @Nullable
  private static ContextIntProvider compostProvider(ServerLevel level, ItemStack stack) {
    Compostable compostable = stack.get(DataComponents.COMPOSTABLE);
    if (compostable == null || !(compostable.layers() instanceof ResolvableInt.Reference(ResourceKey<ContextIntProvider> key))) {
      return null;
    }
    return level.getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.CONTEXT_INT_PROVIDER).get(key).map(Holder::value).orElse(null);
  }

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void compost_chances_parity(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    BlockPos composter = helper.absolutePos(new BlockPos(2, 1, 2));
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    Map<String, Float> chances = new TreeMap<>();
    List<String> problems = new ArrayList<>();
    ourItems().forEach((id, item) -> {
      ItemStack stack = new ItemStack(item);
      if (!stack.has(DataComponents.COMPOSTABLE)) {
        return;
      }
      ContextIntProvider provider = compostProvider(level, stack);
      int chance = provider == null ? -1 : layerChance(provider);
      if (chance < 0) {
        problems.add(id + " has an unresolved or unknown compostable provider " + stack.get(DataComponents.COMPOSTABLE));
        return;
      }
      chances.put(id, chance / 100f);
      // effective: the composter itself adds the first layer to an empty composter for any compostable whose provider resolves
      level.setBlockAndUpdate(composter, Blocks.COMPOSTER.defaultBlockState());
      BlockState after = ComposterBlock.insertItem(player, level.getBlockState(composter), level, stack.copy(), composter);
      if (after.getValue(ComposterBlock.LEVEL) != 1) {
        problems.add(id + " added no layer to an empty composter");
      }
    });
    level.setBlockAndUpdate(composter, Blocks.AIR.defaultBlockState());
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    Map<String, Set<String>> record = new TreeMap<>();
    group(chances, chance -> String.format(java.util.Locale.ROOT, "%.2f", chance)).forEach((chance, ids) -> record.put("chance " + chance, ids));
    expectRecord(helper, "compost", record, COMPOST);
    helper.succeed();
  }


  /* Hook value keys */

  /**
   * The {@code tconstruct:context_int_provider/*} entries exist in the server registry and hold the intended values. There is no runtime
   * fallback: a {@code ResolvableInt.Reference} to a missing key resolves to its default, 0, so without these entries the Tinkers compost
   * chances and the blazing blood burn time silently do nothing. Vanilla keys checked through the same path are the positive controls.
   */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void hook_value_keys_resolve(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    HolderGetter<ContextIntProvider> providers = level.getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.CONTEXT_INT_PROVIDER);
    List<String> problems = new ArrayList<>();
    for (ResourceKey<ContextIntProvider> key : List.of(ContextIntProviders.COMPOSTABLE_LOW, ContextIntProviders.COOKING_TIME_LAVA_BUCKET,
                                                       TinkerHookValues.COMPOSTABLE_SLIMY, TinkerHookValues.COMPOSTABLE_ROOTS, TinkerHookValues.COOKING_TIME_BLAZING_BLOOD)) {
      if (providers.get(key).isEmpty()) {
        problems.add(key.identifier() + " missing from the server registry");
      }
    }
    Map<ResourceKey<ContextIntProvider>, Integer> compost = Map.of(
      ContextIntProviders.COMPOSTABLE_LOW, 30, TinkerHookValues.COMPOSTABLE_SLIMY, 35, TinkerHookValues.COMPOSTABLE_ROOTS, 40);
    compost.forEach((key, expected) -> {
      int chance = providers.get(key).map(holder -> layerChance(holder.value())).orElse(-1);
      if (chance != expected) {
        problems.add(key.identifier() + " adds a layer " + chance + " times in 100, expected " + expected);
      }
    });
    BlockPos furnacePos = new BlockPos(2, 1, 2);
    ItemStack blazingBlood = new ItemStack(TinkerFluids.blazingBlood.getBucket());
    Map<String, Integer> times = new TreeMap<>();
    times.put("lava bucket in a furnace", furnaceBurnTime(helper, Blocks.FURNACE, furnacePos, new ItemStack(Items.LAVA_BUCKET)));
    times.put("lava bucket in a blast furnace", furnaceBurnTime(helper, Blocks.BLAST_FURNACE, furnacePos, new ItemStack(Items.LAVA_BUCKET)));
    times.put("blazing blood bucket in a furnace", furnaceBurnTime(helper, Blocks.FURNACE, furnacePos, blazingBlood));
    times.put("blazing blood bucket in a blast furnace", furnaceBurnTime(helper, Blocks.BLAST_FURNACE, furnacePos, blazingBlood));
    Map<String, Integer> expectedTimes = new TreeMap<>(Map.of(
      "lava bucket in a furnace", 20000, "lava bucket in a blast furnace", 10000,
      "blazing blood bucket in a furnace", 30000, "blazing blood bucket in a blast furnace", 15000));
    if (!times.equals(expectedTimes)) {
      problems.add("burn times " + times + ", expected " + expectedTimes);
    }
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    helper.succeed();
  }


  /* Brewing */

  /** The Tinkers brewing recipes, as {@code input + ingredient -> output} */
  private static final String BREWING = """
    minecraft:glass_bottle + minecraft:gunpowder: 1 tconstruct:splash_bottle
    minecraft:glass_bottle + minecraft:magma_block: 1 tconstruct:magma_bottle
    minecraft:glass_bottle + tconstruct:earth_congealed_slime: 1 tconstruct:earth_slime_bottle
    minecraft:glass_bottle + tconstruct:ender_congealed_slime: 1 tconstruct:ender_slime_bottle
    minecraft:glass_bottle + tconstruct:ichor_congealed_slime: 1 tconstruct:ichor_slime_bottle
    minecraft:glass_bottle + tconstruct:sky_congealed_slime: 1 tconstruct:sky_slime_bottle
    tconstruct:splash_bottle + minecraft:dragon_breath: 1 tconstruct:lingering_bottle
    """;

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void brewing_recipes_parity(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    // 26.3: brewing is recipe data, looked up like the brewing stand does
    RecipeManager.CachedCheck<BrewingInput, BrewingRecipe> brewing = RecipeManager.createCheck(RecipeType.BREWING);
    Set<Item> inputs = new java.util.LinkedHashSet<>(List.of(Items.GLASS_BOTTLE));
    BuiltInRegistries.ITEM.getTagOrEmpty(TinkerTags.Items.SPLASH_BOTTLE).forEach(holder -> inputs.add(holder.value()));
    Set<Item> ingredients = new java.util.LinkedHashSet<>(List.of(Items.GUNPOWDER, Items.DRAGON_BREATH, Items.MAGMA_BLOCK, Items.SUGAR, Items.REDSTONE, Items.NETHER_WART));
    for (SlimeType slime : SlimeType.values()) {
      ingredients.add(TinkerWorld.congealedSlime.get(slime).asItem());
    }
    Map<String, Set<String>> recipes = new TreeMap<>();
    for (Item input : inputs) {
      for (Item ingredient : ingredients) {
        ItemStack source = new ItemStack(input);
        ItemStack reagent = new ItemStack(ingredient);
        BrewingInput mix = new BrewingInput(source, reagent);
        Optional<RecipeHolder<BrewingRecipe>> recipe = brewing.getRecipeFor(mix, level);
        if (recipe.isPresent()) {
          ItemStack output = recipe.get().value().assemble(mix);
          recipes.computeIfAbsent(BuiltInRegistries.ITEM.getKey(input) + " + " + BuiltInRegistries.ITEM.getKey(ingredient), k -> new TreeSet<>())
                 .add(output.getCount() + " " + BuiltInRegistries.ITEM.getKey(output.getItem()));
        }
      }
    }
    expectRecord(helper, "brewing", recipes, BREWING);
    helper.succeed();
  }


  /* Stripping, tilling, flattening */

  /** Item abilities of the stripping, tilling and pathing modifiers */
  private static final Map<String, ItemAbility> ABILITIES = Map.of(
    "strip", ToolActionTransforms.AXE_STRIP, "scrape", ToolActionTransforms.AXE_SCRAPE, "wax_off", ToolActionTransforms.AXE_WAX_OFF,
    "till", ToolActionTransforms.HOE_TILL, "flatten", ToolActionTransforms.SHOVEL_FLATTEN);
  /** Modifier granting each ability: the default block behaviour only transforms when the held item can perform the ability */
  private static final Map<String, ModifierId> ABILITY_MODIFIERS = Map.of(
    "strip", ModifierIds.stripping, "scrape", ModifierIds.stripping, "wax_off", ModifierIds.stripping,
    "till", ModifierIds.tilling, "flatten", ModifierIds.pathing);
  /** Vanilla blocks recorded next to ours */
  private static final List<Block> VANILLA_SAMPLES = List.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.PODZOL,
    Blocks.MYCELIUM, Blocks.OAK_LOG, Blocks.OAK_WOOD);
  /**
   * Result of each item ability on the default state of every Tinkers and Mantle block and a few vanilla ones, as {@code block -> result},
   * with a tool carrying the modifier of the ability in hand (what the modifier's transform module asks: 26.3
   * {@link ToolActionTransforms#getTransformedState}, the block override, then the vanilla block transformer entries and the
   * {@code neoforge:transformables} data map). The block is placed at the position first, since the 26.3 transformers read the world.
   */
  private static final String TOOL_ACTIONS = """
    flatten: minecraft:coarse_dirt->minecraft:dirt_path minecraft:dirt->minecraft:dirt_path minecraft:grass_block->minecraft:dirt_path minecraft:mycelium->minecraft:dirt_path minecraft:podzol->minecraft:dirt_path minecraft:rooted_dirt->minecraft:dirt_path
    scrape: tconstruct:exposed_copper_platform->tconstruct:copper_platform tconstruct:oxidized_copper_platform->tconstruct:weathered_copper_platform tconstruct:weathered_copper_platform->tconstruct:exposed_copper_platform
    strip: minecraft:oak_log->minecraft:stripped_oak_log minecraft:oak_wood->minecraft:stripped_oak_wood tconstruct:bloodshroom_log->tconstruct:stripped_bloodshroom_log tconstruct:bloodshroom_wood->tconstruct:stripped_bloodshroom_wood tconstruct:enderbark_log->tconstruct:stripped_enderbark_log tconstruct:enderbark_wood->tconstruct:stripped_enderbark_wood tconstruct:greenheart_log->tconstruct:stripped_greenheart_log tconstruct:greenheart_wood->tconstruct:stripped_greenheart_wood tconstruct:skyroot_log->tconstruct:stripped_skyroot_log tconstruct:skyroot_wood->tconstruct:stripped_skyroot_wood
    till: minecraft:coarse_dirt->minecraft:dirt minecraft:dirt->minecraft:farmland minecraft:grass_block->minecraft:farmland minecraft:rooted_dirt->minecraft:dirt
    wax_off: tconstruct:waxed_copper_platform->tconstruct:copper_platform tconstruct:waxed_exposed_copper_platform->tconstruct:exposed_copper_platform tconstruct:waxed_oxidized_copper_platform->tconstruct:oxidized_copper_platform tconstruct:waxed_weathered_copper_platform->tconstruct:weathered_copper_platform
    """;

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void tool_action_results_parity(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
    List<Block> blocks = new ArrayList<>(VANILLA_SAMPLES);
    for (Map.Entry<net.minecraft.resources.ResourceKey<Block>, Block> entry : BuiltInRegistries.BLOCK.entrySet()) {
      if (NAMESPACES.contains(entry.getKey().identifier().getNamespace())) {
        blocks.add(entry.getValue());
      }
    }
    Map<String, Set<String>> results = new TreeMap<>();
    for (Map.Entry<String, ItemAbility> ability : new TreeMap<>(ABILITIES).entrySet()) {
      Player player = helper.makeMockPlayer(GameType.SURVIVAL);
      player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe(ABILITY_MODIFIERS.get(ability.getKey())));
      UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
      for (Block block : blocks) {
        BlockState state = block.defaultBlockState();
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockState result = ToolActionTransforms.getTransformedState(state, context, ability.getValue(), true);
        if (result != null) {
          results.computeIfAbsent(ability.getKey(), k -> new TreeSet<>()).add(BuiltInRegistries.BLOCK.getKey(block) + "->" + describe(result));
        }
      }
    }
    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    expectRecord(helper, "tool actions", results, TOOL_ACTIONS);
    helper.succeed();
  }

  /**
   * Vanilla axes strip, scrape and unwax the Tinkers blocks as on 26.2 (26.2 {@code AxeItem#useOn} asked {@code getToolModifiedState}). 26.3:
   * the real axe path, {@code minecraft:block_transformer} on the item and the {@code neoforge:transformables} data map entries Tinkers ships.
   * Expected: the Tinkers entries of the {@code strip}, {@code scrape} and {@code wax_off} lines of {@link #TOOL_ACTIONS}, compared by block:
   * the vanilla transform recomputes the result from its neighbours ({@code update_from_neighbors}, default true), and the block placed here
   * is the default state, not one updated by its neighbours (a platform turns into a platform with the connections of this spot).
   * A turned log and a waterlogged platform keep their axis and water ({@code minecraft:copy_properties} in the data map entries).
   */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void vanilla_axe_transforms_parity(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
    Set<String> expected = new TreeSet<>();
    TOOL_ACTIONS.lines().map(String::strip)
                .filter(line -> line.startsWith("strip:") || line.startsWith("scrape:") || line.startsWith("wax_off:"))
                .forEach(line -> {
                  for (String entry : line.substring(line.indexOf(':') + 1).strip().split(" ")) {
                    if (entry.startsWith(TConstruct.MOD_ID + ":")) {
                      expected.add(entry);
                    }
                  }
                });
    Set<String> measured = new TreeSet<>();
    Set<String> notCopied = new TreeSet<>();
    int turned = 0, waterlogged = 0;
    for (String entry : expected) {
      Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(entry.substring(0, entry.indexOf("->"))));
      // values that are not the default, so a transform that copies nothing shows
      BlockState placed = block.defaultBlockState().trySetValue(BlockStateProperties.AXIS, Direction.Axis.X).trySetValue(BlockStateProperties.WATERLOGGED, true);
      turned += placed.hasProperty(BlockStateProperties.AXIS) ? 1 : 0;
      waterlogged += placed.hasProperty(BlockStateProperties.WATERLOGGED) ? 1 : 0;
      level.setBlockAndUpdate(pos, placed);
      Player player = helper.makeMockPlayer(GameType.SURVIVAL);
      ItemStack axe = new ItemStack(Items.IRON_AXE);
      player.setItemInHand(InteractionHand.MAIN_HAND, axe);
      axe.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
      BlockState result = level.getBlockState(pos);
      measured.add(BuiltInRegistries.BLOCK.getKey(block) + "->" + BuiltInRegistries.BLOCK.getKey(result.getBlock()));
      if (!result.getOptionalValue(BlockStateProperties.AXIS).equals(placed.getOptionalValue(BlockStateProperties.AXIS))
          || !result.getOptionalValue(BlockStateProperties.WATERLOGGED).equals(placed.getOptionalValue(BlockStateProperties.WATERLOGGED))) {
        notCopied.add(placed + " -> " + result);
      }
    }
    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    helper.assertTrue(!expected.isEmpty() && measured.equals(expected), Component.literal("vanilla axe gave " + measured + ", expected " + expected));
    helper.assertTrue(turned > 0 && waterlogged > 0, Component.literal("control: no turned log (" + turned + ") or no waterlogged platform (" + waterlogged + ") was transformed"));
    helper.assertTrue(notCopied.isEmpty(), Component.literal("vanilla axe lost the axis or the water: " + notCopied));
    helper.succeed();
  }

  /** Block id of the state, with its properties when they differ from the default state */
  private static String describe(BlockState state) {
    String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    return state == state.getBlock().defaultBlockState() ? id : id + state.getValues().map(Object::toString).collect(Collectors.joining(",", "{", "}"));
  }

  /** Rock/wood/wood pickaxe with the modifier */
  private static ItemStack pickaxe(ModifierId modifier) {
    ToolStack tool = ToolStack.createTool(TinkerTools.pickaxe.get(), TinkerTools.pickaxe.get().getToolDefinition(),
      MaterialNBT.of(MaterialVariant.of(MaterialIds.rock, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.wood, "")));
    tool.addModifier(modifier, 1);
    return tool.createStack();
  }

  /** Uses the tool on top of the block placed at the relative position, returning the block afterwards */
  private static Block useOn(GameTestHelper helper, ItemStack tool, Block block, BlockPos relative) {
    ServerLevel level = helper.getLevel();
    BlockPos pos = helper.absolutePos(relative);
    level.setBlockAndUpdate(pos, block.defaultBlockState());
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    player.setItemInHand(InteractionHand.MAIN_HAND, tool);
    player.setPos(Vec3.atCenterOf(pos.above()));
    tool.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    return level.getBlockState(pos).getBlock();
  }

  /** The stripping, tilling and pathing modifiers transform blocks when a tool carrying them is used on one */
  @TinkerGameTest(template = "gametest/empty_9x9x9", timeoutTicks = 100)
  public static void transform_modifiers_parity(GameTestHelper helper) {
    Map<String, String> results = new TreeMap<>();
    results.put("stripping on oak_log", BuiltInRegistries.BLOCK.getKey(useOn(helper, pickaxe(ModifierIds.stripping), Blocks.OAK_LOG, new BlockPos(1, 1, 1))).toString());
    results.put("tilling on dirt", BuiltInRegistries.BLOCK.getKey(useOn(helper, pickaxe(ModifierIds.tilling), Blocks.DIRT, new BlockPos(4, 1, 4))).toString());
    results.put("pathing on grass_block", BuiltInRegistries.BLOCK.getKey(useOn(helper, pickaxe(ModifierIds.pathing), Blocks.GRASS_BLOCK, new BlockPos(7, 1, 7))).toString());
    Map<String, String> expected = Map.of(
      "stripping on oak_log", "minecraft:stripped_oak_log", "tilling on dirt", "minecraft:farmland", "pathing on grass_block", "minecraft:dirt_path");
    helper.assertTrue(results.equals(new TreeMap<>(expected)), Component.literal("transform modifiers gave " + results + ", expected " + new TreeMap<>(expected)));
    helper.succeed();
  }


  /** Uses the tool on the given face of the block at the absolute position, returning the block afterwards */
  private static BlockState useOnFace(GameTestHelper helper, ItemStack tool, BlockPos pos, Direction face) {
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    player.setItemInHand(InteractionHand.MAIN_HAND, tool);
    player.setPos(Vec3.atCenterOf(pos.relative(face)));
    tool.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false)));
    return helper.getLevel().getBlockState(pos);
  }

  /**
   * 26.2 parity of the pathing modifier (Phase 2C review, fix A): 26.2 made a path below a replaceable plant, breaking the plant; the vanilla 26.3
   * shovel transformer needs air above. Controls: a solid block above still prevents it, and a click on the bottom face does nothing (the module's
   * own ground rule, as on 26.2).
   */
  @TinkerGameTest(template = "gametest/empty_9x9x9", timeoutTicks = 100)
  public static void path_and_till_faces_parity(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    Map<String, String> results = new TreeMap<>();
    // below short grass, clicked on top
    BlockPos underPlant = helper.absolutePos(new BlockPos(1, 1, 1));
    level.setBlockAndUpdate(underPlant, Blocks.GRASS_BLOCK.defaultBlockState());
    level.setBlockAndUpdate(underPlant.above(), Blocks.SHORT_GRASS.defaultBlockState());
    results.put("grass_block under short_grass", describe(useOnFace(helper, pickaxe(ModifierIds.pathing), underPlant, Direction.UP))
                                                 + " / above " + describe(level.getBlockState(underPlant.above())));
    // clicked on the bottom face, air above
    BlockPos bottom = helper.absolutePos(new BlockPos(4, 3, 4));
    level.setBlockAndUpdate(bottom, Blocks.DIRT.defaultBlockState());
    results.put("dirt clicked from below", describe(useOnFace(helper, pickaxe(ModifierIds.pathing), bottom, Direction.DOWN)));
    // tilling has no ground rule in its module: 26.2 tilled from below when air was above, the vanilla 26.3 hoe entry forbids the bottom face
    BlockPos tillBottom = helper.absolutePos(new BlockPos(1, 3, 7));
    level.setBlockAndUpdate(tillBottom, Blocks.DIRT.defaultBlockState());
    results.put("dirt tilled from below", describe(useOnFace(helper, pickaxe(ModifierIds.tilling), tillBottom, Direction.DOWN)));
    // control: a solid block above
    BlockPos covered = helper.absolutePos(new BlockPos(7, 1, 7));
    level.setBlockAndUpdate(covered, Blocks.GRASS_BLOCK.defaultBlockState());
    level.setBlockAndUpdate(covered.above(), Blocks.STONE.defaultBlockState());
    results.put("grass_block under stone", describe(useOnFace(helper, pickaxe(ModifierIds.pathing), covered, Direction.UP)));
    Map<String, String> expected = new TreeMap<>(Map.of(
      "grass_block under short_grass", "minecraft:dirt_path / above minecraft:air",
      "dirt clicked from below", "minecraft:dirt",
      "dirt tilled from below", "minecraft:farmland",
      "grass_block under stone", "minecraft:grass_block"));
    helper.assertTrue(results.equals(expected), Component.literal("pathing gave " + results + ", expected " + expected));
    helper.succeed();
  }

  /** 26.2 parity of the tilling modifier on rooted dirt (Phase 2C review, fix B): it turns into dirt and drops hanging roots, as 26.2 did */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void tilling_rooted_dirt_drops_roots(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
    level.setBlockAndUpdate(pos, Blocks.ROOTED_DIRT.defaultBlockState());
    BlockState after = useOnFace(helper, pickaxe(ModifierIds.tilling), pos, Direction.UP);
    int roots = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                     .filter(item -> item.getItem().is(Items.HANGING_ROOTS)).mapToInt(item -> item.getItem().getCount()).sum();
    helper.assertTrue(after.is(Blocks.DIRT) && roots == 1, Component.literal("tilling rooted dirt gave " + describe(after) + " and " + roots + " hanging roots"));
    helper.succeed();
  }


  /* Spawns */

  /**
   * Tinkers monster spawns over all biomes (entry -> number of biomes) and the spawn overrides of the Tinkers structures. 26.3 adds the vanilla
   * {@code minecraft:dappled_forest} to {@code #minecraft:is_overworld} (56 biomes, 55 on 26.2), so sky slimes and terracubes spawn in one
   * biome more than on 26.2; the entries themselves are unchanged.
   */
  private static final String SPAWNS = """
    biome count monster tconstruct:ender_slime 10 2-4: 5
    biome count monster tconstruct:sky_slime 100 2-4: 56
    biome count monster tconstruct:terracube 10 2-4: 54
    biome minecraft:deep_dark: monster tconstruct:sky_slime 100 2-4
    biome minecraft:end_highlands: monster tconstruct:ender_slime 10 2-4
    biome minecraft:mushroom_fields: monster tconstruct:sky_slime 100 2-4
    biome minecraft:plains: monster tconstruct:sky_slime 100 2-4 monster tconstruct:terracube 10 2-4
    biome minecraft:the_end: monster tconstruct:ender_slime 10 2-4
    structure tconstruct:blood_island: monster full minecraft:magma_cube 1 4-6
    structure tconstruct:clay_island: monster full tconstruct:terracube 1 2-4
    structure tconstruct:earth_slime_island: monster full minecraft:slime 1 4-4
    structure tconstruct:end_slime_island: monster full tconstruct:ender_slime 1 4-4
    structure tconstruct:ocean_skyslime_island: monster full tconstruct:sky_slime 1 3-4
    structure tconstruct:sky_slime_island: monster full tconstruct:sky_slime 1 3-4
    """;

  /** Spawn entry as {@code entity weight min-max} */
  private static String describe(Weighted<SpawnerData> spawn) {
    // 26.3: the count is an IntProvider (UniformInt from the old min and max)
    return BuiltInRegistries.ENTITY_TYPE.getKey(spawn.value().type()) + " " + spawn.weight() + " " + spawn.value().count().minInclusive() + "-" + spawn.value().count().maxInclusive();
  }

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void slime_spawns_parity(GameTestHelper helper) {
    Registry<Biome> biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
    Map<String, Set<String>> record = new TreeMap<>();
    Map<String, Integer> biomeCounts = new TreeMap<>();
    for (Holder.Reference<Biome> biome : biomes.listElements().toList()) {
      // 26.3: the biome's spawns are the natural_mob_spawns environment attribute, after the biome modifiers
      MobSpawnSettings settings = biome.value().getModifiedEnvironmentAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
      for (MobCategory category : MobCategory.values()) {
        for (Weighted<SpawnerData> spawn : settings.getMobsToSpawn(category).unwrap()) {
          if (TConstruct.MOD_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(spawn.value().type()).getNamespace())) {
            biomeCounts.merge(category.getName() + " " + describe(spawn), 1, Integer::sum);
            // sample biomes, named
            Identifier id = biome.key().identifier();
            if (Set.of("plains", "mushroom_fields", "deep_dark", "the_end", "end_highlands", "nether_wastes").contains(id.getPath())) {
              record.computeIfAbsent("biome " + id, k -> new TreeSet<>()).add(category.getName() + " " + describe(spawn));
            }
          }
        }
      }
    }
    biomeCounts.forEach((spawn, count) -> record.computeIfAbsent("biome count " + spawn, k -> new TreeSet<>()).add(String.valueOf(count)));
    Registry<Structure> structures = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE);
    for (Holder.Reference<Structure> structure : structures.listElements().toList()) {
      if (TConstruct.MOD_ID.equals(structure.key().identifier().getNamespace())) {
        for (Map.Entry<MobCategory, StructureSpawnOverride> override : structure.value().spawnOverrides().entrySet()) {
          for (Weighted<SpawnerData> spawn : override.getValue().spawns().unwrap()) {
            record.computeIfAbsent("structure " + structure.key().identifier(), k -> new TreeSet<>())
                  .add(override.getKey().getName() + " " + override.getValue().boundingBox().getSerializedName() + " " + describe(spawn));
          }
        }
      }
    }
    expectRecord(helper, "spawns", record, SPAWNS);
    helper.succeed();
  }
}
