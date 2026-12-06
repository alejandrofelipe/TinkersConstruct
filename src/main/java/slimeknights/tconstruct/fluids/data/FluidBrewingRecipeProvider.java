package slimeknights.tconstruct.fluids.data;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PotionIngredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;
import slimeknights.mantle.recipe.data.AbstractRecipeProvider;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.world.TinkerWorld;

import java.util.Optional;

/**
 * Brewing recipes of Tinkers. 26.3: brewing is recipe data ({@link BrewingRecipe}); before it the same mixes were registered in code through
 * {@code RegisterBrewingRecipesEvent}. The inputs are empty containers, so they match without a potion predicate.
 */
public class FluidBrewingRecipeProvider extends AbstractRecipeProvider {
  public FluidBrewingRecipeProvider(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
    super(recipes, advancements);
  }

  @Override
  protected void buildRecipes(RecipeOutput consumer) {
    // brew bottles into each other, bit weird but feels better than shapeless; reagents match the vanilla potion container mixes
    brew(consumer, "splash_bottle", Ingredient.of(Items.GLASS_BOTTLE), Items.GUNPOWDER, TinkerFluids.splashBottle);
    brew(consumer, "lingering_bottle", tag(TinkerTags.Items.SPLASH_BOTTLE), Items.DRAGON_BREATH, TinkerFluids.lingeringBottle);
    // brew congealed slime into bottles to get slime bottles, easy melting
    for (SlimeType slime : SlimeType.values()) {
      brew(consumer, slime.getSerializedName() + "_slime_bottle", Ingredient.of(Items.GLASS_BOTTLE), TinkerWorld.congealedSlime.get(slime), TinkerFluids.slimeBottle.get(slime));
    }
    brew(consumer, "magma_bottle", Ingredient.of(Items.GLASS_BOTTLE), Items.MAGMA_BLOCK, TinkerFluids.magmaBottle);
  }

  /** Saves a brewing recipe turning the input into the output with the given reagent */
  private static void brew(RecipeOutput consumer, String name, Ingredient input, ItemLike reagent, ItemLike output) {
    Item result = output.asItem();
    BrewingRecipe recipe = new BrewingRecipe(new PotionIngredient(input, Optional.empty()), PotionIngredient.of(reagent.asItem()), new ItemStackTemplate(result));
    consumer.accept(ResourceKey.create(Registries.RECIPE, TConstruct.getResource("brewing/" + name)), recipe, null);
  }
}
