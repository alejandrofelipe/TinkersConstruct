package slimeknights.tconstruct.client.uitest;

import com.google.common.collect.Sets;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.apache.commons.io.FileUtils;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.mantle.recipe.crafting.ShapedRetexturedRecipe;
import slimeknights.mantle.util.RetexturedHelper;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.recipe.material.ShapedMaterialsRecipe;
import slimeknights.tconstruct.library.recipe.material.ShapelessMaterialsRecipe;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.plugin.jei.JEIPlugin;
import slimeknights.tconstruct.plugin.jei.TConstructJEIConstants;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static slimeknights.mantle.client.uitest.UiTestTags.GUI;
import static slimeknights.mantle.client.uitest.UiTestTags.JEI;

/**
 * Recipes JEI holds outside the plain category checks: our extensions of JEI's crafting category, and the restart of JEI on a datapack
 * reload. Only loaded with JEI installed ({@link TinkerUiTestScenarios#registerAll}).
 */
final class JeiRecipeScenarios {
  private JeiRecipeScenarios() {}

  static void register(Consumer<UiTestScenario> register) {
    register.accept(new CraftingExtensions());
    register.accept(new Reload());
  }

  private static IJeiRuntime requireRuntime() {
    IJeiRuntime runtime = JEIPlugin.runtime;
    if (runtime == null) {
      throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
    }
    return runtime;
  }

  /**
   * No GUI: the recipes our extensions ({@code ShapedMaterialsExtension}, {@code ShapelessMaterialsExtension}, Mantle's
   * {@code RetexturableRecipeExtension}) put in JEI's crafting category. JEI must list every one that can be crafted, each must lay out, and
   * the output must show a material or a texture: JEI itself only knows the blank result of the recipe, the extension replaces it, and does
   * nothing when the recipe's display is not the type it expects. Also checks that the joke recipes stay hidden.
   */
  private static class CraftingExtensions implements UiTestScenario {
    private static final String NAME = "jei_crafting_extensions";
    /** {@code JEIPlugin#EASTER_EGG_RECIPES} */
    private static final List<String> HIDDEN = List.of("tables/tinkers_forge", "tables/scorched_forge", "tables/seared_forge_material", "tables/scorched_forge_material");
    /** Recipes using the fake storage block or ingot, which only exist for a compat metal without its own, so nothing crafts them without other mods */
    private static final List<String> COMPAT_METAL = List.of("tables/tinkers_anvil_material", "tables/scorched_anvil_material", "tools/parts/fake_block_to_ingots", "tools/parts/fake_ingot_to_block");

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI);
    }

    @Override
    public void prepare(UiTestContext ctx) { /* nothing to build */ }

    @Override
    public void open(UiTestContext ctx) {
      check(ctx, false);
    }

    /** Checks every recipe of our extensions, with or without a compat metal in the game */
    static void check(UiTestContext ctx, boolean compatMetal) {
      IRecipeManager recipes = requireRuntime().getRecipeManager();
      List<RecipeHolder<CraftingRecipe>> listed = recipes.createRecipeLookup(RecipeTypes.CRAFTING).get().toList();
      check(ctx, listed, ShapedMaterialsRecipe.class, "material", CraftingExtensions::hasMaterial, compatMetal);
      check(ctx, listed, ShapelessMaterialsRecipe.class, "material", CraftingExtensions::hasMaterial, compatMetal);
      check(ctx, listed, ShapedRetexturedRecipe.class, "texture", stack -> !RetexturedHelper.getTextureName(stack).isEmpty(), compatMetal);

      Set<Identifier> all = ids(recipes.createRecipeLookup(RecipeTypes.CRAFTING).includeHidden().get().toList());
      Set<Identifier> visible = ids(listed);
      for (String path : HIDDEN) {
        Identifier id = TConstruct.getResource(path);
        if (!all.contains(id) || visible.contains(id)) {
          throw new IllegalStateException(NAME + ": " + id + (visible.contains(id) ? " is not hidden" : " is not in JEI at all"));
        }
      }
      for (String path : COMPAT_METAL) {
        if (visible.contains(TConstruct.getResource(path)) != compatMetal) {
          throw new IllegalStateException(NAME + ": " + path + (compatMetal ? " is hidden with a compat metal" : " is shown, but no metal can craft it"));
        }
      }
    }

    private static Set<Identifier> ids(List<RecipeHolder<CraftingRecipe>> recipes) {
      return recipes.stream().map(holder -> holder.id().identifier()).collect(Collectors.toSet());
    }

    /** True for a tool part (or anvil) with a material, or a tool with materials */
    private static boolean hasMaterial(ItemStack stack) {
      return stack.getItem() instanceof IMaterialItem part ? !part.getMaterial(stack).getId().equals(IMaterial.UNKNOWN_ID)
                                                           : ToolStack.from(stack).getMaterials().size() > 0
                                                             && ToolStack.from(stack).getMaterials().getList().stream().noneMatch(material -> material.getId().equals(IMaterial.UNKNOWN_ID));
    }

    private static boolean isHidden(RecipeHolder<CraftingRecipe> holder, boolean compatMetal) {
      Identifier id = holder.id().identifier();
      return id.getNamespace().equals(TConstruct.MOD_ID) && HIDDEN.contains(id.getPath()) || !compatMetal && isCompatMetal(id);
    }

    private static boolean isCompatMetal(Identifier id) {
      return id.getNamespace().equals(TConstruct.MOD_ID) && COMPAT_METAL.contains(id.getPath());
    }

    private static void check(UiTestContext ctx, List<RecipeHolder<CraftingRecipe>> listed, Class<?> type, String what, Predicate<ItemStack> expected, boolean compatMetal) {
      Set<Identifier> expectedIds = ctx.callOnServer(() -> ids(ctx.serverLevel().getServer().getRecipeManager().recipeMap().byType(RecipeType.CRAFTING).stream()
        .filter(holder -> type.isInstance(holder.value()) && !isHidden(holder, compatMetal)).toList()));
      List<RecipeHolder<CraftingRecipe>> inJei = listed.stream().filter(holder -> type.isInstance(holder.value())).toList();
      if (!ids(inJei).equals(expectedIds)) {
        throw new IllegalStateException(NAME + ": JEI lists the " + type.getSimpleName() + "s " + ids(inJei) + ", expected " + expectedIds);
      }
      IJeiRuntime runtime = requireRuntime();
      IRecipeManager recipes = runtime.getRecipeManager();
      List<String> problems = new ArrayList<>();
      for (RecipeHolder<CraftingRecipe> holder : inJei) {
        IRecipeLayoutDrawable<RecipeHolder<CraftingRecipe>> layout = recipes.createRecipeLayoutDrawable(recipes.getRecipeCategory(RecipeTypes.CRAFTING), holder, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
          .orElseThrow(() -> new IllegalStateException(NAME + ": JEI could not lay out " + holder.id().identifier()));
        ItemStack output = layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.OUTPUT).stream().findFirst()
          .flatMap(IRecipeSlotView::getDisplayedItemStack).orElse(ItemStack.EMPTY);
        // the recipe's own display lists these items without a material, JEI fills in the variants
        if (isCompatMetal(holder.id().identifier()) && layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT).stream()
          .flatMap(IRecipeSlotView::getItemStacks).noneMatch(stack -> stack.getItem() instanceof IMaterialItem && hasMaterial(stack))) {
          throw new IllegalStateException(NAME + ": no input of " + holder.id().identifier() + " shows a material");
        }
        List<String> refused = layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT).stream().flatMap(IRecipeSlotView::getItemStacks)
          .filter(stack -> holder.value().placementInfo().ingredients().stream().noneMatch(ingredient -> ingredient.test(stack))).map(CraftingExtensions::describe).distinct().toList();
        if (!refused.isEmpty()) {
          problems.add(holder.id().identifier() + " shows inputs it refuses: " + refused);
        }
        List<String> blank = layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.OUTPUT).stream().flatMap(IRecipeSlotView::getDisplayedIngredients)
          .flatMap(ingredient -> ingredient.getItemStack().stream()).filter(expected.negate()).map(CraftingExtensions::describe).distinct().toList();
        if (!blank.isEmpty()) {
          problems.add(holder.id().identifier() + " shows outputs without " + what + ": " + blank);
        }
        if (output.isEmpty() || !expected.test(output)) {
          throw new IllegalStateException(NAME + ": the output of " + holder.id().identifier() + " shows no " + what + ": " + output + " " + output.getComponentsPatch());
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems));
      }
    }

    private static String describe(ItemStack stack) {
      return stack.typeHolder().getRegisteredName() + (stack.getItem() instanceof IMaterialItem part ? "/" + part.getMaterial(stack) : " " + stack.getComponentsPatch());
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /**
   * {@code /reload} with JEI running. Recipes are registry entries loaded with the datapacks since 26.3, and JEI restarts on the recipes the
   * server sends again. After a reload with a new datapack JEI must have its melting recipe and, as the pack also adds silver and with it electrum,
   * show the recipes crafting with the storage block or ingot of a compat metal. After one without the pack everything is as before: same number of recipes
   * in every Tinkers category, same Tinkers items, same number of fluids (the plugin hides and adds some each time JEI starts). Captures the
   * melting category of the last restart.
   */
  private static class Reload implements UiTestScenario {
    private static final String NAME = "jei_reload";
    private static final List<IRecipeType<?>> TYPES = List.of(
      TConstructJEIConstants.CASTING_BASIN, TConstructJEIConstants.CASTING_TABLE, TConstructJEIConstants.MOLDING, TConstructJEIConstants.MELTING,
      TConstructJEIConstants.ENTITY_MELTING, TConstructJEIConstants.ALLOY, TConstructJEIConstants.FOUNDRY, TConstructJEIConstants.MODIFIERS,
      TConstructJEIConstants.SEVERING, TConstructJEIConstants.TOOL_BUILDING, TConstructJEIConstants.PART_BUILDER, TConstructJEIConstants.MODIFIER_WORKTABLE);

    private enum Step { ADDED, REMOVED, DONE }

    private final Consumer<ClientTickEvent.Post> poller = this::onTick;
    private Step waitingFor = Step.ADDED;
    /** Runtime before the running reload */
    @Nullable
    private IJeiRuntime last = null;
    private Map<String, Long> before = Map.of();
    private Set<Object> itemsBefore = Set.of();
    @Nullable
    private String failure = null;
    /** Ticks since {@link #open}, and the one to capture at */
    private int ticks, captureTick;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI);
    }

    @Override
    public void prepare(UiTestContext ctx) { /* nothing to build */ }

    @Override
    public int prepareSettleTicks() {
      return 5;
    }

    /** Number of entries JEI has by kind */
    private static Map<String, Long> count(IJeiRuntime runtime) {
      Map<String, Long> counts = new LinkedHashMap<>();
      for (IRecipeType<?> type : TYPES) {
        counts.put(type.getUid().toString(), runtime.getRecipeManager().createRecipeLookup(type).includeHidden().get().count());
      }
      counts.put("fluids", (long) runtime.getIngredientManager().getAllIngredients(NeoForgeTypes.FLUID_STACK).size());
      return counts;
    }

    /** Every item of ours JEI lists (it adds vanilla's operator items on any restart after joining the world), as the key it tells its variants apart by */
    private static Set<Object> items(IJeiRuntime runtime) {
      IIngredientHelper<ItemStack> helper = runtime.getIngredientManager().getIngredientHelper(VanillaTypes.ITEM_STACK);
      return runtime.getIngredientManager().getAllItemStacks().stream()
        .filter(stack -> stack.typeHolder().getRegisteredName().startsWith(TConstruct.MOD_ID + ":"))
        .map(stack -> List.of(stack.typeHolder().getRegisteredName(), helper.getUid(stack, UidContext.Ingredient))).collect(Collectors.toSet());
    }

    /** True if JEI has the recipe of the datapack: no other one melts bedrock */
    private static boolean melts(IJeiRuntime runtime) {
      return runtime.getRecipeManager().createRecipeLookup(TConstructJEIConstants.MELTING).get().anyMatch(recipe -> recipe.getInput().test(new ItemStack(Items.BEDROCK)));
    }

    private static Path packFolder(UiTestContext ctx) {
      return ctx.serverLevel().getServer().getWorldPath(LevelResource.DATAPACK_DIR).resolve("uitest_" + NAME);
    }

    private static void writePack(Path folder) {
      PackFormat format = SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA);
      String version = "[" + format.major() + ", " + format.minor() + "]";
      Path recipes = folder.resolve("data/uitest/recipe");
      Path ingots = folder.resolve("data/c/tags/item/ingots");
      Path materials = folder.resolve("data/tconstruct/tinkering/materials/definition");
      try {
        Files.createDirectories(recipes);
        Files.createDirectories(ingots);
        Files.writeString(folder.resolve("pack.mcmeta"), "{\"pack\": {\"description\": \"" + NAME + "\", \"min_format\": " + version + ", \"max_format\": " + version + "}}");
        Files.writeString(recipes.resolve("melting.json"), """
          {"type": "tconstruct:melting", "ingredient": "minecraft:bedrock", "result": {"amount": 1000, "fluid": "minecraft:lava"}, "temperature": 1000, "time": 100}""");
        // silver (any item does) makes electrum castable without an ingot or a block of its own, which is what the fake ones are for. Just one
        // such metal, so the recipe from ingots to block has a single output
        Files.writeString(ingots.resolve("silver.json"), "{\"values\": [\"minecraft:dragon_egg\"]}");
        // bronze with an ingot but no block: only the fake block exists, which the recipe from block to ingots must not show
        Files.writeString(ingots.resolve("bronze.json"), "{\"values\": [\"minecraft:dragon_head\"]}");
        // lead without an ingot, as with the config option force_integration_materials: only the fake ingot exists, the other way around
        Files.createDirectories(materials);
        Files.writeString(materials.resolve("lead.json"), "{\"craftable\": false, \"hidden\": false, \"sortOrder\": 6, \"tier\": 2}");
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }

    @Override
    public void open(UiTestContext ctx) {
      waitingFor = Step.ADDED;
      failure = null;
      ticks = 0;
      captureTick = 1100; // just below the suite's scenario timeout
      last = requireRuntime();
      before = count(last);
      itemsBefore = items(last);
      if (melts(last)) {
        throw new IllegalStateException(NAME + ": bedrock melts without the datapack");
      }
      writePack(packFolder(ctx));
      ctx.sendCommand("reload");
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    /** The problem after the reload with the datapack, null for none */
    @Nullable
    private static String checkAdded(UiTestContext ctx, IJeiRuntime runtime) {
      if (!melts(runtime)) {
        return "JEI does not have the melting recipe of the datapack";
      }
      try {
        CraftingExtensions.check(ctx, true);
      } catch (RuntimeException e) {
        return "with the metal of the datapack: " + e.getMessage();
      }
      return null;
    }

    /** The problem after the reload without the datapack, null for none */
    @Nullable
    private String checkRemoved(IJeiRuntime runtime) {
      Map<String, Long> counts = count(runtime);
      Set<Object> items = items(runtime);
      if (melts(runtime) || !counts.equals(before)) {
        return "the datapack is gone, but JEI lists " + counts + ", before it " + before;
      }
      if (!items.equals(itemsBefore)) {
        return "the datapack is gone, but JEI also lists the items " + Sets.difference(items, itemsBefore) + " and misses " + Sets.difference(itemsBefore, items);
      }
      return null;
    }

    private void onTick(ClientTickEvent.Post event) {
      ticks++;
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (waitingFor == Step.DONE || failure != null || runtime == null || runtime == last) {
        return;
      }
      last = runtime;
      captureTick = ticks + 30; // settle time of the other recipe GUI scenarios
      boolean added = waitingFor == Step.ADDED;
      UiTestContext ctx = UiTestContext.current();
      try {
        failure = added ? checkAdded(ctx, runtime) : checkRemoved(runtime);
      } catch (RuntimeException e) {
        failure = "JEI restarted broken, see the log: " + e; // thrown from a tick event it would crash the client
      }
      if (failure != null) {
        return;
      }
      if (added) {
        waitingFor = Step.REMOVED;
        try {
          FileUtils.deleteDirectory(packFolder(ctx).toFile());
        } catch (IOException e) {
          failure = "could not delete the datapack: " + e;
          return;
        }
        captureTick = 1100;
        ctx.sendCommand("reload");
      } else {
        waitingFor = Step.DONE;
        runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(TConstructJEIConstants.MELTING));
        ctx.parkMouse();
      }
    }

    @Override
    public int settleTicks() {
      return captureTick; // read every tick
    }

    @Override
    public void close(UiTestContext ctx) {
      if (failure != null) {
        throw new IllegalStateException(NAME + ": " + failure);
      }
      if (waitingFor != Step.DONE) {
        throw new IllegalStateException(NAME + ": JEI did not restart after the reload, still waiting for the recipe to be " + waitingFor);
      }
      if (!(ctx.screen() instanceof IRecipesGui)) {
        throw new IllegalStateException(NAME + " expected the JEI recipes GUI at capture, found " + ctx.screen());
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      ctx.setScreen(null);
      // still there if the scenario failed on the way: take it out of the loaded data too, not only off the disk
      Path folder = packFolder(ctx);
      if (Files.exists(folder)) {
        FileUtils.deleteQuietly(folder.toFile());
        ctx.sendCommand("reload");
      }
    }
  }
}
