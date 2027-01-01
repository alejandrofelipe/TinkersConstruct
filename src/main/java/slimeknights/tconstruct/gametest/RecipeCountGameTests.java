package slimeknights.tconstruct.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;
import slimeknights.mantle.Mantle;
import slimeknights.tconstruct.TConstruct;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Loaded recipe count per recipe type (M9 plan R1 guard S4). MC 26.3 makes recipes entries of a reloadable datapack registry: load order
 * against tags, NeoForge conditions in the reloadable layer and the registry bootstrap datagen can each drop recipes without an error.
 * {@code datapack_recipes_complete} compares files with loaded ids, so it follows a datagen that stops writing files; this pins the numbers a
 * booted server loaded on 26.2 (Tinkers 3.18.4, with JSON Things and Crafting Tweaks present, as in the gametest run), per type, counting the
 * recipes of the Tinkers and Mantle types and every recipe with a {@code tconstruct} or {@code mantle} id. A changed count is either explained
 * by the port (and updated here with the reason) or a lost recipe.
 */
public class RecipeCountGameTests {
  /** Namespaces whose recipe types and recipe ids are counted */
  private static final Set<String> NAMESPACES = Set.of(TConstruct.MOD_ID, Mantle.modId);
  /**
   * Recipes loaded per type on 26.2, updated for the port: 26.3 brewing is the {@code minecraft:brewing} recipe type, so the 7 Tinkers brewing
   * mixes (registered through {@code RegisterBrewingRecipesEvent} on 26.2, not counted) are 7 recipes. On 26.3 JSON Things is not present
   * (D-JSON); every other count is unchanged.
   */
  private static final String EXPECTED = """
    minecraft:blasting=14
    minecraft:brewing=7
    minecraft:crafting=337
    minecraft:smelting=8
    minecraft:stonecutting=20
    tconstruct:alloying=11
    tconstruct:casting_basin=140
    tconstruct:casting_table=260
    tconstruct:data=179
    tconstruct:entity_melting=32
    tconstruct:fuel=3
    tconstruct:material=160
    tconstruct:melting=394
    tconstruct:modifier_worktable=26
    tconstruct:molding_table=50
    tconstruct:part_builder=153
    tconstruct:severing=38
    tconstruct:tinker_station=272
    """;

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 200)
  public static void loaded_recipe_counts_per_type(GameTestHelper helper) {
    Map<String, Integer> counts = new TreeMap<>();
    for (RecipeHolder<?> holder : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
      Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType());
      if (type == null) {
        continue;
      }
      if (NAMESPACES.contains(type.getNamespace()) || NAMESPACES.contains(holder.id().identifier().getNamespace())) {
        counts.merge(type.toString(), 1, Integer::sum);
      }
    }
    StringBuilder builder = new StringBuilder();
    counts.forEach((type, count) -> builder.append(type).append('=').append(count).append('\n'));
    String actual = builder.toString();
    TConstruct.LOG.info("M9 recipe counts:\n{}", actual);
    helper.assertTrue(actual.equals(EXPECTED), Component.literal("loaded recipe counts changed; measured:\n" + actual + "expected:\n" + EXPECTED));
    helper.succeed();
  }
}
