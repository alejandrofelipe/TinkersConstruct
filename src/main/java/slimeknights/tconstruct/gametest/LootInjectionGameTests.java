package slimeknights.tconstruct.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.Commands;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.SimpleReloadInstance;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntries;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.loot.LootTableInjector;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Mantle's loot table injections ({@code data/<namespace>/mantle/loot_injectors}) reach the loaded loot tables: on the first load of a world, after
 * {@code /reload}, and with the datapacks of that load. The injector used to have data only after the loot tables were loaded, and {@code main} did not
 * match the first pool of a table with several pools, so most Tinkers loot was missing from vanilla chests without any error.
 */
public class LootInjectionGameTests {
  private static final FileToIdConverter INJECTORS = FileToIdConverter.json(LootTableInjector.FOLDER);
  /** Injection file of a mod that is not in the dev environment: its condition must fail */
  private static final String TWILIGHT_FILE = "labyrinth_room";

  /**
   * For each Tinkers injection file and pool name, a vanilla item of the pool the entries are meant for. This is the pool as the game rolls it, so it
   * does not depend on how the injector resolves the names.
   */
  private static final Map<String, String> NEIGHBORS = Map.ofEntries(
    Map.entry("abandoned_mineshaft main", "minecraft:iron_pickaxe"),
    Map.entry("bastion_other pool1", "minecraft:iron_sword"),
    Map.entry("bastion_treasure main", "minecraft:diamond_sword"),
    Map.entry("buried_treasure pool3", "minecraft:leather_chestplate"),
    Map.entry("fishing_treasure main", "minecraft:nautilus_shell"),
    Map.entry("hero_of_the_armorer main", "minecraft:chainmail_helmet"),
    Map.entry("hero_of_the_fletcher main", "minecraft:tipped_arrow"),
    Map.entry("hero_of_the_weaponsmith main", "minecraft:iron_axe"),
    Map.entry("igloo_chest main", "minecraft:stone_axe"),
    Map.entry("nether_bridge main", "minecraft:flint_and_steel"),
    Map.entry("piglin_bartering main", "minecraft:iron_boots"),
    Map.entry("pillager_outpost main", "minecraft:crossbow"),
    Map.entry("ruined_portal main", "minecraft:flint_and_steel"),
    Map.entry("shipwreck_treasure main", "minecraft:emerald"),
    Map.entry("simple_dungeon main", "minecraft:name_tag"),
    Map.entry("slimy_foliage_bastion main", "minecraft:lodestone"),
    Map.entry("slimy_foliage_dungeon main", "minecraft:name_tag"),
    Map.entry("slimy_foliage_dungeon pool1", "minecraft:wheat"),
    Map.entry("slimy_foliage_end_city main", "minecraft:beetroot_seeds"),
    Map.entry("slimy_foliage_nether_fortress main", "minecraft:nether_wart"),
    Map.entry("spawn_bonus_chest main", "minecraft:wooden_axe"),
    Map.entry("spawn_bonus_chest pool1", "minecraft:wooden_pickaxe"),
    Map.entry("woodland_mansion main", "minecraft:diamond_hoe"));

  /** Every Tinkers injection is once in its table, in the pool it is meant for, after nothing but the server start */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 200)
  public static void loot_injections_present_on_first_load(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    checkTinkersInjections(helper, server, server.reloadableRegistries().lookup());
    helper.succeed();
  }

  /** Every injected entry rolls an item a player can use: tools have all their materials and no entry gives an empty stack */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 200)
  public static void loot_injections_roll_usable_items(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    DynamicOps<JsonElement> ops = server.reloadableRegistries().lookup().createSerializationContext(JsonOps.INSTANCE);
    LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO)).create(LootContextParamSets.CHEST);
    LootContext context = new LootContext.Builder(params).create(Optional.empty());
    List<String> problems = new ArrayList<>();
    Set<String> rolled = new TreeSet<>();
    INJECTORS.listMatchingResources(server.getResourceManager()).forEach((file, resource) -> {
      if (!TConstruct.MOD_ID.equals(file.getNamespace()) || INJECTORS.fileToId(file).getPath().equals(TWILIGHT_FILE)) {
        return;
      }
      for (JsonElement pool : read(resource).getAsJsonArray("pools")) {
        for (JsonElement entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
          List<ItemStack> stacks = new ArrayList<>();
          LootPoolEntries.CODEC.parse(ops, entry).getOrThrow().expand(context, expanded -> expanded.createItemStack(stacks::add, context));
          boolean usable = !stacks.isEmpty();
          for (ItemStack stack : stacks) {
            usable &= !stack.isEmpty();
            if (stack.getItem() instanceof IModifiable modifiable && modifiable.getToolDefinition().hasMaterials()) {
              ToolStack tool = ToolStack.from(stack);
              int parts = ToolMaterialHook.stats(tool.getDefinition()).size();
              usable &= parts > 0 && tool.getMaterials().size() == parts && !tool.isBroken() && tool.getStats().get(ToolStats.DURABILITY) > 0
                        && tool.getMaterials().getList().stream().noneMatch(material -> IMaterial.UNKNOWN_ID.equals(material.getId()));
            }
            rolled.add(stack.toString());
          }
          if (!usable) {
            problems.add(file + " " + name(entry) + " gives " + stacks.stream().map(stack -> stack + " " + stack.getComponentsPatch()).toList());
          }
        }
      }
    });
    helper.assertTrue(problems.isEmpty() && rolled.size() > 10, Component.literal(rolled.size() + " items, unusable: " + String.join("; ", problems)));
    TConstruct.LOG.info("Loot injections roll {}", rolled);
    helper.succeed();
  }

  /** Loading the same datapacks again, as {@code /reload} does, gives every loot table of the game the same pools and entries: none lost, none twice */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 200)
  public static void loot_injections_survive_reload(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    Map<Identifier, JsonElement> before = tables(server.reloadableRegistries().lookup());
    for (int i = 1; i <= 2; i++) {
      HolderLookup.Provider reloaded = load(server, null);
      checkTinkersInjections(helper, server, reloaded);
      Map<Identifier, JsonElement> after = tables(reloaded);
      helper.assertTrue(before.size() > 1000 && before.keySet().equals(after.keySet()), Component.literal("loot tables " + before.size() + " before the reload, " + after.size() + " after"));
      Set<Identifier> changed = before.keySet().stream().filter(id -> !before.get(id).equals(after.get(id))).collect(Collectors.toCollection(TreeSet::new));
      helper.assertTrue(changed.isEmpty(), Component.literal("loot tables changed by reload " + i + ": " + changed));
    }
    helper.succeed();
  }

  /**
   * A load with one more datapack uses that pack's injections: overrides, removals through an empty file, two files for one pool, and the conditions.
   * The tag of the passing tag condition only exists in that pack, so its contents must come from the load in progress, as on a world's first load.
   */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 200)
  public static void loot_injections_read_the_loading_datapacks(GameTestHelper helper) {
    MinecraftServer server = helper.getLevel().getServer();
    HolderLookup.Provider first = server.reloadableRegistries().lookup();
    TagKey<?> packTag = ItemTags.create(Identifier.parse("loot_injection_test:filled"));
    helper.assertTrue(server.registryAccess().lookupOrThrow(Registries.ITEM).listTagIds().noneMatch(packTag::equals), Component.literal("control: " + packTag + " is already on the server"));

    String igloo = "minecraft:chests/igloo_chest";
    String portal = "minecraft:chests/ruined_portal";
    String tagFilled = "{'type': 'neoforge:not', 'value': {'type': 'neoforge:tag_empty', 'registry': 'minecraft:item', 'tag': '%s'}}";
    String slimyConfig = "{'type': 'tconstruct:config', 'prop': 'slimy_loot_chests'}";
    Map<Identifier, String> files = new TreeMap<>();
    files.put(Identifier.parse("loot_injection_test:tags/item/filled.json"), "{'values': ['minecraft:stick']}");
    // override a Tinkers file, and remove another one
    files.put(injector("tconstruct:abandoned_mineshaft"), injection("minecraft:chests/abandoned_mineshaft", "main", item("bedrock"), null));
    files.put(injector("tconstruct:igloo_chest"), "{}");
    // two files for the same pool, and one more pool
    files.put(injector("loot_injection_test:merge_a"), injection(portal, "main", item("barrier"), null));
    files.put(injector("loot_injection_test:merge_b"), injection(portal, "main", item("light"), null));
    files.put(injector("loot_injection_test:merge_c"), injection(portal, "pool1", item("structure_void"), null));
    // passing conditions
    files.put(injector("loot_injection_test:mod_present"), injection(igloo, "main", item("command_block"), "{'type': 'neoforge:mod_loaded', 'modid': 'tconstruct'}"));
    files.put(injector("loot_injection_test:tag_present"), injection(igloo, "main", item("chain_command_block"), tagFilled.formatted("loot_injection_test:filled")));
    files.put(injector("loot_injection_test:mantle_tag_present"), injection(igloo, "main", item("repeating_command_block"), "{'type': 'mantle:tag_filled', 'registry': 'minecraft:item', 'tag': 'loot_injection_test:filled'}"));
    files.put(injector("loot_injection_test:config_on"), injection(igloo, "main", item("structure_block"), slimyConfig));
    // failing conditions
    files.put(injector("loot_injection_test:mod_missing"), injection(igloo, "main", item("dragon_egg"), "{'type': 'neoforge:mod_loaded', 'modid': 'not_a_mod'}"));
    files.put(injector("loot_injection_test:tag_missing"), injection(igloo, "main", item("jigsaw"), tagFilled.formatted("loot_injection_test:missing")));
    files.put(injector("loot_injection_test:mantle_tag_missing"), injection(igloo, "main", item("end_portal_frame"), "{'type': 'mantle:tag_filled', 'registry': 'minecraft:item', 'tag': 'loot_injection_test:missing'}"));
    files.put(injector("loot_injection_test:config_off"), injection(igloo, "main", item("spawner"), "{'type': 'neoforge:not', 'value': " + slimyConfig + "}"));
    // entries naming datapack registry values: a loot table and an enchantment
    files.put(injector("loot_injection_test:registries"), injection(igloo, "pool1",
      "{'type': 'minecraft:loot_table', 'value': 'minecraft:gameplay/fishing/junk'}, {'type': 'minecraft:item', 'name': 'minecraft:trident', 'functions': [{'function': 'minecraft:set_enchantments', 'enchantments': {'minecraft:impaling': 3}}]}", null));
    // a table no datapack has must not stop the others
    files.put(injector("loot_injection_test:missing_table"), injection("loot_injection_test:missing", "main", item("bedrock"), null));

    HolderLookup.Provider loaded = load(server, new TestPack(files));
    String mineshaft = "minecraft:chests/abandoned_mineshaft";
    List<String> problems = new ArrayList<>();
    expectAdded(problems, first, loaded, mineshaft, 0, Set.of("bedrock"), Set.of("tconstruct:war_pick"));
    expectAdded(problems, first, loaded, portal, 0, Set.of("barrier", "light"), Set.of());
    expectAdded(problems, first, loaded, portal, 1, Set.of("structure_void"), Set.of());
    expectAdded(problems, first, loaded, igloo, 0, Set.of("command_block", "chain_command_block", "repeating_command_block", "structure_block"), Set.of("tconstruct:melting_pan"));
    expectAdded(problems, first, loaded, igloo, 1, Set.of("gameplay/fishing/junk", "trident"), Set.of());
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    helper.succeed();
  }


  /* Shared checks */

  /** Checks every injection file of the tconstruct namespace against the loot tables, failing on a missing, repeated or misplaced entry */
  private static void checkTinkersInjections(GameTestHelper helper, MinecraftServer server, HolderLookup.Provider registries) {
    DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
    List<String> problems = new ArrayList<>();
    Set<String> checked = new TreeSet<>();
    int entries = 0;
    for (Map.Entry<Identifier, Resource> file : INJECTORS.listMatchingResources(server.getResourceManager()).entrySet()) {
      Identifier id = INJECTORS.fileToId(file.getKey());
      if (!TConstruct.MOD_ID.equals(id.getNamespace())) {
        continue;
      }
      if (id.getPath().equals(TWILIGHT_FILE)) {
        helper.assertFalse(ModList.get().isLoaded("twilightforest"), Component.literal("Twilight Forest is loaded: check " + id + " like the others"));
        continue;
      }
      JsonObject json = read(file.getValue());
      JsonArray tablePools = pools(registries, json.get("name").getAsString());
      for (JsonElement injected : json.getAsJsonArray("pools")) {
        String key = id.getPath() + " " + injected.getAsJsonObject().get("name").getAsString();
        String neighbor = NEIGHBORS.get(key);
        if (neighbor == null) {
          problems.add(key + " is not in NEIGHBORS, add it");
          continue;
        }
        checked.add(key);
        for (JsonElement entry : injected.getAsJsonObject().getAsJsonArray("entries")) {
          entries++;
          // decode and encode, so defaults and number types match the encoded table
          JsonElement expected = LootPoolEntries.CODEC.encodeStart(ops, LootPoolEntries.CODEC.parse(ops, entry).getOrThrow()).getOrThrow();
          List<JsonArray> found = new ArrayList<>();
          for (JsonElement pool : tablePools) {
            JsonArray poolEntries = pool.getAsJsonObject().getAsJsonArray("entries");
            poolEntries.forEach(poolEntry -> {
              if (poolEntry.equals(expected)) {
                found.add(poolEntries);
              }
            });
          }
          if (found.size() != 1) {
            problems.add(key + ": " + name(expected) + " is " + found.size() + " times in " + json.get("name"));
          } else if (!names(found.getFirst()).contains(neighbor)) {
            problems.add(key + ": " + name(expected) + " is in the pool " + names(found.getFirst()) + ", not with " + neighbor);
          }
        }
      }
    }
    Set<String> unchecked = new TreeSet<>(NEIGHBORS.keySet());
    unchecked.removeAll(checked);
    if (!unchecked.isEmpty()) {
      problems.add("no injection file for " + unchecked);
    }
    helper.assertTrue(problems.isEmpty(), Component.literal(problems.size() + " of " + entries + " loot injections wrong: " + String.join("; ", problems)));
    TConstruct.LOG.info("Loot injections: {} entries in {} pools are where they belong", entries, checked.size());
  }

  /** Checks that a pool differs from the first load by exactly the given entries */
  private static void expectAdded(List<String> problems, HolderLookup.Provider first, HolderLookup.Provider loaded, String table, int pool, Set<String> added, Set<String> removed) {
    List<String> expected = names(pools(first, table).get(pool).getAsJsonObject().getAsJsonArray("entries"));
    expected.removeAll(removed);
    added.forEach(name -> expected.add(Identifier.parse(name).toString()));
    List<String> actual = names(pools(loaded, table).get(pool).getAsJsonObject().getAsJsonArray("entries"));
    if (!expected.stream().sorted().toList().equals(actual.stream().sorted().toList())) {
      problems.add(table + " pool " + pool + " has " + actual + ", expected " + expected);
    }
  }

  /** Encoded pools of the loot table */
  private static JsonArray pools(HolderLookup.Provider registries, String table) {
    LootTable loaded = registries.lookupOrThrow(Registries.LOOT_TABLE).getOrThrow(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(table))).value();
    return LootTable.DIRECT_CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), loaded).getOrThrow().getAsJsonObject().getAsJsonArray("pools");
  }

  /** Every loot table, encoded */
  private static Map<Identifier, JsonElement> tables(HolderLookup.Provider registries) {
    DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
    return registries.lookupOrThrow(Registries.LOOT_TABLE).listElements().collect(Collectors.toMap(holder -> holder.key().identifier(), holder -> LootTable.DIRECT_CODEC.encodeStart(ops, holder.value()).getOrThrow()));
  }

  private static List<String> names(JsonArray entries) {
    List<String> names = new ArrayList<>();
    entries.forEach(entry -> names.add(name(entry)));
    return names;
  }

  /** Item or table of an encoded entry, else its type */
  private static String name(JsonElement entry) {
    JsonObject json = entry.getAsJsonObject();
    return Stream.of("name", "value", "type").filter(json::has).findFirst().map(key -> json.get(key).getAsString()).orElseThrow();
  }

  private static JsonObject read(Resource resource) {
    try (Reader reader = resource.openAsReader()) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }


  /* Loading */

  /**
   * Loads the loot tables of the server's datapacks, plus the given one on top, in the order of {@link ReloadableServerResources#loadResources} (used by
   * the first load and by {@code /reload}): the registries, then the listeners of {@link AddServerReloadListenersEvent}. Only Mantle's injector runs. The
   * others fill static managers, and a second load of those in the middle of the suite would hide from the other tests what only breaks on a first load.
   */
  private static HolderLookup.Provider load(MinecraftServer server, @Nullable PackResources extra) {
    List<PackResources> packs = Stream.concat(server.getPackRepository().getSelectedPacks().stream().map(Pack::open), Stream.ofNullable(extra)).toList();
    try (CloseableResourceManager resources = new MultiPackResourceManager(PackType.SERVER_DATA, packs)) {
      List<Registry.PendingTags<?>> tags = TagLoader.loadTagsForExistingRegistries(resources, server.registries().compositeAccess());
      ReloadableServerRegistries.LoadResult registries = ReloadableServerRegistries.reload(server.registries(), tags, resources, Util.backgroundExecutor()).join();
      AddServerReloadListenersEvent event = NeoForge.EVENT_BUS.post(new AddServerReloadListenersEvent(serverResources(server, registries, tags), registries.layers().compositeAccess(), new IdentityHashMap<>()));
      PreparableReloadListener injector = Objects.requireNonNull(event.getRegistry().get(Mantle.getResource("loot_table_injector")), "the injector is not registered");
      SimpleReloadInstance.create(resources, List.of(injector), Util.backgroundExecutor(), Runnable::run, CompletableFuture.completedFuture(Unit.INSTANCE), false).done().join();
      return event.getServerResources().fullRegistries().lookup();
    }
  }

  /** The constructor is private and {@link ReloadableServerResources#loadResources} runs every listener */
  private static ReloadableServerResources serverResources(MinecraftServer server, ReloadableServerRegistries.LoadResult registries, List<Registry.PendingTags<?>> tags) {
    try {
      Constructor<ReloadableServerResources> constructor = ReloadableServerResources.class.getDeclaredConstructor(
        LayeredRegistryAccess.class, HolderLookup.Provider.class, FeatureFlagSet.class, Commands.CommandSelection.class, List.class, PermissionSet.class, List.class);
      constructor.setAccessible(true);
      return constructor.newInstance(registries.layers(), registries.lookupWithUpdatedTags(), server.getWorldData().enabledFeatures(), Commands.CommandSelection.DEDICATED, tags, LevelBasedPermissionSet.OWNER, List.of());
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private static Identifier injector(String id) {
    return INJECTORS.idToFile(Identifier.parse(id));
  }

  private static String item(String name) {
    return "{'type': 'minecraft:item', 'name': 'minecraft:" + name + "'}";
  }

  private static String injection(String table, String pool, String entries, @Nullable String condition) {
    return "{" + (condition == null ? "" : "'neoforge:conditions': [" + condition + "], ") + "'name': '" + table + "', 'pools': [{'name': '" + pool + "', 'entries': [" + entries + "]}]}";
  }

  /** Datapack held in memory; the files use single quotes for readability */
  private record TestPack(Map<Identifier, String> files) implements PackResources {
    private static final PackLocationInfo LOCATION = new PackLocationInfo("loot_injection_test", Component.literal("loot_injection_test"), PackSource.BUILT_IN, Optional.empty());

    private static IoSupplier<InputStream> open(String content) {
      return () -> new ByteArrayInputStream(content.replace('\'', '"').getBytes(StandardCharsets.UTF_8));
    }

    @Override
    @Nullable
    public IoSupplier<InputStream> getResource(PackType type, Identifier location) {
      String content = files.get(location);
      return content == null ? null : open(content);
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
      files.forEach((id, content) -> {
        if (id.getNamespace().equals(namespace) && id.getPath().startsWith(directory + "/")) {
          output.accept(id, open(content));
        }
      });
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
      return files.keySet().stream().map(Identifier::getNamespace).collect(Collectors.toSet());
    }

    @Override
    public PackLocationInfo location() {
      return LOCATION;
    }

    @Override
    @Nullable
    public IoSupplier<InputStream> getRootResource(String... path) {
      return null;
    }

    @Override
    @Nullable
    public <T> T getMetadataSection(MetadataSectionType<T> type) {
      return null;
    }

    @Override
    public void close() {}
  }
}
