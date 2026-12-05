package slimeknights.tconstruct.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import slimeknights.mantle.Mantle;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.world.TinkerWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Parity records of the gameplay hooks MC 26.3 turns into data (M9 plan R1 guard S11, decision D-HOOKS): furnace fuel ({@code FuelValues},
 * {@code IItemExtension#getBurnTime}, {@code FurnaceFuelBurnTimeEvent} become the {@code cooking_fuel} component), brewing
 * ({@code PotionBrewing} and {@code RegisterBrewingRecipesEvent} become recipes), composting ({@code ComposterBlock#add} becomes the
 * {@code compostable} component), stripping/tilling/flattening ({@code AxeItem} / {@code HoeItem} / {@code ShovelItem} become block
 * transformers) and mob spawns ({@code MobSpawnSettings} becomes an environment attribute). Each test records the 26.2 values as a sorted
 * string, so the port can prove parity value by value and any difference shows up with numbers. The values were measured on 26.2 (Tinkers
 * 3.18.4) by this suite.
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

  /** Burn time of every Tinkers and Mantle item (burnable wood items, fluid buckets through the event, tag based vanilla fuels), by time */
  private static final String FUEL = """
    000100: tconstruct:earth_slime_sapling tconstruct:ender_slime_sapling tconstruct:sky_slime_sapling
    000200: tconstruct:bloodshroom_sign tconstruct:enderbark_sign tconstruct:greenheart_sign tconstruct:skyroot_sign
    000800: tconstruct:bloodshroom_hanging_sign tconstruct:enderbark_hanging_sign tconstruct:greenheart_hanging_sign tconstruct:skyroot_hanging_sign
    030000: tconstruct:blazing_blood_bucket
    """;

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void fuel_burn_times_parity(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    Map<String, Integer> times = new TreeMap<>();
    List<String> problems = new ArrayList<>();
    ourItems().forEach((id, item) -> {
      ItemStack stack = new ItemStack(item);
      int smelting = stack.getBurnTime(RecipeType.SMELTING, level.fuelValues());
      int heater = stack.getBurnTime(TinkerRecipeTypes.FUEL.get(), level.fuelValues());
      if (smelting != heater) {
        problems.add(id + " burns " + smelting + " in a furnace but " + heater + " in a heater");
      }
      if (smelting > 0) {
        times.put(id, smelting);
      }
    });
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    expectRecord(helper, "fuel", group(times, time -> String.format("%06d", time)), FUEL);
    helper.succeed();
  }


  /* Composting */

  /**
   * Compost chance of every Tinkers and Mantle item, by chance: {@code effective} is what the composter uses ({@code ComposterBlock#getValue},
   * which NeoForge 26.2 reads from the {@code neoforge:compostables} data map only), {@code registered} what Tinkers puts in the deprecated
   * {@code ComposterBlock.COMPOSTABLES} map in common setup. On 26.2 nothing of ours is effectively compostable (Tinkers ships no data map
   * entry): a pre-existing bug, recorded as found so the port decides the 26.3 values from the registered ones on purpose.
   */
  private static final String COMPOST = """
    registered 0.35: tconstruct:blood_slime_grass_seeds tconstruct:blood_slime_sapling tconstruct:blood_slime_tall_grass tconstruct:earth_slime_grass_seeds tconstruct:earth_slime_leaves tconstruct:earth_slime_sapling tconstruct:earth_slime_tall_grass tconstruct:ender_slime_grass_seeds tconstruct:ender_slime_leaves tconstruct:ender_slime_sapling tconstruct:ender_slime_tall_grass tconstruct:ichor_slime_grass_seeds tconstruct:ichor_slime_sapling tconstruct:ichor_slime_tall_grass tconstruct:sky_slime_grass_seeds tconstruct:sky_slime_leaves tconstruct:sky_slime_sapling tconstruct:sky_slime_tall_grass
    registered 0.40: tconstruct:enderbark_roots
    registered 0.50: tconstruct:ender_slime_vine tconstruct:sky_slime_vine
    registered 0.65: tconstruct:blood_slime_fern tconstruct:earth_slime_fern tconstruct:ender_slime_fern tconstruct:ichor_slime_fern tconstruct:sky_slime_fern
    registered 0.85: tconstruct:blood_slime_leaves tconstruct:ichor_slime_leaves
    registered 1.00: tconstruct:blood_cake tconstruct:earth_cake tconstruct:ender_cake tconstruct:ichor_cake tconstruct:magma_cake tconstruct:sky_cake
    """;

  @SuppressWarnings("deprecation")
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void compost_chances_parity(GameTestHelper helper) {
    Map<String, Float> effective = new TreeMap<>();
    Map<String, Float> registered = new TreeMap<>();
    ourItems().forEach((id, item) -> {
      float chance = ComposterBlock.getValue(new ItemStack(item));
      if (chance > 0) {
        effective.put(id, chance);
      }
      float legacy = ComposterBlock.COMPOSTABLES.getFloat(item);
      if (legacy > 0) {
        registered.put(id, legacy);
      }
    });
    Map<String, Set<String>> record = new TreeMap<>();
    group(effective, chance -> String.format(java.util.Locale.ROOT, "%.2f", chance)).forEach((chance, ids) -> record.put("effective " + chance, ids));
    group(registered, chance -> String.format(java.util.Locale.ROOT, "%.2f", chance)).forEach((chance, ids) -> record.put("registered " + chance, ids));
    expectRecord(helper, "compost", record, COMPOST);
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
    PotionBrewing brewing = helper.getLevel().potionBrewing();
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
        if (brewing.hasMix(source, reagent)) {
          ItemStack output = brewing.mix(reagent, source);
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
    "strip", ItemAbilities.AXE_STRIP, "scrape", ItemAbilities.AXE_SCRAPE, "wax_off", ItemAbilities.AXE_WAX_OFF,
    "till", ItemAbilities.HOE_TILL, "flatten", ItemAbilities.SHOVEL_FLATTEN);
  /** Modifier granting each ability: the default block behaviour only transforms when the held item can perform the ability */
  private static final Map<String, ModifierId> ABILITY_MODIFIERS = Map.of(
    "strip", ModifierIds.stripping, "scrape", ModifierIds.stripping, "wax_off", ModifierIds.stripping,
    "till", ModifierIds.tilling, "flatten", ModifierIds.pathing);
  /** Vanilla blocks recorded next to ours */
  private static final List<Block> VANILLA_SAMPLES = List.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.PODZOL,
    Blocks.MYCELIUM, Blocks.OAK_LOG, Blocks.OAK_WOOD);
  /**
   * Result of each item ability on the default state of every Tinkers and Mantle block and a few vanilla ones, as {@code block -> result},
   * with a tool carrying the modifier of the ability in hand (what the modifier's transform module asks the block)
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
        BlockState result = state.getToolModifiedState(context, ability.getValue(), true);
        if (result != null) {
          results.computeIfAbsent(ability.getKey(), k -> new TreeSet<>()).add(BuiltInRegistries.BLOCK.getKey(block) + "->" + describe(result));
        }
      }
    }
    expectRecord(helper, "tool actions", results, TOOL_ACTIONS);
    helper.succeed();
  }

  /** Block id of the state, with its properties when they differ from the default state */
  private static String describe(BlockState state) {
    String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    return state == state.getBlock().defaultBlockState() ? id : id + state.getValues().toString();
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


  /* Spawns */

  /** Tinkers monster spawns over all biomes (entry -> number of biomes) and the spawn overrides of the Tinkers structures */
  private static final String SPAWNS = """
    biome count monster tconstruct:ender_slime 10 2-4: 5
    biome count monster tconstruct:sky_slime 100 2-4: 55
    biome count monster tconstruct:terracube 10 2-4: 53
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
    return BuiltInRegistries.ENTITY_TYPE.getKey(spawn.value().type()) + " " + spawn.weight() + " " + spawn.value().minCount() + "-" + spawn.value().maxCount();
  }

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void slime_spawns_parity(GameTestHelper helper) {
    Registry<Biome> biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
    Map<String, Set<String>> record = new TreeMap<>();
    Map<String, Integer> biomeCounts = new TreeMap<>();
    for (Holder.Reference<Biome> biome : biomes.listElements().toList()) {
      for (MobCategory category : MobCategory.values()) {
        for (Weighted<SpawnerData> spawn : biome.value().getMobSettings().getMobs(category).unwrap()) {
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
