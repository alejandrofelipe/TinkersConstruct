package slimeknights.tconstruct.common.data;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.crafting.Recipe;
import slimeknights.mantle.data.DatagenComponents;
import slimeknights.mantle.recipe.data.AbstractRecipeProvider;
import slimeknights.mantle.recipe.data.IRecipeHelper;
import slimeknights.tconstruct.TConstruct;

/**
 * Shared logic for each module's recipe provider.
 *
 * <p>26.3: recipes and their advancements are datapack registry entries, so a recipe provider is built from the recipe and advancement
 * bootstraps and registered with {@code GatherDataRegistryEntriesEvent#recipe(factory)} (NeoForge wraps it in
 * {@code RecipeProvider.asBootstrap}); there is no {@code Runner} data provider anymore. Mantle's {@link AbstractRecipeProvider} keeps the
 * {@code buildRecipes(RecipeOutput)} signature and the item lookup, so the module recipe bodies stay unchanged.
 */
public abstract class BaseRecipeProvider extends AbstractRecipeProvider implements IRecipeHelper {
  public BaseRecipeProvider(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
    super(recipes, advancements);
    // some recipe outputs are built from stacks (PotionFluidType#potionResult in the entity melting recipes); the recipe bootstraps are not
    // ordered against the GatherDataEvent bind
    DatagenComponents.bind(recipes);
    TConstruct.sealTinkersClass(this, "BaseRecipeProvider", "BaseRecipeProvider is trivial to recreate and directly extending can lead to addon recipes polluting our namespace.");
  }

  /** Wraps a recipe id in the {@code ResourceKey<Recipe<?>>} now required by {@code RecipeBuilder#save} and {@code RecipeOutput#accept}. */
  public net.minecraft.resources.ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> recipeKey(net.minecraft.resources.Identifier id) {
    return net.minecraft.resources.ResourceKey.create(Registries.RECIPE, id);
  }

  @Override
  public String getModId() {
    return TConstruct.MOD_ID;
  }
}
