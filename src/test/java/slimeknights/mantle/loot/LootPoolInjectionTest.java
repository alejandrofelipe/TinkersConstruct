package slimeknights.mantle.loot;

import com.google.gson.JsonParser;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import org.junit.jupiter.api.Test;
import slimeknights.mantle.data.loadable.RegistryJsonOps;
import slimeknights.mantle.loot.LootTableInjection.LootPoolInjection;
import slimeknights.mantle.util.typed.TypedMap;
import slimeknights.tconstruct.test.BaseMcTest;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Which pool of a loot table an injection's pool name means */
class LootPoolInjectionTest extends BaseMcTest {
  /** Parses a table with one empty pool for each name, an empty string for an unnamed pool, so NeoForge names it as it does for the game's tables */
  private static LootTable table(String... names) {
    String pools = Stream.of(names).map(name -> "{\"rolls\": 1, \"entries\": []" + (name.isEmpty() ? "" : ", \"name\": \"" + name + "\"") + "}").collect(Collectors.joining(","));
    return LootTable.DIRECT_CODEC.parse(RegistryJsonOps.get(TypedMap.EMPTY), JsonParser.parseString("{\"pools\": [" + pools + "]}")).getOrThrow();
  }

  /** Injects one entry and checks that only the expected pool got it; null for no pool */
  private static void assertInjected(LootTable table, String name, String expected, String... others) {
    LootPoolEntryContainer entry = EmptyLootItem.emptyItem().build();
    new LootPoolInjection(name, List.of(entry)).inject(table);
    if (expected != null) {
      assertThat(table.getPool(expected)).isNotNull().extracting(pool -> pool.entries).isEqualTo(List.of(entry));
    }
    for (String other : others) {
      assertThat(table.getPool(other)).isNotNull().extracting((LootPool pool) -> pool.entries).isEqualTo(List.of());
    }
  }

  @Test
  void main_onlyPool_isThatPool() {
    assertInjected(table(""), "main", "main");
  }

  @Test
  void main_severalPools_isTheFirst() {
    assertInjected(table("", "", ""), "main", "pool0", "pool1", "pool2");
  }

  @Test
  void main_poolNamedMain_winsOverTheFirst() {
    assertInjected(table("", "main"), "main", "main", "pool0");
  }

  @Test
  void positionalName_isThatPool() {
    assertInjected(table("", "", ""), "pool1", "pool1", "pool0", "pool2");
    assertInjected(table("", "", ""), "pool0", "pool0", "pool1", "pool2");
  }

  @Test
  void missingPool_changesNothing() {
    assertInjected(table("", ""), "pool2", null, "pool0", "pool1");
    // a table whose first pool has its own name has no pool main could mean
    assertInjected(table("custom", ""), "main", null, "custom", "pool1");
  }
}
