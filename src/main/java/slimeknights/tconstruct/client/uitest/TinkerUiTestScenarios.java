package slimeknights.tconstruct.client.uitest;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeLookup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.RecipeTransferResult;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Lifecycle;
import net.blay09.mods.craftingtweaks.client.GuiTweakButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.palette.Palette;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import slimeknights.mantle.block.entity.IRetexturedBlockEntity;
import slimeknights.mantle.client.model.util.ModelHelper;
import slimeknights.mantle.client.model.util.SimpleBlockModel;
import slimeknights.mantle.client.screen.MultiModuleScreen;
import slimeknights.mantle.client.screen.book.BookScreen;
import slimeknights.mantle.client.screen.book.element.StructureElement;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.mantle.client.uitest.UiTestScenarios;
import slimeknights.mantle.client.uitest.UiTestSuite;
import slimeknights.mantle.client.uitest.UiTestTags;
import slimeknights.mantle.plugin.jei.entity.EntityIngredientRenderer;
import slimeknights.mantle.recipe.cooking.BlastingResultRecipe;
import slimeknights.mantle.recipe.cooking.CampfireResultRecipe;
import slimeknights.mantle.recipe.cooking.SmeltingResultRecipe;
import slimeknights.mantle.recipe.cooking.SmokingResultRecipe;
import slimeknights.mantle.recipe.helper.ItemOutput;
import slimeknights.mantle.recipe.ingredient.EntityIngredient;
import slimeknights.mantle.registration.object.EnumObject;
import slimeknights.mantle.registration.object.WoodBlockObject;
import slimeknights.mantle.util.RetexturedHelper;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.client.armor.ArmorModelManager.ArmorModelDispatcher;
import slimeknights.tconstruct.library.client.armor.TinkerArmorLayer;
import slimeknights.tconstruct.library.client.book.TinkerBook;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.TextureType;
import slimeknights.tconstruct.library.client.armor.texture.TintedArmorTexture;
import slimeknights.tconstruct.library.client.armor.texture.TrimArmorTextureSupplier;
import slimeknights.tconstruct.library.client.armor.texture.TrimArmorTextureSupplier.TrimArmorTexture;
import slimeknights.tconstruct.library.client.materials.MaterialRenderInfo;
import slimeknights.tconstruct.library.client.materials.MaterialRenderInfoLoader;
import slimeknights.tconstruct.library.client.modifiers.ModifierIconManager;
import slimeknights.tconstruct.library.client.modifiers.model.TrimModifierModel;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.recipe.FluidValues;
import slimeknights.tconstruct.library.recipe.casting.IDisplayableCastingRecipe;
import slimeknights.tconstruct.library.recipe.melting.MeltingRecipe;
import slimeknights.tconstruct.library.recipe.modifiers.adding.IDisplayModifierRecipe;
import slimeknights.tconstruct.library.recipe.molding.MoldingRecipe;
import slimeknights.tconstruct.library.recipe.partbuilder.Pattern;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.recipe.worktable.IModifierWorktableRecipe;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.SlotType.SlotCount;
import slimeknights.tconstruct.library.tools.nbt.MaterialIdNBT;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.gametest.SmelteryRigs;
import slimeknights.tconstruct.plugin.jei.JEIPlugin;
import slimeknights.tconstruct.plugin.jei.TConstructJEIConstants;
import slimeknights.tconstruct.plugin.jei.entity.DefaultEntityMeltingRecipe;
import slimeknights.tconstruct.plugin.jei.modifiers.ModifierBookmarkIngredientRenderer;
import slimeknights.tconstruct.plugin.jei.modifiers.ModifierIngredientRenderer;
import slimeknights.tconstruct.plugin.jei.modifiers.SlotIngredientRenderer;
import slimeknights.tconstruct.plugin.jei.partbuilder.PatternIngredientRenderer;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.ChannelBlock;
import slimeknights.tconstruct.smeltery.block.FaucetBlock;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.controller.ControllerBlock;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.FaucetBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.AlloyerBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.MelterBlockEntity;
import slimeknights.tconstruct.smeltery.client.screen.HeatingStructureScreen;
import slimeknights.tconstruct.smeltery.client.screen.IScreenWithFluidTank;
import slimeknights.tconstruct.smeltery.client.screen.MelterScreen;
import slimeknights.tconstruct.smeltery.item.CopperCanItem;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.CraftingStationBlockEntity;
import slimeknights.tconstruct.tables.menu.CraftingStationContainerMenu;
import slimeknights.tconstruct.tables.menu.TinkerStationContainerMenu;
import slimeknights.tconstruct.tables.client.inventory.TinkerStationScreen;
import slimeknights.tconstruct.tables.client.inventory.ToolTableScreen;
import slimeknights.tconstruct.tables.client.inventory.widget.TinkerTabsWidget;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.client.ToolContainerScreen;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.menu.ToolContainerMenu;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.modules.cosmetic.TrimModule;
import slimeknights.tconstruct.tools.recipe.severing.PlayerBeheadingRecipe;
import slimeknights.tconstruct.world.TinkerHeadType;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.block.FoliageType;
import slimeknights.tconstruct.smeltery.item.TankItem;
import org.apache.commons.io.FileUtils;

import org.jspecify.annotations.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static slimeknights.mantle.client.uitest.UiTestTags.BOOK;
import static slimeknights.mantle.client.uitest.UiTestTags.COMPAT;
import static slimeknights.mantle.client.uitest.UiTestTags.FLUID;
import static slimeknights.mantle.client.uitest.UiTestTags.GUI;
import static slimeknights.mantle.client.uitest.UiTestTags.JEI;
import static slimeknights.mantle.client.uitest.UiTestTags.RENDER;
import static slimeknights.mantle.client.uitest.UiTestTags.SMOKE;
import static slimeknights.mantle.client.uitest.UiTestTags.WORLD;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.DyeColor;

/** Registers TConstruct's automated GUI screenshot scenarios (active only with -Dmantle.uitest=true). */
// NeoForge 21.8 removed EventBusSubscriber.bus(): the bus is inferred per event, FMLClientSetupEvent is a mod-bus event
@EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT)
public class TinkerUiTestScenarios {
  /** Fixed build site in the committed superflat world, far from spawn interference. */
  private static final BlockPos SITE = new BlockPos(100, -60, 100);
  /** uitest tag: the tinker station, part builder and crafting station screens (layout tiers, input, JEI into them) */
  static final String STATION = UiTestTags.register("station", "Tinkers station screens: tinker station, part builder, crafting station");
  /** uitest tag: Tinkers armor (trims, armor worn by the player and other entities) */
  static final String ARMOR = UiTestTags.register("armor", "Tinkers armor: trims, armor worn by the player and other entities");

  /** Result key of the final check for JEI entity ingredients that failed to draw outside the JEI category scenarios */
  static final Identifier JEI_ENTITY_CHECK = TConstruct.getResource("jei_entity_ingredients");
  /** Result key of the final check for {@link #WITHOUT_MODS_PROPERTY} */
  static final Identifier WITHOUT_MODS_CHECK = TConstruct.getResource("without_mods");
  /** System property naming the optional mods the run goes without ({@code -PwithoutMods}, see build.gradle), comma separated */
  private static final String WITHOUT_MODS_PROPERTY = "tconstruct.uitest.withoutMods";

  @SubscribeEvent
  static void clientSetup(FMLClientSetupEvent event) {
    if (!UiTestScenarios.isActive()) {
      return;
    }
    boolean jei = ModList.get().isLoaded("jei");
    registerAll(UiTestScenarios::register, jei, ModList.get().isLoaded("craftingtweaks"));
    if (jei) {
      // a JEI category scenario only blames the entity ingredients failing while it is open; one failing before any category opened, or in
      // another scene, would fail nothing
      UiTestScenarios.registerFinalCheck(JEI_ENTITY_CHECK, JeiCategoryScenario::unblamedEntityFailures);
    }
    // a run meant to go without some optional mods proves nothing when they load anyway
    UiTestScenarios.registerFinalCheck(WITHOUT_MODS_CHECK, () -> presentMods(System.getProperty(WITHOUT_MODS_PROPERTY, ""), ModList.get()::isLoaded));
  }

  /**
   * uitest only, normal priority: registers the client extension sentinels of {@code client_extensions_registered} the way an addon registers its own,
   * before Tinkers' lowest priority listeners ({@link ClientExtensionScenarios#registerSentinels}).
   */
  @SubscribeEvent
  static void registerSentinelExtensions(RegisterClientExtensionsEvent event) {
    if (UiTestScenarios.isActive()) {
      ClientExtensionScenarios.registerSentinels(event);
    }
  }

  /**
   * The problem of the failures no scenario was failed for, null when there is none.
   * @param failed  Everything that failed during the suite
   * @param blamed  What a scenario already failed for
   */
  static <T> @Nullable String unblamedFailures(Collection<T> failed, Collection<T> blamed) {
    List<String> unblamed = failed.stream().filter(entry -> !blamed.contains(entry)).map(String::valueOf).sorted().toList();
    return unblamed.isEmpty() ? null : "JEI entity ingredients failed to draw (fallback egg shown) outside the JEI category scenarios: " + unblamed;
  }

  /** The problem of mods that are loaded though the run is meant to go without them, null when there is none */
  static @Nullable String presentMods(String without, Predicate<String> isLoaded) {
    List<String> present = Arrays.stream(without.split(",")).filter(mod -> !mod.isEmpty() && isLoaded.test(mod)).toList();
    return present.isEmpty() ? null : "loaded in a run meant to go without them: " + present;
  }

  /** Hands every Tinkers scenario to the registry; separate from {@link #clientSetup} so unit tests can check the scenarios' tags. */
  static void registerAll(Consumer<UiTestScenario> register, boolean jei, boolean craftingTweaks) {
    List<UiTestScenario> scenarios = new ArrayList<>();
    registerBase(scenarios::add, jei, craftingTweaks);
    scenarios.forEach(register);
    ImprovedTransparencyScenarios.register(register, scenarios);
  }

  /** Every scenario with the video options as they are */
  private static void registerBase(Consumer<UiTestScenario> register, boolean jei, boolean craftingTweaks) {
    register.accept(new BlockGuiScenario("tinker_station", SITE.offset(0, 0, 0), () -> TinkerTables.tinkerStation.get().defaultBlockState(), Set.of(GUI, STATION, SMOKE)));
    register.accept(new BlockGuiScenario("part_builder", SITE.offset(4, 0, 0), () -> TinkerTables.partBuilder.get().defaultBlockState(), Set.of(GUI, STATION)));
    // Crafting Tweaks pilot: opens the crafting station so its CT convenience buttons (rotate/balance/clear) render in the shot.
    register.accept(new BlockGuiScenario("crafting_station", SITE.offset(70, 0, 0), () -> TinkerTables.craftingStation.get().defaultBlockState(), Set.of(GUI, STATION, COMPAT)));
    register.accept(new SmelteryScenario());
    register.accept(new MelterScenario());
    register.accept(new CastingPourScenario());
    register.accept(new BookScenario());
    if (jei) {
      register.accept(JeiCategoryScenario.melting());
      register.accept(new JeiItemListCleanupScenario());
      register.accept(new JeiCategoryTooltipsScenario());
      register.accept(new JeiMantleCookingScenario());
    }
    register.accept(new BookInteriorScenario());
    register.accept(new BookFontOptionsScenario());
    register.accept(new StationReflowScenario());
    register.accept(new StationCollapsedScenario());
    register.accept(new StationCollapsedOverlayScenario());
    register.accept(new ExtraHeartsScenario());
    register.accept(new ExtraHeartsCreativeScenario());
    register.accept(new DynamicBlockModelsScenario());
    register.accept(new HeadItemsScenario());
    register.accept(new DynamicItemIconsScenario());
    register.accept(new ToolInventoryScenario());
    register.accept(new TrimmedArmorScenario());
    register.accept(new WornArmorScenario());
    register.accept(new WornTrimsScenario());
    register.accept(new ItemAtlasGridScenario());
    if (jei) {
      JeiCategoryScenario.registerOthers(register);
    }
    register.accept(new BookStructureScenario());
    register.accept(new FluidBlocksScenario());
    register.accept(new CastingCoolingScenario("casting_cooling", SITE.offset(120, 0, 0), false));
    register.accept(new CastingCoolingScenario("casting_cooling_items", SITE.offset(720, 0, 0), true));
    register.accept(new AoeOutlineScenario("aoe_outline", SITE.offset(130, 0, 0), false, true, Blocks.STONE));
    register.accept(new AoeOutlineScenario("aoe_outline_high_contrast", SITE.offset(136, 0, 0), true, false, Blocks.STONE));
    register.accept(new AoeOutlineScenario("aoe_outline_translucent", SITE.offset(710, 0, 0), false, true, Blocks.ICE));
    register.accept(new StationCarriedClicksScenario());
    if (jei) {
      register.accept(new JeiTankClickableScenario());
      register.accept(new JeiRecipeTransferScenario());
      register.accept(new JeiTinkerStationTransferScenario());
      register.accept(new JeiToolInventoryTransferScenario());
      register.accept(new JeiCraftingStationSlotScenario());
      register.accept(new JeiSmelterySlotScenario());
      register.accept(new JeiSmelteryTankScenario());
      JeiRecipeScenarios.register(register);
    }
    register.accept(new SmelteryTankWorldScenario());
    register.accept(new RenderLayerReviewScenario());
    register.accept(new RenderLayerReviewItemsScenario());
    register.accept(new MelterTankTintScenario());
    register.accept(new TranslucentItemLayersScenario());
    register.accept(new ForceTranslucentBakeScenario());
    register.accept(new BookExportScenario());
    register.accept(new FluidDepthTestScenario());
    register.accept(new WoodSignsScenario());
    RenderPathScenarios.register(register);
    FluidRenderScenarios.register(register);
    MouseClickScenarios.register(register);
    ClientExtensionScenarios.register(register);
    for (int i = 0; i < WoodSignsScenario.WOODS.size(); i++) {
      register.accept(new SignEditScreenScenario(i));
    }
    if (craftingTweaks) {
      register.accept(new CraftingTweaksRotateScenario());
    }
  }

  /** Places a single block and opens its GUI. */
  private record BlockGuiScenario(String name, BlockPos pos, Supplier<BlockState> state, Set<String> tags) implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource(name);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> ctx.serverLevel().setBlockAndUpdate(pos, state.get()));
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
    }
  }

  /**
   * Builds a small smeltery, melts an iron ingot, and opens the controller GUI. Unlike the melter,
   * no IN_STRUCTURE handling is needed here: the controller's block entity structure scan forms the
   * multiblock (updating the block state itself) during the 100-tick prepare settle.
   */
  private static class SmelteryScenario implements UiTestScenario {
    /** volatile: written on the server thread in prepare, read on the client thread in open */
    private volatile BlockPos controller;

    @Override
    public Identifier id() {
      return TConstruct.getResource("smeltery");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, FLUID);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      BlockPos origin = SITE.offset(10, 0, 0);
      ctx.sendCommand("tp @s " + (origin.getX() + 1) + " " + origin.getY() + " " + (origin.getZ() + 5));
      ctx.runOnServer(() -> controller = SmelteryRigs.buildSmeltery(ctx.serverLevel(), origin));
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // ticks for the multiblock structure to finish forming
    }

    @Override
    public void open(UiTestContext ctx) {
      // inserted here rather than in prepare(): insertMeltable throws IllegalStateException if the
      // smeltery hasn't formed yet, and prepare() runs long before that; open() fires only after
      // prepareSettleTicks() ticks (well past formation), and this server task is queued ahead of
      // the useBlock() interaction packet below
      ctx.runOnServer(() -> SmelteryRigs.insertMeltable(ctx.serverLevel(), controller, new ItemStack(Items.IRON_INGOT)));
      ctx.useBlock(controller);
    }
  }

  /** Places a melter on a filled fuel tank and opens its GUI. */
  private static class MelterScenario implements UiTestScenario {
    private final BlockPos pos = SITE.offset(20, 1, 0);

    @Override
    public Identifier id() {
      return TConstruct.getResource("melter");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, FLUID);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + (pos.getY() - 1) + " " + pos.getZ());
      ctx.runOnServer(() -> {
        var level = ctx.serverLevel();
        // tank placed after the melter so its neighbor shape update forms the melter (IN_STRUCTURE=true,
        // which gates the GUI) — setBlockAndUpdate never runs getStateForPlacement; see SmelteryGameTests' alloyer note
        level.setBlockAndUpdate(pos, TinkerSmeltery.searedMelter.get().defaultBlockState());
        BlockPos fuel = pos.below();
        level.setBlockAndUpdate(fuel, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, fuel, new FluidStack(Fluids.LAVA, 4000));
      });
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
    }
  }

  /** No menu: captures the in-world pour (validates FluidRenderer's world path). */
  private static class CastingPourScenario implements UiTestScenario {
    /** volatile: written on the server thread in prepare, read on the client thread in open */
    private volatile SmelteryRigs.CastingRig rig;

    @Override
    public Identifier id() {
      return TConstruct.getResource("casting_pour");
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER, SMOKE);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      BlockPos origin = SITE.offset(30, 0, 0);
      ctx.sendCommand("tp @s " + (origin.getX() - 3) + " " + origin.getY() + " " + origin.getZ());
      ctx.runOnServer(() -> {
        // an earlier run leaves its ingot on the table, which then takes no more metal
        BlockPos.betweenClosed(origin, origin.offset(1, 1, 0)).forEach(pos -> ctx.serverLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        rig = SmelteryRigs.buildCastingRig(ctx.serverLevel(), origin);
      });
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.runOnServer(() -> {
        if (ctx.serverLevel().getBlockEntity(rig.table()) instanceof CastingBlockEntity table) {
          table.setItem(CastingBlockEntity.INPUT, new ItemStack(TinkerSmeltery.ingotCast.get()));
        } else {
          throw new IllegalStateException("Expected casting table at " + rig.table() + ", found " + ctx.serverLevel().getBlockEntity(rig.table()));
        }
      });
      ctx.useBlock(rig.faucet()); // opens the tap — pour starts
      ctx.lookAt(rig.faucet());
    }

    @Override
    public int settleTicks() {
      return 30; // capture mid-pour
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /** Opens "Materials and You" and captures the rendered page (first real run of Mantle's book system). */
  private static class BookScenario implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("book_materials_and_you");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, BOOK, SMOKE);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // hotbar.0 (not /give) so the book lands in a known slot deterministically: /give places into
      // the first free slot, which is only hotbar 0 for a *totally* empty inventory, and the saved
      // uitest world persists across repeated local runs, so a prior run's leftovers could push a
      // /give'd book into a later slot. MAIN_HAND reads inventory.selected, which defaults to 0 and
      // nothing earlier in the suite touches the player's inventory.
      ctx.sendCommand("item replace entity @s hotbar.0 with tconstruct:materials_and_you");
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      InteractionResult result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND)
        .getItem().use(ctx.mc().level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result == InteractionResult.PASS) {
        throw new IllegalStateException("book item use() passed - book screen did not open");
      }
    }

    @Override
    public int settleTicks() {
      return 40; // book textures/pages lazy-load
    }
  }

  /** Opens the book and advances past the cover to a two-page spread (guards interior pages against the 1.21 blur pass). */
  private static class BookInteriorScenario implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("book_interior");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, BOOK);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // same deterministic hotbar.0 placement as book_materials_and_you (see its comment)
      ctx.sendCommand("item replace entity @s hotbar.0 with tconstruct:materials_and_you");
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      InteractionResult result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND)
        .getItem().use(ctx.mc().level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result == InteractionResult.PASS) {
        throw new IllegalStateException("book item use() passed - book screen did not open");
      }
      if (!(ctx.screen() instanceof BookScreen book)) {
        throw new IllegalStateException("expected BookScreen after use(), found " + ctx.screen());
      }
      // advance cover -> index -> first full spread; same logic the next-page arrow button runs
      book.nextPage();
      book.nextPage();
    }

    @Override
    public int settleTicks() {
      return 40; // book textures/pages lazy-load
    }

    /**
     * The book font must give the whole pixel advances the pages are laid out for: each printable ASCII glyph rounds the vanilla uniform advance
     * down. Half pixel advances wrapped book lines earlier and cut long titles ("Materials & You" drew "Materials &"). Vanilla's uniform font has
     * none now ({@code UnihexProvider}'s glyph advance), the rounding itself is covered by {@code WholePixelGlyphSourceTest}.
     */
    @Override
    public void close(UiTestContext ctx) {
      Font bookFont = TinkerBook.MATERIALS_AND_YOU.fontRenderer;
      FontSet uniform = ctx.mc().fontManager.fontSets.get(Identifier.withDefaultNamespace("uniform"));
      if (bookFont == null || uniform == null) {
        throw new IllegalStateException("book_interior: book font " + bookFont + " or vanilla uniform font set " + uniform + " missing");
      }
      GlyphSource vanilla = uniform.source(false);
      int halfPixel = 0;
      for (int codepoint = 0x21; codepoint < 0x7F; codepoint++) {
        float raw = vanilla.getGlyph(codepoint).info().getAdvance();
        float book = bookFont.getSplitter().stringWidth(Character.toString(codepoint));
        if (raw != Math.floor(raw)) {
          halfPixel++;
        }
        if (book != (float) Math.floor(raw)) {
          throw new IllegalStateException("book_interior: book font advances '" + Character.toString(codepoint) + "' by " + book + ", expected the whole pixel " + Math.floor(raw) + " (uniform font: " + raw + ")");
        }
      }
      TConstruct.LOG.info("book_interior: book font advances are whole pixels ({} of 94 ASCII glyphs have half pixel advances in the uniform font)", halfPixel);
      ctx.setScreen(null);
    }
  }

  /**
   * A font option (Options > Language: Force Unicode Font, Japanese Glyph Variants) reloads every font set in place ({@code Minecraft#updateFontOptions}
   * -> {@code FontManager#updateOptions} -> {@code FontSet#reload}), which closes the glyph textures and bakes the glyphs again. The book font
   * kept the glyphs it had wrapped before, drawing from closed textures ("Texture view ... has been closed!"). The book is drawn, the Japanese
   * glyph variants option is toggled through its option instance like the Language screen does, and the book is opened again: no book glyph may
   * draw from a closed texture, and each one must draw the glyph the uniform font set gives now. Control: the toggle closed the textures of the
   * glyphs from before.
   */
  private static class BookFontOptionsScenario implements UiTestScenario {
    /** Value of the option before the toggle, restored in cleanup; null when not toggled */
    @Nullable
    private Boolean japaneseBefore;

    @Override
    public Identifier id() {
      return TConstruct.getResource("book_font_options");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, BOOK);
    }

    private static void openBook() {
      TinkerBook.MATERIALS_AND_YOU.openGui(Component.literal("Materials and You"), "", null);
      if (!(new UiTestContext(Minecraft.getInstance()).screen() instanceof BookScreen book)) {
        throw new IllegalStateException("book_font_options: the book screen did not open");
      }
      // cover -> index -> first full spread, as book_interior
      book.nextPage();
      book.nextPage();
    }

    private static FontSet uniform(UiTestContext ctx) {
      return Objects.requireNonNull(ctx.mc().fontManager.fontSets.get(Identifier.withDefaultNamespace("uniform")), "book_font_options: no vanilla uniform font set");
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // drawn during the prepare settle, so the book font has wrapped its glyphs before the toggle
      openBook();
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    /**
     * Checked before the reopened book draws: a book glyph from before the toggle crashes the frame ("Texture view ... has been closed!"),
     * which would end the whole suite rather than fail this scenario.
     */
    @Override
    public void open(UiTestContext ctx) {
      BakedGlyph before = uniform(ctx).source(false).getGlyph('A');
      ctx.setScreen(null);
      OptionInstance<Boolean> japanese = ctx.mc().options.japaneseGlyphVariants();
      japaneseBefore = japanese.get();
      japanese.set(!japaneseBefore);
      if (vanillaEffectClosed(ctx)) {
        TConstruct.LOG.info("book_font_options: vanilla font white glyph stale after the option toggle (vanilla 26.2 bug), invalidating its cache");
      }
      invalidateVanillaFontCaches(ctx);
      TextRenderable beforeDrawn = before.createGlyph(0, 0, -1, 0, Style.EMPTY, 0, 0);
      if (beforeDrawn == null || !beforeDrawn.textureView().isClosed()) {
        throw new IllegalStateException("book_font_options: control: the font option toggle did not close the texture of the uniform glyph 'A' drawn before");
      }
      checkBookGlyphs(ctx, "after a font option toggle");
      openBook();
    }

    @Override
    public int settleTicks() {
      return 40; // book textures/pages lazy-load
    }

    /** Checked again once the reopened book drew */
    @Override
    public void close(UiTestContext ctx) {
      checkBookGlyphs(ctx, "after drawing the reopened book");
      ctx.setScreen(null);
    }

    /** Fails when a printable ASCII book glyph draws from a closed texture or is not the glyph the uniform font set gives now */
    private static void checkBookGlyphs(UiTestContext ctx, String when) {
      List<String> problems = new ArrayList<>();
      GlyphSource vanilla = uniform(ctx).source(false);
      GlyphSource book = Objects.requireNonNull(TinkerBook.MATERIALS_AND_YOU.fontRenderer, "book_font_options: no book font").provider.glyphs(FontDescription.DEFAULT);
      for (int codepoint = 0x21; codepoint < 0x7F; codepoint++) {
        String glyph = Character.toString(codepoint);
        TextRenderable drawn = book.getGlyph(codepoint).createGlyph(0, 0, -1, 0, Style.EMPTY, 0, 0);
        TextRenderable expected = vanilla.getGlyph(codepoint).createGlyph(0, 0, -1, 0, Style.EMPTY, 0, 0);
        if (drawn == null || expected == null) {
          problems.add("'" + glyph + "' draws nothing (book " + drawn + ", uniform " + expected + ")");
        } else if (drawn.textureView().isClosed()) {
          problems.add("'" + glyph + "' draws from a closed texture");
        } else if (drawn.textureView() != expected.textureView() || drawn.left() != expected.left() || drawn.top() != expected.top()) {
          problems.add("'" + glyph + "' is not the glyph the uniform font set gives now");
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException("book_font_options: " + when + ", " + problems.size() + " of 94 ASCII book glyph(s) are stale, first: "
                                        + String.join("; ", problems.subList(0, Math.min(5, problems.size()))));
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
      if (japaneseBefore != null) {
        ctx.mc().options.japaneseGlyphVariants().set(japaneseBefore);
        japaneseBefore = null;
        invalidateVanillaFontCaches(ctx);
      }
    }

    /** Checks if the white glyph of the vanilla font (underline, strikethrough, text background) draws from a closed texture */
    private static boolean vanillaEffectClosed(UiTestContext ctx) {
      return ctx.mc().font.provider.effect().createEffect(0, 0, 1, 1, 0, -1, 0, 0).textureView().isClosed();
    }

    /**
     * Vanilla 26.2 bug: {@code FontManager#updateOptions} reloads the font sets in place but its font providers ({@code CachedFontProvider}) keep
     * the white glyph they cached, which only a resource reload invalidates. Afterwards any underlined, struck through or backgrounded text of
     * the vanilla font draws from a closed texture and crashes the frame (here: the HUD in a later scenario). Invalidates them like the reload
     * does, so the scenarios after this one run on a sane font, and fails if the vanilla white glyph still is stale.
     */
    private static void invalidateVanillaFontCaches(UiTestContext ctx) {
      try {
        for (String name : List.of("anyGlyphs", "nonFishyGlyphs")) {
          Field field = FontManager.class.getDeclaredField(name);
          field.setAccessible(true);
          Object provider = field.get(ctx.mc().fontManager);
          Method invalidate = provider.getClass().getDeclaredMethod("invalidate");
          invalidate.setAccessible(true);
          invalidate.invoke(provider);
        }
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException("book_font_options: cannot invalidate the vanilla font caches", e);
      }
      if (vanillaEffectClosed(ctx)) {
        throw new IllegalStateException("book_font_options: the vanilla font white glyph still draws from a closed texture after invalidating its cache");
      }
    }
  }

  /** No GUI: asserts the JEI runtime cleanup left no modifier crystal / creative slot item entries. */
  private static class JeiItemListCleanupScenario implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("jei_item_list_cleanup");
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI);
    }

    @Override
    public void prepare(UiTestContext ctx) { /* nothing to build */ }

    @Override
    public void open(UiTestContext ctx) {
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
      }
      // both items are shown through the modifier ingredient type instead of as item stacks, so the
      // runtime cleanup must leave no entry of either item: filled variants come from the creative
      // tabs, blank ones from JEI's ShowHiddenItems registry pass
      List<ItemStack> leftovers = runtime.getIngredientManager().getAllItemStacks().stream()
        .filter(stack -> stack.is(TinkerModifiers.modifierCrystal.asItem()) || stack.is(TinkerModifiers.creativeSlotItem.asItem()))
        .toList();
      if (!leftovers.isEmpty()) {
        throw new IllegalStateException("JEI item list still contains " + leftovers.size() + " hidden-item entries, first: " + leftovers.get(0));
      }
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /**
   * No GUI: asks every Tinkers JEI category with hover tooltips for its tooltip at a point inside each tooltip area and at one outside,
   * through {@link IRecipeCategory#getTooltip(ITooltipBuilder, Object, IRecipeSlotsView, double, double)} as JEI's recipe layout does,
   * and checks the exact lines (cooling time, ore, cast kept/consumed, pattern consumed, anvil, incremental/free modifiers, worktable
   * description). Pins the tooltips across the move off JEI's deprecated {@code getTooltipStrings}. Also checks the tooltip of each Tinkers and
   * Mantle ingredient renderer through the overload JEI 27 calls, pinning the move off the deprecated {@code getTooltip(T, TooltipFlag)}.
   */
  private static class JeiCategoryTooltipsScenario implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("jei_category_tooltips");
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI);
    }

    @Override
    public void prepare(UiTestContext ctx) { /* nothing to build */ }

    @Override
    public void open(UiTestContext ctx) {
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
      }
      IRecipeManager recipes = runtime.getRecipeManager();

      // melting: ore marker, cooling time over the arrow
      MeltingRecipe melting = prefer(recipes, TConstructJEIConstants.MELTING, recipe -> recipe.getOreType() != null);
      check(runtime, TConstructJEIConstants.MELTING, melting, 90, 35, melting.getOreType() != null ? List.of(Component.translatable(jeiKey("melting.ore"))) : List.of());
      check(runtime, TConstructJEIConstants.MELTING, melting, 60, 20, List.of(Component.translatable(jeiKey("melting.time"), melting.getTime() / 4)));
      check(runtime, TConstructJEIConstants.MELTING, melting, 2, 2, List.of());
      // casting: cast kept or consumed
      IDisplayableCastingRecipe cast = prefer(recipes, TConstructJEIConstants.CASTING_TABLE, IDisplayableCastingRecipe::hasCast);
      check(runtime, TConstructJEIConstants.CASTING_TABLE, cast, 65, 42,
            cast.hasCast() ? List.of(Component.translatable(jeiKey(cast.isConsumed() ? "casting.cast_consumed" : "casting.cast_kept"))) : List.of());
      check(runtime, TConstructJEIConstants.CASTING_TABLE, cast, 110, 2, List.of());
      // molding: consumed pattern (Tinkers' own recipes keep their patterns, so this may only check the empty case)
      MoldingRecipe molding = prefer(recipes, TConstructJEIConstants.MOLDING, recipe -> recipe.isPatternConsumed() && recipe.getPattern() != null && !recipe.getPattern().isEmpty());
      check(runtime, TConstructJEIConstants.MOLDING, molding, 55, 10, molding.isPatternConsumed() && molding.getPattern() != null && !molding.getPattern().isEmpty()
                                                                   ? List.of(Component.translatable(jeiKey("molding.pattern_consumed"))) : List.of());
      check(runtime, TConstructJEIConstants.MOLDING, molding, 2, 50, List.of());
      // tool building: anvil requirement
      ToolBuildingRecipe tool = prefer(recipes, TConstructJEIConstants.TOOL_BUILDING, ToolBuildingRecipe::requiresAnvil);
      check(runtime, TConstructJEIConstants.TOOL_BUILDING, tool, 80, 48, tool.requiresAnvil() ? List.of(Component.translatable(jeiKey("tinkering.tool_building.anvil"))) : List.of());
      check(runtime, TConstructJEIConstants.TOOL_BUILDING, tool, 2, 2, List.of());
      // modifiers: incremental marker, free slot marker
      IDisplayModifierRecipe incremental = prefer(recipes, TConstructJEIConstants.MODIFIERS, IDisplayModifierRecipe::isIncremental);
      check(runtime, TConstructJEIConstants.MODIFIERS, incremental, 85, 61, incremental.isIncremental() ? List.of(Component.translatable(jeiKey("modifiers.incremental"))) : List.of());
      IDisplayModifierRecipe free = prefer(recipes, TConstructJEIConstants.MODIFIERS, recipe -> recipe.getSlots() == null);
      check(runtime, TConstructJEIConstants.MODIFIERS, free, 110, 60, free.getSlots() == null ? List.of(Component.translatable(jeiKey("modifiers.free"))) : List.of());
      check(runtime, TConstructJEIConstants.MODIFIERS, free, 120, 2, List.of());
      // worktable: description along the top
      IModifierWorktableRecipe worktable = prefer(recipes, TConstructJEIConstants.MODIFIER_WORKTABLE, recipe -> true);
      check(runtime, TConstructJEIConstants.MODIFIER_WORKTABLE, worktable, 30, 5, List.of(worktable.getDescription(null)));
      check(runtime, TConstructJEIConstants.MODIFIER_WORKTABLE, worktable, 30, 30, List.of());

      // ingredient renderers: the tooltip overload JEI 27 calls (builder + tooltip context) must reach each renderer's lines
      checkIngredient(new EntityIngredientRenderer(16), new EntityIngredient.EntityInput(EntityTypes.PIG), List.of(EntityTypes.PIG.getDescription()));
      Pattern pattern = new Pattern(TConstruct.getResource("pick_head"));
      checkIngredient(PatternIngredientRenderer.INSTANCE, pattern, List.of(pattern.getDisplayName()));
      checkIngredient(SlotIngredientRenderer.INGREDIENT, new SlotCount(SlotType.UPGRADE, 1), List.of(Component.translatable(jeiKey("modifier_slot.ingredient"), SlotType.UPGRADE.getDisplayName())));
      checkIngredient(SlotIngredientRenderer.INPUT, new SlotCount(SlotType.UPGRADE, 2), List.of(Component.translatable(jeiKey("modifiers.slots"), 2, SlotType.UPGRADE.getDisplayName())));
      checkIngredient(SlotIngredientRenderer.OUTPUT, new SlotCount(SlotType.UPGRADE, 1), List.of(SlotType.UPGRADE.format(1)));
      Modifier modifier = TinkerModifiers.ambidextrous.get();
      checkIngredient(new ModifierIngredientRenderer(100, 10), new ModifierEntry(modifier, 1), modifier.getDescriptionList(1));
      List<Component> bookmark = new ArrayList<>();
      bookmark.add(Component.translatable("jei.tconstruct.modifier_ingredient", Component.translatable(modifier.getTranslationKey())));
      bookmark.addAll(modifier.getDescriptionList());
      checkIngredient(ModifierBookmarkIngredientRenderer.INSTANCE, new ModifierEntry(modifier, 1), bookmark);
    }

    /** Collects an ingredient tooltip as JEI 27 does (the builder overload with a tooltip context, normal flag) and compares it to the expected lines */
    private static <T> void checkIngredient(IIngredientRenderer<T> renderer, T ingredient, List<Component> expected) {
      List<Object> lines = new ArrayList<>();
      Minecraft mc = Minecraft.getInstance();
      renderer.getTooltip(recordingTooltip(lines, renderer.getClass().getSimpleName()), ingredient, Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
      if (!lines.equals(expected)) {
        throw new IllegalStateException(renderer.getClass().getSimpleName() + " tooltip of " + ingredient + ": expected " + expected + " but got " + lines);
      }
    }

    /** A tooltip builder recording the lines; a proxy rather than an implementation, so nothing overrides the builder's deprecated legacy methods */
    private static ITooltipBuilder recordingTooltip(List<Object> lines, String user) {
      return (ITooltipBuilder) Proxy.newProxyInstance(ITooltipBuilder.class.getClassLoader(), new Class<?>[] {ITooltipBuilder.class}, (proxy, method, args) -> {
        switch (method.getName()) {
          case "add" -> lines.add(args[0]);
          case "addAll" -> lines.addAll((Collection<?>) args[0]);
          default -> throw new UnsupportedOperationException("tooltip builder method " + method.getName() + " used by " + user);
        }
        return null;
      });
    }

    private static String jeiKey(String path) {
      return TConstruct.makeTranslationKey("jei", path);
    }

    /** Gets the first recipe matching the predicate, the one whose tooltip has lines, or the first recipe if none does */
    private static <T> T prefer(IRecipeManager recipes, IRecipeType<T> type, Predicate<T> predicate) {
      List<T> all = recipes.createRecipeLookup(type).get().toList();
      if (all.isEmpty()) {
        throw new IllegalStateException("JEI category " + type.getUid() + " has no recipes");
      }
      return all.stream().filter(predicate).findFirst().orElse(all.get(0));
    }

    /** Collects the tooltip of the category at the given point and compares it to the expected lines */
    private static <T> void check(IJeiRuntime runtime, IRecipeType<T> type, T recipe, double mouseX, double mouseY, List<Component> expected) {
      IRecipeManager recipes = runtime.getRecipeManager();
      IRecipeCategory<T> category = recipes.getRecipeCategory(type);
      List<Object> lines = new ArrayList<>();
      ITooltipBuilder tooltip = recordingTooltip(lines, type.getUid().toString());
      IRecipeSlotsView slots = recipes.createRecipeLayoutDrawable(category, recipe, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
        .map(IRecipeLayoutDrawable::getRecipeSlotsView).orElseThrow(() -> new IllegalStateException("JEI could not lay out a " + type.getUid() + " recipe"));
      category.getTooltip(tooltip, recipe, slots, mouseX, mouseY);
      if (!lines.equals(expected)) {
        throw new IllegalStateException(type.getUid() + " tooltip at " + mouseX + ", " + mouseY + ": expected " + expected + " but got " + lines);
      }
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /**
   * No GUI: Mantle's cooking result recipes ({@code mantle:smelting} and co.) give vanilla a barrier as their result template, as 26.1
   * rejects an empty one, and show their {@link ItemOutput} through {@code assemble}/{@code display} instead. Lays out one recipe of each kind
   * in JEI's vanilla cooking category and checks that no slot shows the barrier (JEI 29 reads {@code display()}, whose result slot stays
   * empty as in 1.21.11) and that the input slot shows the ingredient. Control first: a plain vanilla smelting recipe with a barrier result
   * must show it, so the check does see results.
   */
  private static class JeiMantleCookingScenario implements UiTestScenario {
    private static final String NAME = "jei_mantle_cooking_no_barrier";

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
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
      }
      Ingredient input = Ingredient.of(Items.RAW_IRON);
      ItemOutput result = ItemOutput.fromItem(Items.IRON_INGOT);
      AbstractCookingRecipe.CookingBookInfo book = new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, "");
      SmeltingRecipe control = new SmeltingRecipe(new Recipe.CommonInfo(true), book, input, new ItemStackTemplate(Items.BARRIER), 0.1f, 200);
      if (shownItems(layOut(runtime, RecipeTypes.SMELTING, control), null).noneMatch(stack -> stack.is(Items.BARRIER))) {
        throw new IllegalStateException(NAME + ": control failed, JEI does not show the barrier result of a plain smelting recipe");
      }
      check(runtime, RecipeTypes.SMELTING, new SmeltingResultRecipe("", CookingBookCategory.MISC, input, result, 0.1f, 200));
      check(runtime, RecipeTypes.BLASTING, new BlastingResultRecipe("", CookingBookCategory.MISC, input, result, 0.1f, 100));
      check(runtime, RecipeTypes.SMOKING, new SmokingResultRecipe("", CookingBookCategory.MISC, input, result, 0.1f, 100));
      check(runtime, RecipeTypes.CAMPFIRE_COOKING, new CampfireResultRecipe("", CookingBookCategory.MISC, input, result, 0.1f, 600));
    }

    /** Lays out the recipe, then fails if any slot shows the barrier or the input slot misses the raw iron */
    private static <R extends Recipe<?>> void check(IJeiRuntime runtime, IRecipeType<RecipeHolder<R>> type, R recipe) {
      IRecipeSlotsView slots = layOut(runtime, type, recipe);
      List<ItemStack> barriers = shownItems(slots, null).filter(stack -> stack.is(Items.BARRIER)).toList();
      if (!barriers.isEmpty()) {
        throw new IllegalStateException(NAME + ": JEI shows the placeholder barrier for a " + recipe.getClass().getSimpleName() + " in " + type.getUid());
      }
      if (shownItems(slots, RecipeIngredientRole.INPUT).noneMatch(stack -> stack.is(Items.RAW_IRON))) {
        throw new IllegalStateException(NAME + ": JEI does not show the raw iron input of a " + recipe.getClass().getSimpleName() + " in " + type.getUid());
      }
    }

    /** Lays the recipe out in the category of the type, as the recipes GUI would */
    private static <R extends Recipe<?>> IRecipeSlotsView layOut(IJeiRuntime runtime, IRecipeType<RecipeHolder<R>> type, R recipe) {
      IRecipeManager recipes = runtime.getRecipeManager();
      RecipeHolder<R> holder = new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, TConstruct.getResource("uitest/" + type.getUid().getPath())), recipe);
      return recipes.createRecipeLayoutDrawable(recipes.getRecipeCategory(type), holder, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
        .map(IRecipeLayoutDrawable::getRecipeSlotsView)
        .orElseThrow(() -> new IllegalStateException(NAME + ": JEI could not lay out a " + recipe.getClass().getSimpleName() + " in " + type.getUid()));
    }

    /** Every item stack of the slots with the role, or of all slots if null */
    private static java.util.stream.Stream<ItemStack> shownItems(IRecipeSlotsView slots, @Nullable RecipeIngredientRole role) {
      return (role == null ? slots.getSlotViews() : slots.getSlotViews(role)).stream().flatMap(IRecipeSlotView::getItemStacks);
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /**
   * Opens the JEI recipes GUI on one Tinkers recipe category and captures its first page. Fails when the runtime is missing,
   * the category is not registered, no recipe of the type matches {@code mustShow} (any recipe by default), a recipe does not
   * lay out, or the recipes GUI did not open. The mouse is parked in the corner every tick while
   * open, so no hover tooltip covers the recipes.
   * The JEI recipe types are only named in this class, not in {@link TinkerUiTestScenarios}: FML loads that {@code @EventBusSubscriber}
   * class without JEI installed too, and a JEI type in its methods fails mod construction ({@code OptionalModReferenceTest}).
   */
  private static class JeiCategoryScenario<T> implements UiTestScenario {
    private final String name;
    private final IRecipeType<T> type;
    private final String mustShowDescription;
    /** A recipe JEI must list, e.g. one kind the category dropped before (JEI only logs recipes that fail to lay out) */
    private final Predicate<T> mustShow;
    /**
     * Fluids of a casting recipe, to check the recipes JEI hides: since JEI 27 a recipe whose focus linked slots only show
     * hidden ingredients is hidden, so only recipes showing just {@link JEIPlugin#getRemovedFluids()} or fluids tagged
     * {@link TinkerTags.Fluids#HIDDEN_IN_RECIPE_VIEWERS} may be hidden. Null skips the check.
     */
    @Nullable
    private final Function<T, List<FluidStack>> castingFluids;
    /** Minimum number of recipes the recipes GUI must list, when {@link #castingFluids} is set */
    private final int minVisible;
    /** If true, part of the smoke set, see {@link #smoke()} */
    private boolean smoke = false;
    /** Re-parks every tick: a recentering cursor event from opening the screen may land after open() */
    private final Consumer<ClientTickEvent.Post> mouseParker = event -> new UiTestContext(Minecraft.getInstance()).parkMouse();
    /** Entity ingredients that had failed to draw before {@link #open}, failures of earlier scenes */
    private Set<EntityType<?>> failedBefore = Set.of();
    /** Entity ingredients a category scenario failed for, the rest is left to the {@link #JEI_ENTITY_CHECK} final check */
    static final Set<EntityType<?>> BLAMED_ENTITIES = new HashSet<>();

    private JeiCategoryScenario(String name, IRecipeType<T> type, String mustShowDescription, Predicate<T> mustShow,
                                @Nullable Function<T, List<FluidStack>> castingFluids, int minVisible) {
      this.name = name;
      this.type = type;
      this.mustShowDescription = mustShowDescription;
      this.mustShow = mustShow;
      this.castingFluids = castingFluids;
      this.minVisible = minVisible;
    }

    private JeiCategoryScenario(String name, IRecipeType<T> type, String mustShowDescription, Predicate<T> mustShow) {
      this(name, type, mustShowDescription, mustShow, null, 0);
    }

    private JeiCategoryScenario(String name, IRecipeType<T> type, Function<T, List<FluidStack>> castingFluids, int minVisible) {
      this(name, type, "any recipe", recipe -> true, castingFluids, minVisible);
    }

    private JeiCategoryScenario(String name, IRecipeType<T> type) {
      this(name, type, "any recipe", recipe -> true);
    }

    /** Also tags this category as part of the smoke set */
    private JeiCategoryScenario<T> smoke() {
      this.smoke = true;
      return this;
    }

    /** The melting category scenario, part of the smoke set */
    static JeiCategoryScenario<?> melting() {
      return new JeiCategoryScenario<>("melting", TConstructJEIConstants.MELTING).smoke();
    }

    /** Registers every other Tinkers JEI category (JEIPlugin#registerCategories), see {@link #melting()} */
    static void registerOthers(Consumer<UiTestScenario> register) {
      // 1.21.10 (JEI 26) listed all 1859 table / 1016 basin display recipes; JEI 27 hides the ones only showing hidden fluids
      // (container filling with 30 absent compat or tag-hidden fluids: 120 table, 300 basin; variantless potion: 4 table, 10 basin)
      register.accept(new JeiCategoryScenario<>("casting_table", TConstructJEIConstants.CASTING_TABLE, IDisplayableCastingRecipe::getFluids, 1735));
      register.accept(new JeiCategoryScenario<>("casting_basin", TConstructJEIConstants.CASTING_BASIN, IDisplayableCastingRecipe::getFluids, 706));
      // patternless (pick up) molding recipes have a null pattern, which the category used to NPE on
      register.accept(new JeiCategoryScenario<>("molding", TConstructJEIConstants.MOLDING, "a recipe without pattern", recipe -> recipe.getPattern() == null));
      register.accept(new JeiCategoryScenario<>("alloy", TConstructJEIConstants.ALLOY));
      // the generated default recipe is always there, so require a datapack recipe (synced to the client)
      register.accept(new JeiCategoryScenario<>("entity_melting", TConstructJEIConstants.ENTITY_MELTING, "a datapack recipe", recipe -> !(recipe instanceof DefaultEntityMeltingRecipe)));
      register.accept(new JeiCategoryScenario<>("foundry", TConstructJEIConstants.FOUNDRY));
      register.accept(new JeiCategoryScenario<>("modifiers", TConstructJEIConstants.MODIFIERS));
      register.accept(new JeiCategoryScenario<>("severing", TConstructJEIConstants.SEVERING, "the player beheading recipe", recipe -> recipe instanceof PlayerBeheadingRecipe));
      register.accept(new JeiCategoryScenario<>("tool_building", TConstructJEIConstants.TOOL_BUILDING));
      register.accept(new JeiCategoryScenario<>("part_builder", TConstructJEIConstants.PART_BUILDER));
      register.accept(new JeiCategoryScenario<>("worktable", TConstructJEIConstants.MODIFIER_WORKTABLE));
    }

    /** Problem of the {@link #JEI_ENTITY_CHECK} final check: entity ingredients that failed to draw with no category scenario blamed */
    static @Nullable String unblamedEntityFailures() {
      return unblamedFailures(EntityIngredientRenderer.failedEntities(), BLAMED_ENTITIES);
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource("jei_" + name + "_category");
    }

    @Override
    public Set<String> tags() {
      return smoke ? Set.of(JEI, GUI, SMOKE) : Set.of(JEI, GUI);
    }

    @Override
    public void prepare(UiTestContext ctx) { /* nothing to build; JEI's async indexing captures the runtime long before the JEI scenarios */ }

    @Override
    public void open(UiTestContext ctx) {
      failedBefore = Set.copyOf(EntityIngredientRenderer.failedEntities());
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
      }
      IRecipeManager recipes = runtime.getRecipeManager();
      // throws if the category was never registered
      Objects.requireNonNull(recipes.getRecipeCategory(type), () -> "no JEI category for " + type.getUid());
      if (recipes.createRecipeLookup(type).get().noneMatch(mustShow)) {
        throw new IllegalStateException("JEI category " + type.getUid() + " is missing " + mustShowDescription);
      }
      if (castingFluids != null) {
        checkHiddenRecipes(recipes, castingFluids);
      }
      // JEI keeps a recipe whose setRecipe throws, but only logs "Found a broken recipe": its ingredients after the throw are never indexed and
      // its layout fails, so the recipes GUI skips it. 1.21.11 broke the entity melting and severing recipes of an entity without spawn egg this
      // way (e.g. the player), as JEI 27 checks the entity/egg focus link sizes
      IRecipeCategory<T> category = recipes.getRecipeCategory(type);
      IFocusGroup noFocus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
      // JEI gives no layout for a casting recipe of a removed fluid either, those are hidden (checkHiddenRecipes)
      IRecipeLookup<T> lookup = recipes.createRecipeLookup(type);
      List<T> broken = (castingFluids == null ? lookup.includeHidden() : lookup).get()
        .filter(recipe -> recipes.createRecipeLayoutDrawable(category, recipe, noFocus).isEmpty())
        .toList();
      if (!broken.isEmpty()) {
        throw new IllegalStateException("JEI could not lay out " + broken.size() + " " + type.getUid() + " recipe(s), see the log for a broken recipe, first: " + broken.get(0));
      }
      runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(type));
      ctx.parkMouse();
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, mouseParker);
    }

    /** Fails when JEI lists fewer than {@link #minVisible} recipes, or hides a recipe showing any fluid the plugin did not remove */
    private void checkHiddenRecipes(IRecipeManager recipes, Function<T, List<FluidStack>> fluids) {
      Set<T> visible = Collections.newSetFromMap(new IdentityHashMap<>());
      recipes.createRecipeLookup(type).get().forEach(visible::add);
      if (visible.size() < minVisible) {
        throw new IllegalStateException("JEI category " + type.getUid() + " lists " + visible.size() + " recipes, expected at least " + minVisible);
      }
      // fluids removed at runtime or hidden by tag; the variantless potion fluid is removed, but a potion variant has contents
      Set<Fluid> removed = JEIPlugin.getRemovedFluids().stream().map(FluidStack::getFluid).collect(Collectors.toSet());
      Predicate<FluidStack> isRemoved = fluid -> fluid.is(TinkerTags.Fluids.HIDDEN_IN_RECIPE_VIEWERS)
                                                 || removed.contains(fluid.getFluid()) && !fluid.has(DataComponents.POTION_CONTENTS);
      List<T> wronglyHidden = recipes.createRecipeLookup(type).includeHidden().get()
        .filter(recipe -> !visible.contains(recipe))
        .filter(recipe -> fluids.apply(recipe).isEmpty() || !fluids.apply(recipe).stream().allMatch(isRemoved))
        .toList();
      if (!wronglyHidden.isEmpty()) {
        throw new IllegalStateException("JEI category " + type.getUid() + " hides " + wronglyHidden.size() + " recipe(s) showing fluids that are not removed, first fluids: "
                                        + fluids.apply(wronglyHidden.get(0)).stream().map(fluid -> fluid.getFluid() + " " + fluid.getComponentsPatch()).toList());
      }
    }

    @Override
    public int settleTicks() {
      return 30; // recipe layouts/item renders settle
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof IRecipesGui)) {
        throw new IllegalStateException(id().getPath() + " expected the JEI recipes GUI at capture, found " + ctx.screen());
      }
      // an entity ingredient that throws while drawing only logs and turns into the fallback egg (26.2: entities without an id); the set
      // only grows (a failed type is never drawn again), so the types added since open() are the ones this category failed to draw
      List<EntityType<?>> failed = EntityIngredientRenderer.failedEntities().stream().filter(type -> !failedBefore.contains(type)).toList();
      if (!failed.isEmpty()) {
        BLAMED_ENTITIES.addAll(failed);
        throw new IllegalStateException(id().getPath() + ": JEI entity ingredients failed to draw (fallback egg shown): " + failed);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(mouseParker);
      ctx.setScreen(null);
    }
  }

  /**
   * Opens "Mighty Smelting" on the smeltery structure page and captures the 3D multiblock preview, drawn by Mantle's
   * {@code StructurePiPRenderer} as a picture-in-picture with absolute bounds.
   */
  private static class BookStructureScenario implements UiTestScenario {
    private static final String PAGE = "smeltery.structure";

    @Override
    public Identifier id() {
      return TConstruct.getResource("book_structure");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, BOOK, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // same deterministic hotbar.0 placement as book_materials_and_you (see its comment)
      ctx.sendCommand("item replace entity @s hotbar.0 with tconstruct:mighty_smelting");
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      InteractionResult result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND)
        .getItem().use(ctx.mc().level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result == InteractionResult.PASS) {
        throw new IllegalStateException("book item use() passed - book screen did not open");
      }
      if (!(ctx.screen() instanceof BookScreen book)) {
        throw new IllegalStateException("expected BookScreen after use(), found " + ctx.screen());
      }
      int page = book.book.findPageNumber(PAGE, book.advancementCache);
      if (page < 0) {
        throw new IllegalStateException("book page " + PAGE + " not found");
      }
      int side = book.openPage(page);
      StructureElement structure = book.getElements(side).stream()
        .filter(StructureElement.class::isInstance).map(StructureElement.class::cast)
        .findFirst().orElseThrow(() -> new IllegalStateException("book page " + PAGE + " has no structure element"));
      if (structure.renderInfo.structureLength == 0 || structure.renderInfo.structureHeight == 0 || structure.renderInfo.structureWidth == 0) {
        throw new IllegalStateException("book page " + PAGE + " has an empty structure");
      }
    }

    @Override
    public int settleTicks() {
      return 40; // book textures/pages lazy-load
    }

    /** Body of the smeltery preview, as fractions of the frame: seared bricks, dark grey where the book page is near white */
    private static final float[] BODY_REGION = {300 / 1280f, 330 / 720f, 440 / 1280f, 440 / 720f};
    private static final IntPredicate SEARED = color -> {
      int max = Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color)));
      int min = Math.min(ARGB.red(color), Math.min(ARGB.green(color), ARGB.blue(color)));
      return max < 170 && max - min < 40;
    };
    /** The copper drains and faucet on the front face (left side of the preview): only visible when the front faces draw over the back ones */
    private static final float[] FRONT_REGION = {195 / 1280f, 370 / 720f, 275 / 1280f, 440 / 720f};
    private static final IntPredicate COPPER = hued(5, 35, 0.4f, 120);

    /**
     * M8 plan R1 guard S1 (reverse-Z in 26.2): the preview is drawn into its own picture-in-picture texture with a depth buffer. A depth clear or test
     * that does not match the projection makes the structure vanish (no seared bricks in the body region) or the back faces draw over the front ones
     * (the copper drains on the front face disappear).
     */
    @Override
    public void close(UiTestContext ctx) {
      try (NativeImage image = ctx.captureFrame()) {
        WornArmorScenario.assertFrameRegion(image, BODY_REGION, "book_structure: smeltery preview body", SEARED);
        int copper = countFrameRegion(image, FRONT_REGION, "book_structure: copper parts on the front face", COPPER);
        if (copper < 150) {
          throw new IllegalStateException("book_structure: only " + copper + " copper pixels on the front face of the preview, the back faces draw over the front ones");
        }
      }
      ctx.setScreen(null);
    }
  }

  /**
   * Fills the crafting station grid, presses the Crafting Tweaks rotate button once the menu is open, captures the rotated
   * grid, and asserts the items moved. The button is pressed from a client tick poller as the menu opens through a server
   * round trip, see {@link StationCollapsedOverlayScenario}.
   */
  private static class CraftingTweaksRotateScenario implements UiTestScenario {
    private final BlockPos pos = SITE.offset(80, 0, 0);
    private final Consumer<ClientTickEvent.Post> poller = this::rotateWhenReady;
    private boolean rotated = false;

    @Override
    public Identifier id() {
      return TConstruct.getResource("crafting_tweaks_rotate");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, STATION, COMPAT);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      rotated = false;
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        level.setBlockAndUpdate(pos, TinkerTables.craftingStation.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof CraftingStationBlockEntity station)) {
          throw new IllegalStateException("Expected crafting station at " + pos + ", found " + level.getBlockEntity(pos));
        }
        // the saved world persists across runs, so reset the whole grid: an L along the top row and left column
        for (int i = 0; i < 9; i++) {
          station.setItem(i, ItemStack.EMPTY);
        }
        station.setItem(0, new ItemStack(Items.STICK));
        station.setItem(1, new ItemStack(Items.COBBLESTONE));
        station.setItem(3, new ItemStack(Items.COBBLESTONE));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    /** Presses rotate on the first tick the menu is open with the grid synced, then self-removes. */
    private void rotateWhenReady(ClientTickEvent.Post event) {
      if (rotated || !(UiTestContext.current().screen() instanceof AbstractContainerScreen<?> screen)
          || !(screen.getMenu() instanceof CraftingStationContainerMenu menu) || !menu.getSlot(0).getItem().is(Items.STICK)) {
        return;
      }
      for (GuiEventListener child : screen.children()) {
        if (child instanceof GuiTweakButton button && button.getTooltipComponents().stream().anyMatch(CraftingTweaksRotateScenario::isRotateTooltip)) {
          // 1.21.9: event based input; a plain left click at the button's corner, no modifiers
          button.onClick(new MouseButtonEvent(button.getX(), button.getY(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
          rotated = true;
          NeoForge.EVENT_BUS.unregister(poller);
          return;
        }
      }
    }

    private static boolean isRotateTooltip(Component component) {
      return component.getContents() instanceof TranslatableContents translatable && "tooltip.craftingtweaks.rotate".equals(translatable.getKey());
    }

    @Override
    public int settleTicks() {
      return 30; // menu round trip + rotate packet + slot sync
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof AbstractContainerScreen<?> screen) || !(screen.getMenu() instanceof CraftingStationContainerMenu menu)) {
        throw new IllegalStateException("crafting_tweaks_rotate expected the crafting station menu at capture, found " + ctx.screen());
      }
      if (!rotated) {
        throw new IllegalStateException("crafting_tweaks_rotate found no Crafting Tweaks rotate button on the crafting station");
      }
      // the stick started in the top left corner; Crafting Tweaks rotates the grid ring one step, any rotation moves it out of slot 0
      int stick = -1;
      for (int i = 0; i < 9; i++) {
        if (menu.getSlot(i).getItem().is(Items.STICK)) {
          stick = i;
        }
      }
      if (stick == -1 || stick == 0) {
        throw new IllegalStateException("crafting_tweaks_rotate expected the stick to leave slot 0, found it in slot " + stick);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller); // still registered if the menu never opened
      ctx.setScreen(null);
    }
  }

  /**
   * Reflow tier: resizes the window to 760x480 (auto GUI scale 2 -> 380x240 GUI px) and opens a lone
   * tinker station, which at 380 GUI resolves to REFLOW with 4 selector columns and narrowed (100px)
   * info panels - guards acceptance #2.
   *
   * Chest-free by design: the tinker station never wires a chest side inventory (only the crafting
   * station, modifier worktable and part builder call addChestSideInventory), so its
   * sideInventoryWidth() is always 0 and an adjacent chest would render nothing here. No screen has
   * both the selector and a chest, so acceptance #4 ("selector reflows around a chest") is impossible
   * as written; its computeLayout math stays covered by the doubleChestEatsSelectorSide unit test.
   */
  private static class StationReflowScenario implements UiTestScenario {
    /** Fresh site clear of the other scenarios' rigs, which occupy SITE +0..+30 on X. */
    private final BlockPos pos = SITE.offset(40, 0, 0);
    private int restoreW = 1280, restoreH = 720;

    @Override
    public Identifier id() {
      return TConstruct.getResource("station_reflow");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, STATION);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      restoreW = ctx.mc().getWindow().getWidth();
      restoreH = ctx.mc().getWindow().getHeight();
      ctx.mc().execute(() -> ctx.mc().getWindow().setWindowed(760, 480));
      // place the station, mirroring BlockGuiScenario: tp beside it, then set the block on the server
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> ctx.serverLevel().setBlockAndUpdate(pos, TinkerTables.tinkerStation.get().defaultBlockState()));
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos); // opens the real station menu via the server, exactly like BlockGuiScenario
    }

    @Override
    public int settleTicks() {
      return 30; // resize + reinit + panel reflow settle
    }

    @Override
    public void close(UiTestContext ctx) {
      // the menu opens through a server round-trip, so assert here (post-settle) rather than in open():
      // fail loudly if the station screen never resolved instead of silently shipping a world screenshot
      if (!(ctx.screen() instanceof TinkerStationScreen)) {
        throw new IllegalStateException("station_reflow expected TinkerStationScreen at capture, found " + ctx.screen());
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.mc().execute(() -> ctx.mc().getWindow().setWindowed(restoreW, restoreH));
    }
  }

  /**
   * Collapsed tier: resizes the window to 640x480 (auto GUI scale 2 -> 320x240 GUI px) and opens a lone
   * tinker station, which at 320 GUI resolves to COLLAPSED - the selector stays at 3 columns but the info
   * panels collapse to two edge tabs (infoPanelWidth 0) and the armor stand is dropped - guards acceptance
   * #3's first half. Same chest-free lone-station setup as {@link StationReflowScenario}, only smaller.
   */
  private static class StationCollapsedScenario implements UiTestScenario {
    /** Fresh site clear of the other station scenarios (reflow sits at +40). */
    private final BlockPos pos = SITE.offset(50, 0, 0);
    private int restoreW = 1280, restoreH = 720;

    @Override
    public Identifier id() {
      return TConstruct.getResource("station_collapsed");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, STATION);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      restoreW = ctx.mc().getWindow().getWidth();
      restoreH = ctx.mc().getWindow().getHeight();
      ctx.mc().execute(() -> ctx.mc().getWindow().setWindowed(640, 480));
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> ctx.serverLevel().setBlockAndUpdate(pos, TinkerTables.tinkerStation.get().defaultBlockState()));
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos); // opens the real station menu via the server, exactly like StationReflowScenario
    }

    @Override
    public int settleTicks() {
      return 30; // resize + reinit + panel reflow settle
    }

    @Override
    public void close(UiTestContext ctx) {
      // same post-settle assert as station_reflow: the menu opens through a server round-trip, so fail loudly
      // here rather than in open() if the station screen never resolved
      if (!(ctx.screen() instanceof TinkerStationScreen)) {
        throw new IllegalStateException("station_collapsed expected TinkerStationScreen at capture, found " + ctx.screen());
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.mc().execute(() -> ctx.mc().getWindow().setWindowed(restoreW, restoreH));
    }
  }

  /**
   * Collapsed tier with an open panel overlay: same 640x480 lone station as {@link StationCollapsedScenario},
   * then pops the tool-info panel as a centered on-demand overlay over the inventory area - guards acceptance
   * #3's second half (the collapsed overlay is legible above the slots).
   *
   * The station menu opens asynchronously (server round-trip), so {@code screen.openOverlay(...)} can't run
   * synchronously in open(); a self-removing {@link ClientTickEvent.Post} poller (mirroring how {@link
   * slimeknights.mantle.client.uitest.UiTestSuite} itself is tick-driven) opens the overlay on the first tick
   * the screen has resolved, well inside the settle window. Chosen over the plan's suggested self-rescheduling
   * {@code mc().execute(...)}: Minecraft drains its whole task queue per frame, so a task that re-queues itself
   * while the screen is still pending would spin within one frame instead of yielding to the network tick.
   */
  private static class StationCollapsedOverlayScenario implements UiTestScenario {
    /** Fresh site clear of the other station scenarios (reflow +40, collapsed +50). */
    private final BlockPos pos = SITE.offset(54, 0, 0);
    private int restoreW = 1280, restoreH = 720;
    /** Set once the resolved screen has had the overlay opened, so the poller stops and won't toggle it back shut. */
    private boolean overlayOpened = false;
    /** Retained so the poller can remove itself once it fires (and as a cleanup() safety net). */
    private final Consumer<ClientTickEvent.Post> overlayPoller = this::openOverlayWhenReady;

    @Override
    public Identifier id() {
      return TConstruct.getResource("station_collapsed_overlay");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, STATION);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      restoreW = ctx.mc().getWindow().getWidth();
      restoreH = ctx.mc().getWindow().getHeight();
      ctx.mc().execute(() -> ctx.mc().getWindow().setWindowed(640, 480));
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> ctx.serverLevel().setBlockAndUpdate(pos, TinkerTables.tinkerStation.get().defaultBlockState()));
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos); // async: the station menu resolves a few ticks later via the server round-trip
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, this.overlayPoller); // so open the overlay from a client-tick poller, not here
    }

    /** Opens the tool-info overlay on the first tick the async station screen has resolved, then self-removes. */
    private void openOverlayWhenReady(ClientTickEvent.Post event) {
      if (this.overlayOpened) {
        return;
      }
      if (UiTestContext.current().screen() instanceof TinkerStationScreen station) {
        station.openOverlay(ToolTableScreen.OverlayPanel.TOOL_INFO);
        this.overlayOpened = true;
        NeoForge.EVENT_BUS.unregister(this.overlayPoller);
      }
    }

    @Override
    public int settleTicks() {
      return 30; // resize + reinit + panel reflow + overlay-open settle
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof TinkerStationScreen station)) {
        throw new IllegalStateException("station_collapsed_overlay expected TinkerStationScreen at capture, found " + ctx.screen());
      }
      // fail loudly if the overlay never opened - otherwise a collapsed-but-no-overlay PNG would still pass the run
      if (station.getOpenOverlay() != ToolTableScreen.OverlayPanel.TOOL_INFO) {
        throw new IllegalStateException("station_collapsed_overlay expected TOOL_INFO overlay open at capture, found " + station.getOpenOverlay());
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(this.overlayPoller); // still registered if the screen never resolved and it never fired
      ctx.setScreen(null);
      ctx.mc().execute(() -> ctx.mc().getWindow().setWindowed(restoreW, restoreH));
    }
  }

  /**
   * No menu: captures the 1.21.5 block-state-level dynamic models in the world - a 3x3 clear glass wall
   * ({@code mantle:connected}: no inner borders when the neighbors connect), a crafting station retextured to dark oak
   * ({@code mantle:retextured}, data from the block entity's model data) and a seared fuel tank filled with lava
   * ({@code tconstruct:tank}).
   */
  private static class DynamicBlockModelsScenario implements UiTestScenario {
    private final BlockPos origin = SITE.offset(90, 0, 0);

    @Override
    public Identifier id() {
      return TConstruct.getResource("dynamic_block_models");
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() - 5) + " " + origin.getY() + " " + origin.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // glass wall to the left of the view
        for (int z = -3; z <= -1; z++) {
          for (int y = 0; y < 3; y++) {
            level.setBlockAndUpdate(origin.offset(0, y, z), TinkerCommons.clearGlass.get().defaultBlockState());
          }
        }
        // retextured table in the middle
        BlockPos table = origin.offset(0, 0, 1);
        level.setBlockAndUpdate(table, TinkerTables.craftingStation.get().defaultBlockState());
        if (level.getBlockEntity(table) instanceof IRetexturedBlockEntity retextured) {
          retextured.updateTexture(BuiltInRegistries.BLOCK.getKey(Blocks.DARK_OAK_PLANKS).toString());
        } else {
          throw new IllegalStateException("Expected a retextured block entity at " + table + ", found " + level.getBlockEntity(table));
        }
        // tank with fluid to the right
        BlockPos tank = origin.offset(0, 0, 3);
        level.setBlockAndUpdate(tank, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, tank, new FluidStack(Fluids.LAVA, 2000));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 30; // block entity data sync + chunk remesh
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.lookAt(origin.offset(0, 1, 0));
    }

    @Override
    public int settleTicks() {
      return 20;
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /**
   * Opens the player inventory with every Tinkers head item in the hotbar/inventory, one held (rendered by the player
   * preview) and one worn, to verify the {@code tconstruct:head} special item model draws the heads instead of nothing.
   * The Tinkers spawn eggs follow the heads, to check their generated textures (missing since 1.21.5 removed the template).
   */
  private static class HeadItemsScenario implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("head_items");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs, without main inventory or player preview
      ctx.sendCommand("gamemode survival");
      ctx.clearInventory();
      TinkerHeadType[] types = TinkerHeadType.values();
      for (int i = 0; i < types.length; i++) {
        String slot = i < 9 ? "hotbar." + i : "inventory." + (i - 9);
        ctx.sendCommand("item replace entity @s " + slot + " with " + BuiltInRegistries.ITEM.getKey(TinkerWorld.headItems.get(types[i])));
      }
      ctx.sendCommand("item replace entity @s armor.head with " + BuiltInRegistries.ITEM.getKey(TinkerWorld.headItems.get(TinkerHeadType.PIGLIN_BRUTE)));
      // spawn eggs after the heads: their generated textures reproduce the tinted pre 1.21.5 template
      for (int i = 0; i < SPAWN_EGGS.size(); i++) {
        ctx.sendCommand("item replace entity @s inventory." + (types.length - 9 + i) + " with " + BuiltInRegistries.ITEM.getKey(SPAWN_EGGS.get(i).asItem()));
      }
    }

    /** Tinkers spawn eggs shown after the heads */
    private static final List<ItemLike> SPAWN_EGGS = List.of(TinkerWorld.skySlimeEntity, TinkerWorld.enderSlimeEntity, TinkerWorld.terracubeEntity);

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      for (ItemLike egg : SPAWN_EGGS) {
        Identifier texture = BuiltInRegistries.ITEM.getKey(egg.asItem()).withPath(path -> "textures/item/" + path + ".png");
        if (ctx.mc().getResourceManager().getResource(texture).isEmpty()) {
          throw new IllegalStateException("missing spawn egg texture " + texture);
        }
      }
      LocalPlayer player = Objects.requireNonNull(ctx.mc().player);
      player.getInventory().setSelectedSlot(0); // hotbar.0 -> the blaze head is held
      ctx.setScreen(new InventoryScreen(player));
      ctx.parkMouse();
    }

    /** Plain slot background: a head icon drawn outside its slot leaves the slot center this color */
    private static final IntPredicate NOT_SLOT = color -> (color & 0xFFFFFF) != 0x8B8B8B;

    /**
     * Each hotbar head must draw over the center of its slot. 26.1 moved the skull flip and centering from the renderer into the item model's
     * transformation; the heads without it drew upside down beside the slot (only an edge showed).
     */
    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof InventoryScreen screen)) {
        throw new IllegalStateException("head_items: the inventory closed before the capture, found " + ctx.screen());
      }
      try (NativeImage image = ctx.captureFrame()) {
        double scale = (double) image.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
        for (int i = 0; i < 9; i++) {
          Slot slot = screen.getMenu().slots.get(InventoryMenu.USE_ROW_SLOT_START + i);
          TrimmedArmorScenario.assertGuiRegion(image, scale, screen, new Rect2i(slot.x + 4, slot.y + 4, 8, 8), "head_items: head in hotbar slot " + i, NOT_SLOT);
        }
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      // here rather than in close() so a failed assert in open() doesn't leave the rest of the suite in survival
      ctx.setScreen(null);
      ctx.clearInventory();
      ctx.sendCommand("gamemode creative");
    }
  }

  /**
   * Opens the player inventory filled with items drawn by the Mantle/Tinkers custom item models (retextured tables, tools,
   * material parts, fluid containers, material blocks, NBT key) to guard the 1.21.6+ GUI item atlas: it caches one icon
   * per model identity, so a custom model that appends no identity shares a slot with every other one (station tabs
   * showed an arrow instead of the table). Asserts each stack has a non-empty identity that is stable across resolves
   * and distinct from the others (including a foil-only and a modifier-only variant), that foil and animated textures
   * mark the slot animated, then captures the inventory for a visual check.
   */
  private static class DynamicItemIconsScenario implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("dynamic_item_icons");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    /** Built fresh per call: once on the server thread for the inventory, once on the client thread for the assert */
    private static List<ItemStack> stacks() {
      ItemStack cobaltPickaxe = new MaterialIdNBT(List.of(MaterialIds.cobalt, MaterialIds.wood, MaterialIds.iron)).updateStack(new ItemStack(TinkerTools.pickaxe));
      // same materials plus a modifier with its own overlay, so only the modifier part of the tool cache key differs
      ToolStack netheritePickaxe = ToolStack.from(cobaltPickaxe.copy());
      netheritePickaxe.addModifier(ModifierIds.netherite, 1);
      // same model variant as the plain iron head, only the foil differs
      ItemStack foilPickHead = TinkerToolParts.pickHead.get().withMaterial(MaterialIds.iron);
      foilPickHead.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
      return List.of(
        new ItemStack(TinkerTables.craftingStation),
        RetexturedHelper.setTexture(new ItemStack(TinkerTables.craftingStation), Blocks.DARK_OAK_PLANKS),
        RetexturedHelper.setTexture(new ItemStack(TinkerTables.tinkerStation), Blocks.BIRCH_PLANKS),
        RetexturedHelper.setTexture(new ItemStack(TinkerTables.partBuilder), Blocks.CRIMSON_PLANKS),
        cobaltPickaxe,
        netheritePickaxe.createStack(),
        // copies: getRenderTool is the one instance JEI and the recipes display, and clearing the inventory shrinks what is in it to air
        TinkerTools.pickaxe.get().getRenderTool().copy(),
        TinkerTools.arrow.get().getRenderTool().copy(),
        TinkerToolParts.pickHead.get().withMaterial(MaterialIds.iron),
        foilPickHead,
        TinkerToolParts.pickHead.get().withMaterial(MaterialIds.cobalt),
        new ItemStack(TinkerFluids.moltenIron.getBucket()),
        CopperCanItem.setFluid(new ItemStack(TinkerSmeltery.copperCan), new FluidStack(Fluids.WATER, FluidValues.BOTTLE)),
        CopperCanItem.setFluid(new ItemStack(TinkerSmeltery.copperCan), new FluidStack(Fluids.LAVA, FluidValues.BOTTLE)),
        new ItemStack(TinkerTables.tinkersAnvil),
        new ItemStack(TinkerModifiers.creativeSlotItem)
      );
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs
      ctx.sendCommand("gamemode survival");
      ctx.runOnServer(() -> {
        Inventory inventory = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst().getInventory();
        inventory.clearContent();
        List<ItemStack> stacks = stacks();
        for (int i = 0; i < stacks.size(); i++) {
          inventory.setItem(i, stacks.get(i));
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      // resolve each stack like GuiGraphicsExtractor#renderItem does, twice: the identity must be stable for the atlas to reuse it
      ItemModelResolver resolver = ctx.mc().getItemModelResolver();
      List<ItemStack> stacks = stacks();
      List<Object> identities = new ArrayList<>();
      for (ItemStack stack : stacks) {
        TrackingItemStackRenderState first = new TrackingItemStackRenderState();
        resolver.updateForTopItem(first, stack, ItemDisplayContext.GUI, ctx.mc().level, ctx.player(), 0);
        TrackingItemStackRenderState second = new TrackingItemStackRenderState();
        resolver.updateForTopItem(second, stack, ItemDisplayContext.GUI, ctx.mc().level, ctx.player(), 0);
        Object identity = first.getModelIdentity();
        if (((List<?>) identity).isEmpty()) {
          throw new IllegalStateException("dynamic_item_icons: " + stack + " has an empty GUI model identity");
        }
        if (!identity.equals(second.getModelIdentity())) {
          throw new IllegalStateException("dynamic_item_icons: " + stack + " GUI model identity is not stable across resolves");
        }
        // glint and the animated molten iron texture must re-render their atlas slot every frame
        if ((stack.hasFoil() || stack.is(TinkerFluids.moltenIron.getBucket())) && !first.isAnimated()) {
          throw new IllegalStateException("dynamic_item_icons: " + stack + " should be animated in the GUI atlas");
        }
        for (int i = 0; i < identities.size(); i++) {
          if (identities.get(i).equals(identity)) {
            throw new IllegalStateException("dynamic_item_icons: " + stack + " shares its GUI model identity with " + stacks.get(i));
          }
        }
        identities.add(identity);
      }
      LocalPlayer player = Objects.requireNonNull(ctx.mc().player);
      ctx.setScreen(new InventoryScreen(player));
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      // here rather than in close() so a failed assert in open() doesn't leave the rest of the suite in survival
      ctx.setScreen(null);
      ctx.clearInventory();
      ctx.sendCommand("gamemode creative");
    }
  }

  /**
   * Gives the player a pickaxe with the pocket modifier holding a few items, filled through the tool's item capability, and uses it in the air:
   * the use opens the tool inventory menu through the server, which needs the tool's {@code Capabilities.Item.ITEM} (never registered from the
   * 1.21.1 port until 1.21.10, M5 decision D-C1). Captures the opened tool inventory screen with its 3 pocket slots.
   */
  private static class ToolInventoryScenario implements UiTestScenario {
    private final BlockPos pos = SITE.offset(80, 0, 0);

    @Override
    public Identifier id() {
      return TConstruct.getResource("tool_inventory");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // look straight up so the use hits the air, not a block
      ctx.sendCommand("tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0 -90");
      ctx.runOnServer(() -> {
        ToolStack tool = ToolStack.createTool(TinkerTools.pickaxe.get(), TinkerTools.pickaxe.get().getToolDefinition(),
          MaterialNBT.of(MaterialVariant.of(MaterialIds.cobalt, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.iron, "")));
        tool.addModifier(ModifierIds.pocket, 1);
        ItemStacksResourceHandler slot = new ItemStacksResourceHandler(1);
        slot.set(0, ItemResource.of(tool.createStack()), 1);
        ResourceHandler<ItemResource> pockets = ItemAccess.forHandlerIndex(slot, 0).getCapability(Capabilities.Item.ITEM);
        if (pockets == null) {
          throw new IllegalStateException("tool_inventory: pickaxe with pockets exposes no item capability");
        }
        try (Transaction tx = Transaction.openRoot()) {
          pockets.insert(0, ItemResource.of(Items.DIAMOND), 5, tx);
          pockets.insert(1, ItemResource.of(Items.TORCH), 32, tx);
          tx.commit();
        }
        Inventory inventory = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst().getInventory();
        inventory.clearContent();
        inventory.setItem(0, slot.getResource(0).toStack());
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      player.getInventory().setSelectedSlot(0);
      // the client side use also sees the capability and sends the use to the server, which opens the menu
      Objects.requireNonNull(ctx.mc().gameMode).useItem(player, InteractionHand.MAIN_HAND);
    }

    @Override
    public int settleTicks() {
      return 20; // server round trip for the menu
    }

    @Override
    public void close(UiTestContext ctx) {
      // the menu opens through the server, so assert after the settle: fail loudly instead of shipping a world screenshot
      if (!(ctx.screen() instanceof ToolContainerScreen screen)) {
        throw new IllegalStateException("tool_inventory expected ToolContainerScreen at capture, found " + ctx.screen());
      }
      int slots = screen.getMenu().getItemHandler().size();
      if (slots != 3) {
        throw new IllegalStateException("tool_inventory expected 3 pocket slots, found " + slots);
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
      // close the menu on the server too: the client screen alone leaves the ToolContainerMenu open, which keeps the tool in the hotbar
      ctx.runOnServer(() -> {
        ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
        player.closeContainer();
        player.getInventory().clearContent();
      });
      ctx.clearInventory();
      // look ahead again: the following screen captures show the world behind them
      ctx.sendCommand("tp @s ~ ~ ~ 0 0");
    }
  }

  /**
   * Opens a survival inventory with trimmed plate armor, worn (player preview) and as items: vanilla trim materials (iron, gold, resin) and a
   * Tinkers one (cobalt). 1.21.11 moved vanilla's {@code trims/items/*_trim_<material>} permutations from the blocks atlas to the items atlas, so
   * {@code TrimModifierModel} looks them up there, and on the blocks atlas for Tinkers materials; without that the item icons fall back to a flat
   * tint of the base texture. Asserts the trim data is on the client stacks and every sprite the item and worn models look up exists (item icons,
   * including an armor specific {@code iron_darker} palette, and not duplicated on the blocks atlas; worn textures on the armor trims atlas under
   * {@code trims/entity/humanoid(_leggings)/}, where vanilla moved them in 1.21.4).
   * <p>
   * Worn armor (M6 Phase 4): Tinkers armor draws through {@code TinkerArmorLayer}, not vanilla's equipment layer, which drew it as iron armor
   * since 1.21.4. Asserts each worn piece has Tinkers' equipment asset (a transparent layer vanilla skips) and an armor renderer whose layers give a material texture and a trim,
   * then after the capture samples the player preview: the copper helmet must be orange and the gold leggings yellow, not grey.
   */
  private static class TrimmedArmorScenario implements UiTestScenario {
    /** One trimmed armor piece: slot, plating/maille material, trim pattern and trim material */
    private record Trim(ArmorType type, MaterialId material, String pattern, String trimMaterial) {
      ItemStack build() {
        ModifiableArmorItem item = TinkerTools.plateArmor.get(type);
        ToolStack tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(MaterialVariant.of(material, ""), MaterialVariant.of(material, "")));
        if (trimMaterial != null) {
          ModifierId trim = TinkerModifiers.trim.getId();
          tool.getPersistentData().putString(TrimModule.materialKey(trim), trimMaterial);
          tool.getPersistentData().putString(TrimModule.patternKey(trim), pattern);
          tool.addModifier(trim, 1);
        }
        return tool.createStack();
      }
    }

    /** Worn: one material per slot */
    private static final List<Trim> WORN = List.of(
      new Trim(ArmorType.HELMET, MaterialIds.copper, "minecraft:sentry", "minecraft:iron"),
      new Trim(ArmorType.CHESTPLATE, MaterialIds.iron, "minecraft:coast", "minecraft:gold"),
      new Trim(ArmorType.LEGGINGS, MaterialIds.gold, "minecraft:dune", "minecraft:resin"),
      new Trim(ArmorType.BOOTS, MaterialIds.iron, "minecraft:wild", "tconstruct:cobalt"));
    /** In the inventory: the worn set rotated through the other slots, iron on iron (vanilla would pick iron_darker), and an untrimmed reference */
    private static final List<Trim> CARRIED = List.of(
      new Trim(ArmorType.HELMET, MaterialIds.iron, "minecraft:sentry", "minecraft:iron"),
      new Trim(ArmorType.HELMET, MaterialIds.iron, "minecraft:sentry", null),
      new Trim(ArmorType.CHESTPLATE, MaterialIds.copper, "minecraft:coast", "minecraft:resin"),
      new Trim(ArmorType.CHESTPLATE, MaterialIds.iron, "minecraft:coast", "tconstruct:cobalt"),
      new Trim(ArmorType.LEGGINGS, MaterialIds.iron, "minecraft:dune", "minecraft:iron"),
      new Trim(ArmorType.LEGGINGS, MaterialIds.copper, "minecraft:dune", "minecraft:gold"),
      new Trim(ArmorType.BOOTS, MaterialIds.gold, "minecraft:wild", "minecraft:resin"),
      new Trim(ArmorType.BOOTS, MaterialIds.copper, "minecraft:wild", "minecraft:iron"));
    /** Vanilla palettes beyond the base ones, which vanilla stitches on the items atlas */
    private static final List<String> EXTRA_PALETTES = List.of("iron_darker", "gold_darker");
    /** Worn helmet region of the player preview in GUI pixels, relative to the inventory corner: front left of the head above the eyes, left of the sentry trim */
    private static final Rect2i HELMET_REGION = new Rect2i(42, 15, 5, 4);
    /** Iron sentry trim on the worn helmet in GUI pixels, relative to the inventory corner: the stripe down the middle of the front */
    private static final Rect2i HELMET_TRIM_REGION = new Rect2i(49, 15, 2, 5);
    /** Worn leggings region of the player preview in GUI pixels, relative to the inventory corner: front of the legs below the dune trim */
    private static final Rect2i LEGGINGS_REGION = new Rect2i(44, 58, 12, 3);
    /** Copper plating: hue 12-16 and saturation 0.48-0.71 as captured; skin tones are mostly above that hue or below that saturation */
    private static final IntPredicate COPPER = hued(5, 18, 0.45f, 110);
    /** Gold plating: hue 45-52 and saturation 0.67-0.84 as captured */
    private static final IntPredicate GOLD = hued(40, 60, 0.5f, 110);

    @Override
    public Identifier id() {
      return TConstruct.getResource("trimmed_armor");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, ARMOR, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs, without main inventory or player preview
      ctx.sendCommand("gamemode survival");
      ctx.runOnServer(() -> {
        ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
        player.getInventory().clearContent();
        for (Trim trim : WORN) {
          player.setItemSlot(trim.type.getSlot(), trim.build());
        }
        for (int i = 0; i < CARRIED.size(); i++) {
          player.getInventory().setItem(9 + i, CARRIED.get(i).build());
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      Registry<TrimMaterial> materials = player.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL);
      Registry<TrimPattern> patterns = player.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN);
      TextureAtlas blocks = ctx.mc().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
      TextureAtlas items = ctx.mc().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS);
      ModifierId trimModifier = TinkerModifiers.trim.getId();
      for (Trim trim : WORN) {
        // the data synced to the client
        ItemStack worn = player.getItemBySlot(trim.type.getSlot());
        ToolStack tool = ToolStack.from(worn);
        String material = tool.getPersistentData().getString(TrimModule.materialKey(trimModifier));
        if (!worn.is(TinkerTools.plateArmor.get(trim.type)) || tool.getModifierLevel(trimModifier) != 1 || !trim.trimMaterial.equals(material)) {
          // read on the server thread
          String serverState = ctx.callOnServer(() -> {
            ServerPlayer server = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
            return "worn " + server.getItemBySlot(trim.type.getSlot()) + ", open menu " + server.containerMenu.getClass().getSimpleName();
          });
          throw new IllegalStateException("trimmed_armor: worn " + trim.type + " lacks its trim, found " + worn + " with material '" + material + "'"
            // a sync problem rather than a data one when the server has it: the server only syncs its open menu, armor lives in the inventory menu
            + " (server: " + serverState + "; client open menu " + player.containerMenu.getClass().getSimpleName() + ")");
        }
        TrimMaterial trimMaterial = materials.getValue(Identifier.parse(trim.trimMaterial));
        TrimPattern pattern = patterns.getValue(Identifier.parse(trim.pattern));
        if (trimMaterial == null || pattern == null) {
          throw new IllegalStateException("trimmed_armor: client registries lack trim material " + trim.trimMaterial + " or pattern " + trim.pattern);
        }
        String suffix = TrimModifierModel.spriteSuffix(trimMaterial);
        // item icon, as TrimModifierModel looks it up: vanilla materials on the items atlas only, Tinkers materials on the blocks atlas
        Identifier icon = Identifier.withDefaultNamespace("trims/items/" + trim.type.getName() + "_trim_" + suffix);
        if (Identifier.parse(trim.trimMaterial).getNamespace().equals("minecraft")) {
          assertSprite(items, icon);
          assertNoSprite(blocks, icon);
        } else {
          assertSprite(blocks, icon);
        }
        // the worn texture, as TrimArmorTextureSupplier looks it up (26.3: the pattern texture recoloured from the material palette)
        Identifier patternAsset = pattern.assetId();
        String armorPath = "trims/entity/" + (trim.type == ArmorType.LEGGINGS ? "humanoid_leggings/" : "humanoid/") + patternAsset.getPath();
        assertPalette(ctx, trimMaterial.paletteId(), patternAsset.withPath(armorPath));
        assertWornRenderer(worn, trim, player.registryAccess());
      }
      for (String palette : EXTRA_PALETTES) {
        Identifier icon = Identifier.withDefaultNamespace("trims/items/helmet_trim_" + palette);
        assertSprite(items, icon);
        assertNoSprite(blocks, icon);
      }
      InventoryScreen screen = new InventoryScreen(player);
      ctx.setScreen(screen);
      // mouse on the center of the player preview, so the player faces the camera
      ctx.moveMouse(screen.leftPos + 50.5, screen.topPos + 43);
    }

    /** Fails unless the worn stack draws through the Tinkers armor layer with a material texture and a trim, instead of a vanilla equipment asset */
    private static void assertWornRenderer(ItemStack worn, Trim trim, RegistryAccess access) {
      Equippable equippable = worn.get(DataComponents.EQUIPPABLE);
      if (equippable == null || !equippable.assetId().equals(Optional.of(ModifiableArmorItem.EQUIPMENT_ASSET))) {
        throw new IllegalStateException("trimmed_armor: worn " + trim.type + " has equipment asset " + (equippable == null ? null : equippable.assetId()) + ", vanilla would draw it instead of the armor model");
      }
      if (!(IClientItemExtensions.of(worn) instanceof ArmorModelDispatcher dispatcher)) {
        throw new IllegalStateException("trimmed_armor: worn " + trim.type + " has no armor model client extensions, nothing draws it");
      }
      TextureType textureType = TextureType.fromSlot(trim.type.getSlot());
      List<ArmorTexture> textures = dispatcher.getModel(worn).layers().stream()
        .map(layer -> layer.getArmorTexture(worn, textureType, access))
        .filter(texture -> texture != ArmorTexture.EMPTY)
        .toList();
      // the plating layer is the material's untinted texture, or a greyscale one tinted by the material's color
      MaterialRenderInfo info = MaterialRenderInfoLoader.INSTANCE.getRenderInfo(trim.material).orElseThrow(() -> new IllegalStateException("trimmed_armor: no render info for " + trim.material));
      Identifier untinted = info.texture();
      if (textures.isEmpty() || !(textures.getFirst() instanceof TintedArmorTexture plating)
          || !(plating.color() == info.vertexColor() || plating.color() == -1 && untinted != null && plating.texture().getPath().endsWith('_' + untinted.getNamespace() + '_' + untinted.getPath() + ".png"))) {
        String found = textures.isEmpty() ? "nothing" : textures.getFirst() instanceof TintedArmorTexture tinted ? tinted.texture() + " #" + Integer.toHexString(tinted.color()) : textures.getFirst().toString();
        throw new IllegalStateException("trimmed_armor: worn " + trim.type + " plating is not the " + trim.material + " texture (color #" + Integer.toHexString(info.vertexColor()) + "), found " + found);
      }
      if (textures.stream().noneMatch(texture -> texture instanceof TrimArmorTexture)) {
        throw new IllegalStateException("trimmed_armor: worn " + trim.type + " lacks a trim texture, layers give " + textures);
      }
    }

    /**
     * Fails unless the trim palette exists and recolours the base palette, and the paletted texture manager gives a real texture for the
     * pattern in it: a missing palette would draw the pattern in the grey base palette, a missing pattern the missing texture (S10).
     */
    private static void assertPalette(UiTestContext ctx, Identifier paletteId, Identifier patternTexture) {
      ResourceManager resources = ctx.mc().getResourceManager();
      Palette palette = loadPalette(resources, paletteId);
      Palette base = loadPalette(resources, Identifier.withDefaultNamespace("trim_base"));
      boolean recoloured = palette.size() != base.size();
      for (int i = 0; !recoloured && i < palette.size(); i++) {
        recoloured = palette.get(i) != base.get(i);
      }
      if (palette.size() != base.size() || !recoloured) {
        throw new IllegalStateException("trimmed_armor: trim palette " + paletteId + " has " + palette.size() + " colors and " + (recoloured ? "differs from" : "equals") + " the " + base.size() + " color trim_base palette");
      }
      PalettedTextureManager.Handle handle = ctx.mc().getPalettedTextureManager().getOrPrepare(patternTexture, paletteId);
      if (MissingTextureAtlasSprite.getLocation().equals(handle.textureLocation())) {
        throw new IllegalStateException("trimmed_armor: no paletted texture for " + patternTexture + " in " + paletteId);
      }
    }

    /** Loads a palette from textures/palettes, failing when it is missing */
    private static Palette loadPalette(ResourceManager resources, Identifier paletteId) {
      Resource resource = resources.getResource(Palette.ID_CONVERTER.idToFile(paletteId)).orElseThrow(() -> new IllegalStateException("trimmed_armor: no trim palette " + paletteId));
      try {
        return Palette.load(resource);
      } catch (IOException e) {
        throw new IllegalStateException("trimmed_armor: cannot read trim palette " + paletteId, e);
      }
    }

    /** Fails if the atlas has no sprite with that name */
    private static void assertSprite(TextureAtlas atlas, Identifier name) {
      if (MissingTextureAtlasSprite.getLocation().equals(atlas.getSprite(name).contents().name())) {
        throw new IllegalStateException("trimmed_armor: atlas " + atlas.location() + " has no sprite " + name);
      }
    }

    /** Fails if the atlas has a sprite with that name, as a sprite defined in two atlases is rejected by future versions */
    private static void assertNoSprite(TextureAtlas atlas, Identifier name) {
      if (atlas.getTextures().containsKey(name)) {
        throw new IllegalStateException("trimmed_armor: atlas " + atlas.location() + " duplicates the sprite " + name);
      }
    }

    @Override
    public void close(UiTestContext ctx) {
      // the frame just captured is still in the main target
      if (ctx.screen() instanceof InventoryScreen screen) {
        try (NativeImage image = ctx.captureFrame()) {
          double scale = (double) image.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
          // the copper plating beside a neutral stripe: grey (vanilla iron) armor fails the first, skin or hair fails at least one of them
          assertGuiRegion(image, scale, screen, HELMET_REGION, "trimmed_armor: worn copper helmet", COPPER);
          assertGuiRegion(image, scale, screen, HELMET_TRIM_REGION, "trimmed_armor: iron trim on the worn helmet", NEUTRAL);
          assertGuiRegion(image, scale, screen, LEGGINGS_REGION, "trimmed_armor: worn gold leggings", GOLD);
        }
      } else {
        throw new IllegalStateException("trimmed_armor: the inventory closed before the capture, found " + ctx.screen());
      }
      ctx.setScreen(null);
    }

    /** Asserts a region of the screen given in GUI pixels relative to the inventory corner, see {@link #assertRegion} */
    private static void assertGuiRegion(NativeImage image, double scale, AbstractContainerScreen<?> screen, Rect2i region, String description, IntPredicate test) {
      assertRegion(image,
        (int) Math.round((screen.leftPos + region.getX()) * scale), (int) Math.round((screen.topPos + region.getY()) * scale),
        (int) Math.round((screen.leftPos + region.getX() + region.getWidth()) * scale), (int) Math.round((screen.topPos + region.getY() + region.getHeight()) * scale),
        description, test);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      // here rather than in close() so a failed assert in open() doesn't leave the rest of the suite in survival
      ctx.setScreen(null);
      ctx.clearInventory();
      ctx.sendCommand("gamemode creative");
    }
  }

  /**
   * No menu: Tinkers armor worn by entities other than the player, drawn by {@code TinkerArmorLayer} on their renderers (M6 Phase 4): an armor
   * stand with the slimeskull (bone skull on skyslime) and slime suit, an armor stand with travelers gear and a zombie with plate armor. Asserts
   * the renderer of each spawned entity has the Tinkers armor layer, then samples the frame: the slime suit and the skull embedded in the
   * slimeskull (tinted with the material render info color) must be teal, the travelers cuirass
   * leather brown and the zombie's plate gold, which the bare stands and zombie are not.
   */
  private static class WornArmorScenario implements UiTestScenario {
    private final BlockPos origin = SITE.offset(100, 0, 0);
    /** Entities spawned by this scenario (on the server thread), removed on cleanup */
    private final List<LivingEntity> spawned = new CopyOnWriteArrayList<>();

    @Override
    public Identifier id() {
      return TConstruct.getResource("worn_armor");
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, ARMOR, RENDER);
    }

    /** Builds an armor piece from the given materials */
    private static ItemStack armor(ModifiableArmorItem item, MaterialId... materials) {
      return ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(Arrays.stream(materials).map(material -> MaterialVariant.of(material, "")).toArray(MaterialVariant[]::new))).createStack();
    }

    /** Equips the four pieces and adds the entity facing the player, west of it */
    private void spawn(ServerLevel level, LivingEntity entity, int z, ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
      entity.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + z + 0.5);
      entity.setYRot(90);
      entity.setYHeadRot(90);
      entity.setYBodyRot(90);
      entity.setItemSlot(EquipmentSlot.HEAD, head);
      entity.setItemSlot(EquipmentSlot.CHEST, chest);
      entity.setItemSlot(EquipmentSlot.LEGS, legs);
      entity.setItemSlot(EquipmentSlot.FEET, feet);
      level.addFreshEntity(entity);
      spawned.add(entity);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() - 4) + " " + origin.getY() + " " + origin.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        EnumObject<ArmorType, ModifiableArmorItem> slime = TinkerTools.slimesuit;
        spawn(level, new ArmorStand(level, 0, 0, 0), -2,
              armor(slime.get(ArmorType.HELMET), MaterialIds.bone, MaterialIds.skyslime), armor(slime.get(ArmorType.CHESTPLATE), MaterialIds.bone, MaterialIds.skyslime),
              armor(slime.get(ArmorType.LEGGINGS), MaterialIds.bone, MaterialIds.skyslime), armor(slime.get(ArmorType.BOOTS), MaterialIds.bone, MaterialIds.skyslime));
        EnumObject<ArmorType, ModifiableArmorItem> travelers = TinkerTools.travelersGear;
        spawn(level, new ArmorStand(level, 0, 0, 0), 0,
              armor(travelers.get(ArmorType.HELMET), MaterialIds.copper, MaterialIds.leather), armor(travelers.get(ArmorType.CHESTPLATE), MaterialIds.copper, MaterialIds.leather),
              armor(travelers.get(ArmorType.LEGGINGS), MaterialIds.copper, MaterialIds.leather), armor(travelers.get(ArmorType.BOOTS), MaterialIds.copper, MaterialIds.leather));
        Zombie zombie = new Zombie(level);
        zombie.addTag(UiTestSuite.ALLOW_MOB_TAG);
        zombie.setNoAi(true);
        zombie.setSilent(true);
        EnumObject<ArmorType, ModifiableArmorItem> plate = TinkerTools.plateArmor;
        spawn(level, zombie, 2,
              armor(plate.get(ArmorType.HELMET), MaterialIds.gold, MaterialIds.gold), armor(plate.get(ArmorType.CHESTPLATE), MaterialIds.gold, MaterialIds.gold),
              armor(plate.get(ArmorType.LEGGINGS), MaterialIds.gold, MaterialIds.gold), armor(plate.get(ArmorType.BOOTS), MaterialIds.gold, MaterialIds.gold));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20; // entity tracking sync
    }

    @Override
    public void open(UiTestContext ctx) {
      ClientLevel level = Objects.requireNonNull(ctx.mc().level);
      if (spawned.size() != 3) {
        throw new IllegalStateException("worn_armor: expected 3 spawned entities, found " + spawned);
      }
      // the client copies of the entities this scenario spawned (the integrated server and client share entity ids)
      for (LivingEntity spawnedEntity : spawned) {
        Entity entity = level.getEntity(spawnedEntity.getId());
        if (entity == null) {
          throw new IllegalStateException("worn_armor: " + spawnedEntity + " is not on the client");
        }
        if (!(ctx.mc().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer<?,?,?> renderer) || renderer.layers.stream().noneMatch(layer -> layer instanceof TinkerArmorLayer)) {
          throw new IllegalStateException("worn_armor: the renderer of " + entity + " lacks the Tinkers armor layer");
        }
      }
      ctx.lookAt(origin.offset(0, 1, 0));
    }

    /** Chest of the slime suit stand, as fractions of the frame: skyslime is dark teal in this light, hue 178-180 and saturation 0.39-0.46 as captured */
    private static final float[] SLIME_REGION = {350 / 1280f, 390 / 720f, 400 / 1280f, 490 / 720f};
    private static final IntPredicate SKYSLIME = hued(165, 195, 0.3f, 40);
    /**
     * Forehead of the skeleton skull embedded in the slimeskull, tinted with the skyslime render info color: teal like the suit. With the
     * render info color byte-swapped (red and blue, 3.12.0 to 3.18.3) it was olive, hue 60-63 and saturation 0.39 as captured.
     */
    private static final float[] SKULL_REGION = {332 / 1280f, 320 / 720f, 392 / 1280f, 329 / 720f};
    /** Leather cuirass of the travelers stand: hue 10-25, saturation from 0.48; the bare stand's oak is about hue 38 */
    private static final float[] TRAVELERS_REGION = {615 / 1280f, 440 / 720f, 645 / 1280f, 500 / 720f};
    private static final IntPredicate LEATHER = hued(0, 25, 0.4f, 30);
    /** Gold chestplate of the zombie: hue 44-58, saturation from 0.61; the bare zombie is green and blue */
    private static final float[] ZOMBIE_REGION = {865 / 1280f, 420 / 720f, 925 / 1280f, 510 / 720f};
    private static final IntPredicate GOLD = hued(40, 60, 0.5f, 60);

    @Override
    public void close(UiTestContext ctx) {
      // the frame just captured is still in the main target
      try (NativeImage image = ctx.captureFrame()) {
        assertFrameRegion(image, SLIME_REGION, "worn_armor: skyslime suit on the armor stand", SKYSLIME);
        assertFrameRegion(image, SKULL_REGION, "worn_armor: skyslime-tinted skull of the slimeskull", SKYSLIME);
        assertFrameRegion(image, TRAVELERS_REGION, "worn_armor: travelers cuirass on the armor stand", LEATHER);
        assertFrameRegion(image, ZOMBIE_REGION, "worn_armor: gold plate on the zombie", GOLD);
      }
    }

    /** Asserts a region given in fractions of the frame, see {@link #assertRegion} */
    private static void assertFrameRegion(NativeImage image, float[] region, String description, IntPredicate test) {
      int width = image.getWidth(), height = image.getHeight();
      assertRegion(image, Math.round(region[0] * width), Math.round(region[1] * height), Math.round(region[2] * width), Math.round(region[3] * height), description, test);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      List<LivingEntity> entities = List.copyOf(spawned);
      spawned.clear();
      ctx.runOnServer(() -> entities.forEach(Entity::discard));
    }
  }

  /**
   * No menu: armor stands with the worn armor layers {@code trimmed_armor} and {@code worn_armor} leave out. From left to right: iron plate with the
   * flow trim in amethyst, iron plate with the bolt trim in redstone, enchanted looking gold plate with the wild trim in Tinkers' cobalt, and
   * enchanted looking travelers gear dyed blue. Asserts the trim or dye color on each chest, and that a trim material whose palette is missing
   * tints the pattern texture in the color of its description ({@code TrimArmorTextureSupplier}).
   */
  private static class WornTrimsScenario implements UiTestScenario {
    private static final String NAME = "worn_armor_trims";
    private static final int DYE = 0x3060E0;
    private final BlockPos origin = SITE.offset(730, 0, 0);
    private final List<LivingEntity> spawned = new CopyOnWriteArrayList<>();

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, ARMOR, RENDER);
    }

    /** Adds an armor stand facing the player with the four pieces of the armor set, each edited by the consumer */
    private void spawn(ServerLevel level, int z, EnumObject<ArmorType, ModifiableArmorItem> set, MaterialId first, MaterialId second, Consumer<ToolStack> edit) {
      ArmorStand stand = new ArmorStand(level, 0, 0, 0);
      stand.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + z + 0.5);
      stand.setYRot(90);
      stand.setYHeadRot(90);
      stand.setYBodyRot(90);
      for (ArmorType type : List.of(ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS)) {
        ModifiableArmorItem item = set.get(type);
        ToolStack tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(MaterialVariant.of(first, ""), MaterialVariant.of(second, "")));
        edit.accept(tool);
        stand.setItemSlot(type.getSlot(), tool.createStack());
      }
      level.addFreshEntity(stand);
      spawned.add(stand);
    }

    /** Adds the trim modifier with the given pattern and material */
    private static void trim(ToolStack tool, String pattern, String material) {
      ModifierId trim = TinkerModifiers.trim.getId();
      tool.getPersistentData().putString(TrimModule.materialKey(trim), material);
      tool.getPersistentData().putString(TrimModule.patternKey(trim), pattern);
      tool.addModifier(trim, 1);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.setHudHidden(true);
      ctx.sendCommand("tp @s " + (origin.getX() - 3.5) + " " + origin.getY() + " " + (origin.getZ() + 0.5));
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // a gray wall behind the stands: the sky is the blue of two of the checks
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(2, 0, -7), origin.offset(2, 5, 7))) {
          level.setBlockAndUpdate(pos, Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState());
        }
        spawn(level, -3, TinkerTools.plateArmor, MaterialIds.iron, MaterialIds.iron, tool -> trim(tool, "minecraft:flow", "minecraft:amethyst"));
        spawn(level, -1, TinkerTools.plateArmor, MaterialIds.iron, MaterialIds.iron, tool -> trim(tool, "minecraft:bolt", "minecraft:redstone"));
        spawn(level, 1, TinkerTools.plateArmor, MaterialIds.gold, MaterialIds.gold, tool -> {
          trim(tool, "minecraft:wild", "tconstruct:cobalt");
          tool.addModifier(ModifierIds.shiny, 1);
        });
        spawn(level, 3, TinkerTools.travelersGear, MaterialIds.copper, MaterialIds.leather, tool -> {
          tool.getPersistentData().putInt(TinkerModifiers.dyed.getId().getLocation(), DYE);
          tool.addModifier(TinkerModifiers.dyed.getId(), 1);
          tool.addModifier(ModifierIds.shiny, 1);
        });
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20; // entity tracking sync
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.lookAt(origin.offset(0, 1, 0));
      assertMissingPalette(ctx);
    }

    /** A trim material without palette, as a third party material missing its texture, must tint the pattern texture instead of drawing it grey */
    private static void assertMissingPalette(UiTestContext ctx) {
      Registry<TrimPattern> patterns = ctx.player().registryAccess().lookupOrThrow(Registries.TRIM_PATTERN);
      MappedRegistry<TrimMaterial> materials = new MappedRegistry<>(Registries.TRIM_MATERIAL, Lifecycle.stable());
      Identifier id = TConstruct.getResource("uitest_no_palette");
      Registry.register(materials, id, new TrimMaterial(id, Component.literal("No palette").withColor(0x12AB34)));
      ItemStack stack = new ItemStack(TinkerTools.plateArmor.get(ArmorType.CHESTPLATE));
      ToolStack tool = ToolStack.from(stack);
      trim(tool, "minecraft:flow", id.toString());
      ArmorTexture texture = TrimArmorTextureSupplier.INSTANCE.getArmorTexture(tool.createStack(), TextureType.ARMOR, new RegistryAccess.ImmutableRegistryAccess(List.of(patterns, materials)));
      if (!(texture instanceof TintedArmorTexture tinted) || tinted.color() != 0xFF12AB34 || ctx.mc().getResourceManager().getResource(tinted.texture()).isEmpty()) {
        throw new IllegalStateException(NAME + ": a trim material without palette must tint an existing pattern texture with #12AB34, found "
                                        + (texture instanceof TintedArmorTexture tinted ? tinted.texture() + " #" + Integer.toHexString(tinted.color()) : texture));
      }
    }

    /** Chest of each stand as fractions of the frame, left to right */
    private static final float[][] CHESTS = {
      {0.10f, 0.45f, 0.25f, 0.75f}, {0.33f, 0.45f, 0.45f, 0.75f}, {0.55f, 0.45f, 0.67f, 0.75f}, {0.75f, 0.45f, 0.90f, 0.75f}};

    @Override
    public void close(UiTestContext ctx) {
      try (NativeImage image = ctx.captureFrame()) {
        List<String> problems = new ArrayList<>();
        checkColor(image, 0, "amethyst flow trim", hued(260, 300, 0.3f, 60), problems);
        checkColor(image, 1, "redstone bolt trim", hued(345, 360, 0.6f, 60).or(hued(0, 8, 0.6f, 60)), problems);
        checkColor(image, 2, "cobalt wild trim on gold", hued(200, 245, 0.4f, 60), problems);
        checkColor(image, 3, "blue dyed travelers gear", hued(210, 260, 0.4f, 40), problems);
        if (!problems.isEmpty()) {
          throw new IllegalStateException(NAME + ": " + String.join("; ", problems));
        }
      }
    }

    private static final int MIN_PIXELS = 300;

    /** Counts the pixels of the color on the chest */
    private static void checkColor(NativeImage image, int chest, String description, IntPredicate color, List<String> problems) {
      int matching = countFrameRegion(image, CHESTS[chest], NAME + ": " + description, color);
      if (matching < MIN_PIXELS) {
        problems.add(description + " missing, " + matching + " pixels (expected at least " + MIN_PIXELS + ")");
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
      List<LivingEntity> entities = List.copyOf(spawned);
      spawned.clear();
      ctx.runOnServer(() -> entities.forEach(Entity::discard));
    }
  }

  /**
   * Draws a grid of item models and modifier icons whose atlas lookups the 1.21.11 items/blocks atlas split changed: the copper can and a tank
   * (fluid container models, one layer per atlas), material-less parts (the base part texture), molten fluid buckets, and modifier icons made of
   * {@code minecraft:item/...} textures (now on the items atlas) over Tinkers {@code gui/modifiers} frames (blocks atlas). Asserts each icon
   * texture resolves like a model texture (26.1: atlas-free {@code Material}, blocks then items atlas), then captures the grid on a plain screen.
   */
  private static class ItemAtlasGridScenario implements UiTestScenario {
    /** Modifiers whose icons start with a vanilla item texture, see {@code tinkering/modifier_icons.json} */
    private static final List<ModifierId> ICON_MODIFIERS = List.of(ModifierIds.soulbound, ModifierIds.diamond, ModifierIds.emerald, ModifierIds.netherite, TinkerModifiers.overslime.getId());

    private static List<ItemStack> stacks() {
      return List.of(
        new ItemStack(TinkerSmeltery.copperCan),
        CopperCanItem.setFluid(new ItemStack(TinkerSmeltery.copperCan), new FluidStack(Fluids.WATER, FluidValues.BOTTLE)),
        CopperCanItem.setFluid(new ItemStack(TinkerSmeltery.copperCan), new FluidStack(TinkerFluids.moltenCobalt.get(), FluidValues.INGOT)),
        new ItemStack(TinkerSmeltery.searedTank.get(TankType.FUEL_TANK)),
        new ItemStack(TinkerToolParts.pickHead.get()),
        new ItemStack(TinkerToolParts.toolHandle.get()),
        new ItemStack(TinkerToolParts.plating.get(ArmorType.HELMET)),
        new ItemStack(TinkerFluids.moltenIron.getBucket()),
        new ItemStack(TinkerFluids.moltenCobalt.getBucket()),
        new ItemStack(TinkerModifiers.modifierCrystal.get()),
        // M8 plan R1 guard S4: 26.2 turns signs into block models; the sign items keep item models, but share the textures
        new ItemStack(TinkerWorld.greenheart.getSign().asItem()), new ItemStack(TinkerWorld.skyroot.getSign().asItem()),
        new ItemStack(TinkerWorld.bloodshroom.getSign().asItem()), new ItemStack(TinkerWorld.enderbark.getSign().asItem()),
        new ItemStack(TinkerWorld.greenheart.getHangingSign().asItem()), new ItemStack(TinkerWorld.skyroot.getHangingSign().asItem()),
        new ItemStack(TinkerWorld.bloodshroom.getHangingSign().asItem()), new ItemStack(TinkerWorld.enderbark.getHangingSign().asItem()));
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource("item_atlas_grid");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public int prepareSettleTicks() {
      return 5;
    }

    @Override
    public void open(UiTestContext ctx) {
      List<Modifier> modifiers = new ArrayList<>();
      for (ModifierId id : ICON_MODIFIERS) {
        if (!ModifierManager.INSTANCE.contains(id)) {
          throw new IllegalStateException("item_atlas_grid: modifier " + id + " is not loaded on the client");
        }
        modifiers.add(ModifierManager.INSTANCE.get(id));
      }
      // the vanilla item textures used by those icons must resolve through the items atlas, not to the missing sprite
      for (String texture : List.of("item/echo_shard", "item/diamond", "item/emerald", "item/netherite_ingot", "item/slime_ball")) {
        TextureAtlasSprite sprite = ModelHelper.getSprite(new Material(Identifier.withDefaultNamespace(texture)));
        if (MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name())) {
          throw new IllegalStateException("item_atlas_grid: modifier icon texture minecraft:" + texture + " resolves to the missing sprite");
        }
      }
      ctx.setScreen(new GridScreen(stacks(), modifiers));
      ctx.parkMouse();
    }

    /** Index of the first sign item in {@link #stacks()}: 4 standing signs, then 4 hanging signs, wood order as {@link WoodSignsScenario#WOODS} */
    private static final int FIRST_SIGN = 10;
    /** Purple glyphs on the near black enderbark board, which the dark check alone cannot tell from a dark background */
    private static final IntPredicate ENDERBARK_GLYPHS = hued(270, 320, 0.5f, 80);
    private static final IntPredicate DARK = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) < 90;

    /**
     * M8 plan R1 guard S4: each sign item cell of the grid (32x32 GUI pixels at {@code GridScreen}'s 2x scale) shows its wood color and no missing
     * texture magenta. Measured on 26.1.2: a colored board covers about half of its cell; the enderbark board is near black with purple glyphs.
     */
    @Override
    public void close(UiTestContext ctx) {
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      List<String> problems = new ArrayList<>();
      try (NativeImage image = ctx.captureFrame()) {
        for (int i = 0; i < 8; i++) {
          int index = FIRST_SIGN + i;
          int x = 20 + (index % 10) * 40, y = 40 + (index / 10) * 40;
          float[] cell = guiRegion(x, y, x + 32, y + 32, guiWidth, guiHeight);
          String name = WoodSignsScenario.WOODS.get(i % 4) + (i < 4 ? " sign" : " hanging sign");
          int total = Math.round((cell[2] - cell[0]) * image.getWidth()) * Math.round((cell[3] - cell[1]) * image.getHeight());
          int magenta = countFrameRegion(image, cell, "item_atlas_grid: " + name + " missing texture magenta", MISSING_MAGENTA);
          if (magenta > 0) {
            problems.add(name + " item shows " + magenta + " missing texture pixels");
          }
          if (i % 4 == 3) {
            int glyphs = countFrameRegion(image, cell, "item_atlas_grid: " + name + " purple glyphs", ENDERBARK_GLYPHS);
            int dark = countFrameRegion(image, cell, "item_atlas_grid: " + name + " dark board", DARK);
            if (glyphs * 25 < total || dark * 5 < total) {
              problems.add(name + " item shows " + glyphs + " purple glyph and " + dark + " dark board pixels of " + total);
            }
          } else {
            int wood = countFrameRegion(image, cell, "item_atlas_grid: " + name + " wood color", WoodSignsScenario.WOOD_COLORS.get(i % 4));
            if (wood * 4 < total) {
              problems.add(name + " item shows its wood in only " + wood + " of " + total + " pixels");
            }
          }
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException("item_atlas_grid: " + String.join("; ", problems));
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
    }
  }

  /* Pixel asserts on a captured frame */

  /** Bright neutral (grey to white) pixels, such as an iron trim */
  private static final IntPredicate NEUTRAL = color -> {
    int max = Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color)));
    int min = Math.min(ARGB.red(color), Math.min(ARGB.green(color), ARGB.blue(color)));
    return max >= 120 && max - min < 0.2f * max;
  };

  /**
   * Pixels of a hue range that are bright and saturated enough, so grey (vanilla iron armor) and dark (shadow, hair) pixels fail.
   * @param minHue         Minimum hue in degrees
   * @param maxHue         Maximum hue in degrees
   * @param minSaturation  Minimum saturation, {@code (max - min) / max}
   * @param minBrightness  Minimum value of the brightest channel
   */
  private static IntPredicate hued(float minHue, float maxHue, float minSaturation, int minBrightness) {
    return color -> {
      int r = ARGB.red(color), g = ARGB.green(color), b = ARGB.blue(color);
      int max = Math.max(r, Math.max(g, b));
      int min = Math.min(r, Math.min(g, b));
      if (max < minBrightness || max - min < minSaturation * max) {
        return false;
      }
      float hue = hue(r, g, b, max, min);
      return hue >= minHue && hue <= maxHue;
    };
  }

  /** Hue in degrees of the color, 0 for grey */
  private static float hue(int r, int g, int b, int max, int min) {
    if (max == min) {
      return 0;
    }
    float delta = max - min;
    float hue;
    if (max == r) {
      hue = (g - b) / delta;
    } else if (max == g) {
      hue = 2 + (b - r) / delta;
    } else {
      hue = 4 + (r - g) / delta;
    }
    hue *= 60;
    return hue < 0 ? hue + 360 : hue;
  }

  /**
   * Fails unless 3/4 of the pixels in the image region pass the test. Logs the counts and average color, to recalibrate the regions.
   * @param x0  First column in image pixels
   * @param y0  First row in image pixels
   * @param x1  Column after the last
   * @param y1  Row after the last
   */
  private static void assertRegion(NativeImage image, int x0, int y0, int x1, int y1, String description, IntPredicate test) {
    int matching = 0;
    long red = 0, green = 0, blue = 0;
    for (int y = y0; y < y1; y++) {
      for (int x = x0; x < x1; x++) {
        int color = image.getPixel(x, y);
        red += ARGB.red(color);
        green += ARGB.green(color);
        blue += ARGB.blue(color);
        if (test.test(color)) {
          matching++;
        }
      }
    }
    int total = Math.max(1, (x1 - x0) * (y1 - y0));
    String stats = String.format("%d of %d pixels match in [%d,%d..%d,%d], average #%02X%02X%02X", matching, total, x0, y0, x1, y1, red / total, green / total, blue / total);
    TConstruct.LOG.info("{}: {}", description, stats);
    if (matching * 4 < total * 3) {
      throw new IllegalStateException(description + " has the wrong color: " + stats);
    }
  }

  /**
   * Counts the pixels of a region given in fractions of the frame that pass the test, logging the count and the average color to recalibrate.
   * For features smaller than the region, where {@link #assertRegion}'s 3/4 share does not fit.
   */
  private static int countFrameRegion(NativeImage image, float[] region, String description, IntPredicate test) {
    // fails on a degenerate region, which would pass a "none match" control trivially
    int[] bounds = RenderPathScenarios.pixelBounds(region, image.getWidth(), image.getHeight(), description);
    int x0 = bounds[0], y0 = bounds[1], x1 = bounds[2], y1 = bounds[3];
    int matching = 0;
    long red = 0, green = 0, blue = 0;
    for (int y = y0; y < y1; y++) {
      for (int x = x0; x < x1; x++) {
        int color = image.getPixel(x, y);
        red += ARGB.red(color);
        green += ARGB.green(color);
        blue += ARGB.blue(color);
        if (test.test(color)) {
          matching++;
        }
      }
    }
    int total = (x1 - x0) * (y1 - y0);
    TConstruct.LOG.info("{}: {} of {} pixels match in [{},{}..{},{}], average #{}", description, matching, total, x0, y0, x1, y1,
                        String.format("%02X%02X%02X", red / total, green / total, blue / total));
    return matching;
  }

  /** A GUI rectangle as fractions of the frame */
  private static float[] guiRegion(int x0, int y0, int x1, int y1, int guiWidth, int guiHeight) {
    return new float[] {x0 / (float) guiWidth, y0 / (float) guiHeight, x1 / (float) guiWidth, y1 / (float) guiHeight};
  }

  /** Missing texture magenta (the purple and black checker of a missing model or sprite) */
  private static final IntPredicate MISSING_MAGENTA = color -> ARGB.red(color) > 200 && ARGB.blue(color) > 200 && ARGB.green(color) < 60;

  /**
   * M7 visual review (no menu, no assert): 26.1 dropped {@code render_type} from block models, so the quads of models that declared {@code cutout}
   * in 1.21.11 now pick their layer from the texture alpha. Shows the affected cases in front of a red wall, so translucent pixels show red:
   * seared tanks ({@code tconstruct:tank}) holding the fluids whose textures are translucent, a lantern and a gauge on top, the three slime leaves,
   * and crafting stations retextured with ice, slime and honey blocks ({@code mantle:retextured}). Run the same scenario on 1.21.11 to compare.
   */
  private static class RenderLayerReviewScenario implements UiTestScenario {
    private final BlockPos origin = SITE.offset(230, 0, 0);

    @Override
    public Identifier id() {
      return TConstruct.getResource("render_layer_review");
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() + 4.5) + " " + origin.getY() + " " + (origin.getZ() - 5.5));
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // red wall behind, two blocks back
        for (int x = -2; x <= 10; x++) {
          for (int y = 0; y <= 4; y++) {
            level.setBlockAndUpdate(origin.offset(x, y, 2), Blocks.CONCRETE.pick(DyeColor.RED).defaultBlockState());
          }
        }
        // bottom row: tanks with the translucent fluids
        List<Fluid> fluids = List.of(TinkerFluids.honey.get(), TinkerFluids.earthSlime.get(), TinkerFluids.skySlime.get(), TinkerFluids.enderSlime.get(),
                                     TinkerFluids.liquidSoul.get(), TinkerFluids.moltenGlass.get(), TinkerFluids.moltenDiamond.get(), TinkerFluids.moltenEmerald.get(),
                                     TinkerFluids.moltenAmethyst.get());
        for (int i = 0; i < fluids.size(); i++) {
          BlockPos tank = origin.offset(i, 0, 0);
          level.setBlockAndUpdate(tank, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
          SmelteryRigs.fillTank(level, tank, new FluidStack(fluids.get(i), TankType.FUEL_TANK.getCapacity()));
        }
        // second row: a lantern and a gauge holding honey, the slime leaves, retextured stations
        BlockPos lantern = origin.offset(0, 1, 0);
        level.setBlockAndUpdate(lantern, TinkerSmeltery.searedLantern.get().defaultBlockState());
        SmelteryRigs.fillTank(level, lantern, new FluidStack(TinkerFluids.honey.get(), TinkerSmeltery.searedLantern.get().getCapacity()));
        BlockPos gauge = origin.offset(1, 1, 0);
        level.setBlockAndUpdate(gauge, TinkerSmeltery.searedTank.get(TankType.INGOT_GAUGE).defaultBlockState());
        SmelteryRigs.fillTank(level, gauge, new FluidStack(TinkerFluids.earthSlime.get(), TankType.INGOT_GAUGE.getCapacity()));
        List<FoliageType> leaves = List.of(FoliageType.EARTH, FoliageType.SKY, FoliageType.ENDER);
        for (int i = 0; i < leaves.size(); i++) {
          level.setBlockAndUpdate(origin.offset(2 + i, 1, 0), TinkerWorld.slimeLeaves.get(leaves.get(i)).defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
        }
        List<Block> textures = List.of(Blocks.ICE, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK);
        for (int i = 0; i < textures.size(); i++) {
          BlockPos table = origin.offset(5 + i, 1, 0);
          level.setBlockAndUpdate(table, TinkerTables.craftingStation.get().defaultBlockState());
          if (level.getBlockEntity(table) instanceof IRetexturedBlockEntity retextured) {
            retextured.updateTexture(BuiltInRegistries.BLOCK.getKey(textures.get(i)).toString());
          }
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 40; // block entity data sync + chunk remesh
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.lookAt(origin.offset(4, 0, 0));
    }

    @Override
    public int settleTicks() {
      return 20;
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /**
   * M7 visual review (no assert): the same filled tanks, lantern and gauge as {@link RenderLayerReviewScenario} as items in the GUI (block model
   * item quads), on a plain screen and on a red band, so translucent pixels show. Run the same scenario on 1.21.11 to compare.
   */
  private static class RenderLayerReviewItemsScenario implements UiTestScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("render_layer_review_items");
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public int prepareSettleTicks() {
      return 5;
    }

    @Override
    public void open(UiTestContext ctx) {
      List<ItemStack> stacks = new ArrayList<>();
      for (Fluid fluid : List.of(TinkerFluids.honey.get(), TinkerFluids.earthSlime.get(), TinkerFluids.skySlime.get(), TinkerFluids.enderSlime.get(),
                                 TinkerFluids.liquidSoul.get(), TinkerFluids.moltenGlass.get(), TinkerFluids.moltenDiamond.get(), TinkerFluids.moltenEmerald.get())) {
        stacks.add(TankItem.setTank(new ItemStack(TinkerSmeltery.searedTank.get(TankType.FUEL_TANK)), new FluidStack(fluid, TankType.FUEL_TANK.getCapacity())));
      }
      stacks.add(TankItem.setTank(new ItemStack(TinkerSmeltery.searedLantern), new FluidStack(TinkerFluids.honey.get(), TinkerSmeltery.searedLantern.get().getCapacity())));
      stacks.add(TankItem.setTank(new ItemStack(TinkerSmeltery.searedTank.get(TankType.INGOT_GAUGE)), new FluidStack(TinkerFluids.earthSlime.get(), TankType.INGOT_GAUGE.getCapacity())));
      stacks.add(new ItemStack(TinkerWorld.slimeLeaves.get(FoliageType.EARTH)));
      ctx.setScreen(new BandedGridScreen(stacks));
      ctx.parkMouse();
    }
  }

  /**
   * No menu: a seared tank full of honey right behind a stone block, seen through the stone. The tank fluid (block entity renderer, Mantle's fluid
   * pipeline) must be hidden by the stone: 26.1 pipelines have no depth test unless they set one, which drew every fluid over the blocks in front.
   * Positive control: a second honey tank beside the stone, with nothing in front, must show its honey (a fluid not drawn at all fails there).
   */
  private static class FluidDepthTestScenario implements UiTestScenario {
    private static final String NAME = "fluid_depth_test";
    private final BlockPos tank = SITE.offset(270, 0, 2);
    /** Control tank beside the stone (right of it on screen, the player faces south) */
    private final BlockPos control = tank.north().west();
    /** Center of the stone block in front of the tank: grey stone, not orange honey */
    private static final float[] STONE_REGION = {600 / 1280f, 320 / 720f, 680 / 1280f, 400 / 720f};
    /** Window of the control tank's front face: orange honey */
    private static final float[] CONTROL_REGION = {815 / 1280f, 355 / 720f, 842 / 1280f, 425 / 720f};
    private static final IntPredicate HONEY = hued(20, 60, 0.35f, 60);
    private static final IntPredicate GREY = color -> {
      int max = Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color)));
      int min = Math.min(ARGB.red(color), Math.min(ARGB.green(color), ARGB.blue(color)));
      return max > 0 && max - min < 0.2f * max;
    };

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (tank.getX() + 0.5) + " " + tank.getY() + " " + (tank.getZ() - 3.5));
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // the tanks of an earlier run are full
        level.setBlockAndUpdate(tank, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(control, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(tank, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, tank, new FluidStack(TinkerFluids.honey.get(), TankType.FUEL_TANK.getCapacity()));
        level.setBlockAndUpdate(tank.north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(control, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, control, new FluidStack(TinkerFluids.honey.get(), TankType.FUEL_TANK.getCapacity()));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 30;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.lookAt(tank.north());
    }

    @Override
    public int settleTicks() {
      return 20;
    }

    @Override
    public void close(UiTestContext ctx) {
      try (NativeImage image = ctx.captureFrame()) {
        WornArmorScenario.assertFrameRegion(image, STONE_REGION, NAME + ": stone in front of a honey tank", GREY);
        WornArmorScenario.assertFrameRegion(image, CONTROL_REGION, NAME + ": honey tank with nothing in front (control)", HONEY);
      }
    }
  }
  /** Plain screen drawing items in a row at 2x scale twice: on the background, then on a red band */
  private static class BandedGridScreen extends Screen {
    private final List<ItemStack> stacks;

    private BandedGridScreen(List<ItemStack> stacks) {
      super(Component.empty());
      this.stacks = stacks;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      graphics.fill(0, 70, this.width, 120, 0xFFFF0000);
      graphics.pose().pushMatrix();
      graphics.pose().scale(2, 2);
      for (int i = 0; i < stacks.size(); i++) {
        graphics.item(stacks.get(i), 10 + i * 20, 15);
        graphics.item(stacks.get(i), 10 + i * 20, 40);
      }
      graphics.pose().popMatrix();
    }
  }

  /**
   * Melter GUI with its tank full of molten ender, whose still texture is grey stone tinted teal ({@code FF105E51}): the GUI tank must draw teal,
   * so the fluid tint reaches the GUI fluid renderer (26.1: sprite and tint come from the fluid model, {@code FluidRenderInfo}). A lost tint draws grey.
   */
  private static class MelterTankTintScenario implements UiTestScenario {
    private static final String NAME = "melter_tank_tint";
    private final BlockPos pos = SITE.offset(250, 1, 0);
    /** Left part of the melter tank (GUI pixels 90,16 52x52 from the screen corner), clear of the scale marks */
    private static final Rect2i TANK_REGION = new Rect2i(93, 30, 20, 34);
    /** Molten ender in the GUI tank: dark teal, as captured average #0B3938 */
    private static final IntPredicate ENDER = hued(150, 200, 0.4f, 30);

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, FLUID);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + (pos.getY() - 1) + " " + pos.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // tank placed after the melter so its neighbor update forms the melter, see MelterScenario
        level.setBlockAndUpdate(pos, TinkerSmeltery.searedMelter.get().defaultBlockState());
        BlockPos fuel = pos.below();
        level.setBlockAndUpdate(fuel, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, fuel, new FluidStack(Fluids.LAVA, 4000));
      });
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.runOnServer(() -> {
        if (!(ctx.serverLevel().getBlockEntity(pos) instanceof MelterBlockEntity melter)) {
          throw new IllegalStateException(NAME + ": expected a melter at " + pos + ", found " + ctx.serverLevel().getBlockEntity(pos));
        }
        int capacity = melter.getTank().getCapacity();
        int filled;
        try (Transaction tx = Transaction.openRoot()) {
          filled = melter.getTank().insert(0, FluidResource.of(new FluidStack(TinkerFluids.moltenEnder.get(), capacity)), capacity, tx);
          tx.commit();
        }
        if (filled != capacity) {
          throw new IllegalStateException(NAME + ": the melter tank accepted only " + filled + "/" + capacity + " mB of molten ender");
        }
      });
      ctx.useBlock(pos);
      ctx.parkMouse();
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof MelterScreen screen)) {
        throw new IllegalStateException(NAME + ": expected the melter screen, found " + ctx.screen());
      }
      try (NativeImage image = ctx.captureFrame()) {
        double scale = (double) image.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
        TrimmedArmorScenario.assertGuiRegion(image, scale, screen, TANK_REGION, NAME + ": molten ender in the GUI tank", ENDER);
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
    }
  }

  /**
   * Per-quad item layers (26.1: each quad picks its render type from its sprite's transparency): draws a repair kit made of ice, whose material
   * texture is translucent ({@code tconstruct:material} model, Mantle item layers), and stone as the opaque control, each twice at 4x, over a red
   * and over a blue band. A translucent pixel blends with the band, so it differs between the two copies; an opaque or cutout pixel is the same
   * in both (or the plain band when discarded). The ice kit must have such pixels, stone none.
   */
  private static class TranslucentItemLayersScenario implements UiTestScenario {
    private static final String NAME = "translucent_item_layers";
    /** Item positions in GUI pixels at 4x: the copy over the blue band is {@link #BLUE_OFFSET} below the one over red */
    private static final int LEFT = 40, TOP = 30, SPACING = 80, BLUE_OFFSET = 90, ITEM_SIZE = 64;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public int prepareSettleTicks() {
      return 5;
    }

    @Override
    public void open(UiTestContext ctx) {
      ItemStack kit = TinkerToolParts.repairKit.get().withMaterial(MaterialIds.ice);
      ctx.setScreen(new TwoBandScreen(List.of(kit, new ItemStack(Items.STONE))));
      ctx.parkMouse();
    }

    @Override
    public void close(UiTestContext ctx) {
      try (NativeImage image = ctx.captureFrame()) {
        double scale = (double) image.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
        int[] kit = countPixels(image, scale, 0);
        int[] stone = countPixels(image, scale, 1);
        TConstruct.LOG.info("{}: ice repair kit {} of {} drawn pixels blend with the band, stone {} of {}", NAME, kit[1], kit[0], stone[1], stone[0]);
        if (kit[0] == 0 || stone[0] == 0) {
          throw new IllegalStateException(NAME + ": an item drew nothing (kit " + kit[0] + ", stone " + stone[0] + " pixels)");
        }
        if (kit[1] * 10 < kit[0]) {
          throw new IllegalStateException(NAME + ": the ice repair kit is not translucent, only " + kit[1] + " of " + kit[0] + " pixels blend with the band");
        }
        if (stone[1] * 100 > stone[0]) {
          throw new IllegalStateException(NAME + ": opaque stone blends with the band in " + stone[1] + " of " + stone[0] + " pixels");
        }
      }
      ctx.setScreen(null);
    }

    /** Returns {drawn pixels, pixels differing between the red and the blue copy} of the item at the index */
    private static int[] countPixels(NativeImage image, double scale, int index) {
      int x0 = (int) Math.round((LEFT + index * SPACING) * scale), y0 = (int) Math.round(TOP * scale);
      int size = (int) Math.round(ITEM_SIZE * scale), offset = (int) Math.round(BLUE_OFFSET * scale);
      int drawn = 0, blended = 0;
      for (int y = y0 + 1; y < y0 + size - 1; y++) {
        for (int x = x0 + 1; x < x0 + size - 1; x++) {
          int red = image.getPixel(x, y) & 0xFFFFFF, blue = image.getPixel(x, y + offset) & 0xFFFFFF;
          // NativeImage#getPixel is ARGB: the plain red band reads 0xFF0000, the blue band 0x0000FF
          if (red != 0xFF0000 || blue != 0x0000FF) {
            drawn++;
            if (red != blue) {
              blended++;
            }
          }
        }
      }
      return new int[] {drawn, blended};
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
    }
  }

  /** Screen drawing items at 4x twice: over a red band, and over a blue band below */
  private static class TwoBandScreen extends Screen {
    private final List<ItemStack> stacks;

    private TwoBandScreen(List<ItemStack> stacks) {
      super(Component.empty());
      this.stacks = stacks;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      int top = TranslucentItemLayersScenario.TOP, offset = TranslucentItemLayersScenario.BLUE_OFFSET;
      graphics.fill(0, top - 10, this.width, top + 74, 0xFFFF0000);
      graphics.fill(0, top + offset - 10, this.width, top + offset + 74, 0xFF0000FF);
      for (int i = 0; i < stacks.size(); i++) {
        for (int copy = 0; copy < 2; copy++) {
          graphics.pose().pushMatrix();
          graphics.pose().translate(TranslucentItemLayersScenario.LEFT + i * TranslucentItemLayersScenario.SPACING, top + copy * offset);
          graphics.pose().scale(4, 4);
          graphics.item(stacks.get(i), 0, 0);
          graphics.pose().popMatrix();
        }
      }
    }
  }

  /**
   * No menu, logic check: {@code force_translucent} on a model texture must reach the quads Mantle bakes at runtime. Parses an element model whose
   * north face uses opaque stone with {@code "force_translucent": true} and whose south face uses plain stone, resolves its textures through
   * {@link SimpleBlockModel#materialLookup} (Mantle's runtime lookup, {@code ModelHelper#getMaterial}) and bakes it with
   * {@link SimpleBlockModel#bakeElements}: the north quad must be on the translucent layer, the south quad solid.
   */
  private static class ForceTranslucentBakeScenario implements UiTestScenario {
    private static final String NAME = "force_translucent_bake";
    private static final String MODEL = """
      {"textures": {"forced": {"sprite": "minecraft:block/stone", "force_translucent": true}, "plain": "minecraft:block/stone"},
       "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {"north": {"texture": "#forced"}, "south": {"texture": "#plain"}}}]}""";

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public int prepareSettleTicks() {
      return 1;
    }

    @Override
    public void open(UiTestContext ctx) {
      CuboidModel model = CuboidModel.GSON.fromJson(MODEL, CuboidModel.class);
      if (!(model.geometry() instanceof UnbakedCuboidGeometry geometry)) {
        throw new IllegalStateException(NAME + ": expected element geometry, found " + model.geometry());
      }
      TextureSlots textures = new TextureSlots.Resolver().addLast(model.textureSlots()).resolve(() -> NAME);
      QuadCollection quads = SimpleBlockModel.bakeElements(geometry.elements(), SimpleBlockModel.materialLookup(textures, Map.of(), ModelHelper::getSprite), BlockModelRotation.IDENTITY);
      Map<Direction, ChunkSectionLayer> layers = new EnumMap<>(Direction.class);
      for (BakedQuad quad : quads.getAll()) {
        layers.put(quad.direction(), quad.materialInfo().layer());
      }
      TConstruct.LOG.info("{}: baked layers {}", NAME, layers);
      if (layers.get(Direction.NORTH) != ChunkSectionLayer.TRANSLUCENT || layers.get(Direction.SOUTH) != ChunkSectionLayer.SOLID) {
        throw new IllegalStateException(NAME + ": expected the forced face translucent and the plain face solid, found " + layers);
      }
    }

    @Override
    public void close(UiTestContext ctx) { /* nothing open */ }
  }

  /**
   * Runs {@code /mantle book export_images} for the smallest Tinkers book at scale 1 and checks an exported page: the book content is drawn in
   * the screen's background pass, which the export skipped from 1.21.6 to M7 (pages had the widgets only). The page must be mostly opaque
   * (the book background) and hold dark text pixels.
   */
  private static class BookExportScenario implements UiTestScenario {
    private static final String NAME = "book_export";
    private static final String BOOK = "tconstruct:tinkers_gadgetry";

    private static File exportDir(Minecraft mc) {
      return new File(mc.gameDirectory, "screenshots/mantle_book/tconstruct/tinkers_gadgetry");
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      // qualified: BOOK in this class is the exported book's id
      return Set.of(UiTestTags.BOOK);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      try {
        FileUtils.deleteDirectory(exportDir(ctx.mc()));
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }

    @Override
    public int prepareSettleTicks() {
      return 1;
    }

    @Override
    public void open(UiTestContext ctx) {
      // client command: runs (and exports) right away on the client thread
      ctx.sendCommand("mantle book export_images " + BOOK + " 1");
    }

    @Override
    public void close(UiTestContext ctx) {
      File[] pages = exportDir(ctx.mc()).listFiles((dir, name) -> name.startsWith("page_") && name.endsWith(".png"));
      if (pages == null || pages.length == 0) {
        throw new IllegalStateException(NAME + ": no page of " + BOOK + " was exported to " + exportDir(ctx.mc()));
      }
      String best = null;
      int bestDark = -1;
      for (File page : pages) {
        try (NativeImage image = NativeImage.read(Files.newInputStream(page.toPath()))) {
          int total = image.getWidth() * image.getHeight(), opaque = 0, dark = 0;
          for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
              int color = image.getPixel(x, y);
              if (ARGB.alpha(color) == 255) {
                opaque++;
                if (Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) < 90) {
                  dark++;
                }
              }
            }
          }
          // the book background must cover most of the page; text pixels are dark
          if (opaque * 2 >= total && dark > bestDark) {
            bestDark = dark;
            best = page.getName() + " (" + image.getWidth() + "x" + image.getHeight() + ", " + opaque + " opaque)";
          }
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      }
      TConstruct.LOG.info("{}: {} page(s) exported, most text on {} with {} dark pixels", NAME, pages.length, best, bestDark);
      if (bestDark < 200) {
        throw new IllegalStateException(NAME + ": no exported page of " + BOOK + " shows book content with text (best: " + best + ", " + bestDark + " dark pixels)");
      }
      checkCover(ctx);
    }

    /** The blue gadgetry cover at a plain spot left of the drawing, and the area around the cover that the export keeps transparent */
    private static final IntPredicate COVER_BLUE = hued(195, 225, 0.4f, 120);

    /**
     * M8 plan R1 guard S1 (reverse-Z in 26.2): known pixels of the exported cover, which fail on an empty, fully opaque or fully transparent export
     * (red with an opaque clear color). This does NOT cover the export's own depth clear value ({@code BookCommand}): on 26.1.2 no draw of the export
     * depth-tests, so that value is inert and a wrong one changes no pixel. Phase 1c sets it to the 26.2 default by reading the code.
     */
    private static void checkCover(UiTestContext ctx) {
      File cover = new File(exportDir(ctx.mc()), "cover.png");
      try (NativeImage image = NativeImage.read(Files.newInputStream(cover.toPath()))) {
        int width = image.getWidth(), height = image.getHeight();
        int corner = image.getPixel(0, 0);
        int plain = image.getPixel(width / 10, height / 2);
        TConstruct.LOG.info("{}: cover {}x{}, corner #{}, plain cover #{}", NAME, width, height, Integer.toHexString(corner), Integer.toHexString(plain));
        if (ARGB.alpha(corner) != 0) {
          throw new IllegalStateException(NAME + ": the corner of the exported cover is #" + Integer.toHexString(corner) + ", expected transparent");
        }
        if (ARGB.alpha(plain) != 255 || !COVER_BLUE.test(plain)) {
          throw new IllegalStateException(NAME + ": the exported cover at " + width / 10 + ", " + height / 2 + " is #" + Integer.toHexString(plain) + ", expected the opaque blue cover");
        }
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
  }

  /** Plain screen drawing items in a row at 2x scale, and modifier icons below */
  private static class GridScreen extends Screen {
    private final List<ItemStack> stacks;
    private final List<Modifier> modifiers;

    private GridScreen(List<ItemStack> stacks, List<Modifier> modifiers) {
      super(Component.empty());
      this.stacks = stacks;
      this.modifiers = modifiers;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      int left = 20;
      graphics.pose().pushMatrix();
      graphics.pose().scale(2, 2);
      // rows of 10 items
      for (int i = 0; i < stacks.size(); i++) {
        graphics.item(stacks.get(i), left / 2 + (i % 10) * 20, 20 + (i / 10) * 20);
      }
      graphics.pose().popMatrix();
      for (int i = 0; i < modifiers.size(); i++) {
        ModifierIconManager.renderIcon(graphics, modifiers.get(i), left + i * 40, 125, 100, 32);
      }
    }
  }

  /** No menu: boosts the player past 20 HP and captures the in-world HUD to verify Mantle's custom extra-heart renderer. */
  private static class ExtraHeartsScenario implements UiTestScenario {
    private final BlockPos pos = SITE.offset(60, 0, 0);

    @Override
    public Identifier id() {
      return TConstruct.getResource("extra_hearts");
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      prepareRig(ctx);
      // survival, so the health and armor rows draw (the uitest player is in creative, where neither draws, Mantle's hearts included), with armor to show
      ctx.sendCommand("gamemode survival");
      ctx.sendCommand("item replace entity @s armor.chest with minecraft:iron_chestplate");
    }

    /** Wall, fixed camera and 40 max health at full health */
    protected void prepareRig(UiTestContext ctx) {
      // a fixed camera facing a black concrete wall the scenario builds itself, so nothing behind the HUD (clouds, light terrain, the previous
      // scenario's view) can pass for the grey armor icons
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState black = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
        for (BlockPos block : BlockPos.betweenClosed(pos.offset(-3, -1, -2), pos.offset(3, 4, 1))) {
          int dz = block.getZ() - pos.getZ();
          level.setBlockAndUpdate(block, dz == -2 || block.getY() < pos.getY() ? black : air);
        }
      });
      // yaw 180 faces north, onto the wall 1.5 blocks in front of the eyes; pitch 0 so it fills the whole view
      ctx.sendCommand("tp @s " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5) + " 180 0");
      // 40 max HP -> a full extra heart row, so the custom multi-color rows render; heal to full so all show filled
      ctx.sendCommand("effect give @s minecraft:health_boost 600 4 true");
      ctx.sendCommand("effect give @s minecraft:instant_health 1 20 true");
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      // no screen — the in-world HUD health bar is the capture target
      if (ctx.player().getArmorValue() <= 0 || !Objects.requireNonNull(ctx.mc().gameMode).canHurtPlayer()) {
        throw new IllegalStateException("extra_hearts: the player wears no armor or is not in survival (" + ctx.mc().gameMode.getPlayerMode() + "), so the armor row check proves nothing");
      }
    }

    /**
     * M8 plan R1 guard S7 (26.2 moves the HUD cursor {@code leftHeight} from {@code Gui} to {@code Hud}): the custom hearts take two rows (40 max
     * health, the container overflow row) and advance the cursor, so the vanilla armor row draws above them. A cursor left behind draws the armor
     * over the hearts. Checks in GUI coordinates, with the camera on the scenario's black wall: orange extra hearts in the health row, grey armor
     * icons one row above the two heart rows, and (negative controls) no grey armor pixels where the row lands with the cursor not advanced (over
     * the hearts) or advanced by one row only. Measured on 26.1.2: about 800 grey frame pixels for the three full iron armor icons, none in either
     * control row.
     */
    @Override
    public void close(UiTestContext ctx) {
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      int left = guiWidth / 2 - 91;
      List<String> problems = new ArrayList<>();
      try (NativeImage image = ctx.captureFrame()) {
        float[] hearts = guiRegion(left, guiHeight - 39, left + 80, guiHeight - 30, guiWidth, guiHeight);
        float[] armor = guiRegion(left, guiHeight - 59, left + 24, guiHeight - 50, guiWidth, guiHeight);
        float[] oneRow = guiRegion(left, guiHeight - 49, left + 80, guiHeight - 40, guiWidth, guiHeight);
        int orange = countFrameRegion(image, hearts, "extra_hearts: orange hearts in the health row", hued(10, 45, 0.5f, 150));
        int grey = countFrameRegion(image, armor, "extra_hearts: armor icons above the heart rows", NEUTRAL);
        int overHearts = countFrameRegion(image, hearts, "extra_hearts: control, armor icons over the hearts (cursor not advanced)", NEUTRAL);
        int overOneRow = countFrameRegion(image, oneRow, "extra_hearts: control, armor icons one row above the hearts (cursor advanced by one row)", NEUTRAL);
        if (orange < 150) {
          problems.add("only " + orange + " orange heart pixels in the health row");
        }
        if (grey < 300) {
          problems.add("only " + grey + " armor pixels above the two heart rows, the armor row is not drawn there (HUD cursor not advanced, or no armor row)");
        }
        if (overHearts >= 30) {
          problems.add(overHearts + " armor pixels over the heart row, the armor row draws over the hearts (HUD cursor not advanced)");
        }
        if (overOneRow >= 30) {
          problems.add(overOneRow + " armor pixels right above the heart row, the cursor skipped the container overflow row");
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException("extra_hearts: " + String.join("; ", problems));
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.clearInventory();
      ctx.sendCommand("gamemode creative");
    }
  }

  /**
   * Mantle's extra hearts must not draw in creative mode, where vanilla draws no health row: from our 1.21.1 port (Mantle {@code 7548e78e}) to the
   * post-M8 patch they did (NeoForge posts the layer event before the vanilla layer checks {@code canHurtPlayer}; upstream checked
   * {@code shouldDrawSurvivalElements}). Same rig as {@code extra_hearts} (40 max health, black wall), in creative and without armor: no orange
   * (Mantle) or red (vanilla) heart pixels and nothing bright at all in the health row. Positive control in the same frame: the HUD is shown and
   * the hotbar right below the health row is drawn; {@code extra_hearts} is the positive control for the hearts themselves.
   */
  private static class ExtraHeartsCreativeScenario extends ExtraHeartsScenario {
    @Override
    public Identifier id() {
      return TConstruct.getResource("extra_hearts_creative");
    }

    @Override
    public void prepare(UiTestContext ctx) {
      prepareRig(ctx);
      ctx.sendCommand("gamemode creative");
    }

    @Override
    public void open(UiTestContext ctx) {
      if (Objects.requireNonNull(ctx.mc().gameMode).canHurtPlayer()) {
        throw new IllegalStateException("extra_hearts_creative: the player is not in creative (" + ctx.mc().gameMode.getPlayerMode() + ")");
      }
    }

    @Override
    public void close(UiTestContext ctx) {
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      int left = guiWidth / 2 - 91;
      if (ctx.mc().gui.hud.isHidden()) {
        throw new IllegalStateException("extra_hearts_creative: control, the HUD is hidden, an empty health row proves nothing");
      }
      try (NativeImage image = ctx.captureFrame()) {
        // control: the hotbar (182 x 22 at the bottom center) draws in the same frame, so the HUD is on it
        int hotbar = countFrameRegion(image, guiRegion(left, guiHeight - 22, left + 182, guiHeight, guiWidth, guiHeight), "extra_hearts_creative: control, the hotbar",
                                      color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 80);
        // measured about 11900 (frame and selected slot of the empty hotbar), 0 with the HUD hidden
        if (hotbar < 3000) {
          throw new IllegalStateException("extra_hearts_creative: control, the hotbar is not drawn (" + hotbar + " bright pixels), an empty health row proves nothing");
        }
        float[] hearts = guiRegion(left, guiHeight - 39, left + 80, guiHeight - 30, guiWidth, guiHeight);
        int orange = countFrameRegion(image, hearts, "extra_hearts_creative: orange (Mantle) hearts in the health row", hued(10, 45, 0.5f, 150));
        int red = countFrameRegion(image, hearts, "extra_hearts_creative: red (vanilla) hearts in the health row", hued(0, 10, 0.5f, 120).or(hued(345, 360, 0.5f, 120)));
        int bright = countFrameRegion(image, hearts, "extra_hearts_creative: anything drawn over the black wall in the health row", color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 80);
        if (orange >= 10 || red >= 10 || bright >= 30) {
          throw new IllegalStateException("extra_hearts_creative: a health row draws in creative (" + orange + " orange, " + red + " red, " + bright
                                          + " bright pixels); Mantle's extra hearts must skip creative like the vanilla health layer");
        }
      }
    }
  }

  /**
   * M8 plan R1 guard S4 (26.2 turns signs into block models): every Tinkers wood type's standing, wall, wall hanging and ceiling hanging sign, with
   * text, in front of a white concrete wall, the HUD hidden. One column per wood type (west to east: greenheart, skyroot, bloodshroom, enderbark), one
   * row per sign kind (bottom to top: standing, wall, wall hanging, ceiling hanging). Asserts each sign shows its wood color in its cell and no
   * missing texture magenta anywhere in the frame (a missing model draws the purple and black cube, a missing texture the checker).
   */
  private static class WoodSignsScenario implements UiTestScenario {
    private static final String NAME = "wood_signs";
    private final BlockPos origin = SITE.offset(320, 0, 0);
    private static final List<String> WOODS = List.of("greenheart", "skyroot", "bloodshroom", "enderbark");
    private static final List<String> KINDS = List.of("standing", "wall", "wall_hanging", "ceiling_hanging");

    private static List<WoodBlockObject> woods() {
      return List.of(TinkerWorld.greenheart, TinkerWorld.skyroot, TinkerWorld.bloodshroom, TinkerWorld.enderbark);
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() + 7.5) + " " + (origin.getY() + 1) + " " + (origin.getZ() + 8.5));
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState concrete = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
        // the saved world persists across runs: clear the site, then the floor and the back wall
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-3, 0, -1), origin.offset(15, 7, 9))) {
          level.setBlockAndUpdate(pos, air);
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-3, 0, -1), origin.offset(15, 0, 9))) {
          level.setBlockAndUpdate(pos, concrete);
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-3, 1, 0), origin.offset(15, 7, 0))) {
          level.setBlockAndUpdate(pos, concrete);
        }
        List<WoodBlockObject> woods = woods();
        for (int i = 0; i < woods.size(); i++) {
          WoodBlockObject wood = woods.get(i);
          int x = 1 + 4 * i;
          // supports first, so no sign breaks on a neighbour update
          level.setBlockAndUpdate(origin.offset(x - 1, 3, 1), concrete);
          level.setBlockAndUpdate(origin.offset(x, 5, 1), concrete);
          List<BlockPos> signs = List.of(origin.offset(x, 1, 1), origin.offset(x, 2, 1), origin.offset(x, 3, 1), origin.offset(x, 4, 1));
          level.setBlockAndUpdate(signs.get(0), wood.getSign().defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
          level.setBlockAndUpdate(signs.get(1), wood.getWallSign().defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
          level.setBlockAndUpdate(signs.get(2), wood.getWallHangingSign().defaultBlockState().setValue(WallHangingSignBlock.FACING, Direction.SOUTH));
          level.setBlockAndUpdate(signs.get(3), wood.getHangingSign().defaultBlockState().setValue(CeilingHangingSignBlock.ROTATION, 0));
          for (int kind = 0; kind < signs.size(); kind++) {
            if (!(level.getBlockEntity(signs.get(kind)) instanceof SignBlockEntity sign)) {
              throw new IllegalStateException(NAME + ": no sign block entity for the " + WOODS.get(i) + " " + KINDS.get(kind) + " sign at " + signs.get(kind));
            }
            sign.setText(SignText.EMPTY.asMutable().setLine(1, Component.literal(WOODS.get(i))).setLine(2, Component.literal(KINDS.get(kind))).asImmutable(), SignTextSlot.FRONT);
            level.sendBlockUpdated(signs.get(kind), sign.getBlockState(), sign.getBlockState(), 3);
          }
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 40; // chunk rebuild and sign text sync
    }

    @Override
    public void open(UiTestContext ctx) {
      // every sign block must still stand (a missing support breaks it into an item)
      ClientLevel level = Objects.requireNonNull(ctx.mc().level);
      for (int i = 0; i < WOODS.size(); i++) {
        for (int kind = 0; kind < KINDS.size(); kind++) {
          BlockPos pos = origin.offset(1 + 4 * i, 1 + kind, 1);
          if (!(level.getBlockEntity(pos) instanceof SignBlockEntity)) {
            throw new IllegalStateException(NAME + ": the " + WOODS.get(i) + " " + KINDS.get(kind) + " sign is not on the client at " + pos + ", found " + level.getBlockState(pos));
          }
        }
      }
      ctx.setHudHidden(true);
      ctx.lookAt(new net.minecraft.world.phys.Vec3(origin.getX() + 7.5, origin.getY() + 3, origin.getZ() + 1.5));
    }

    @Override
    public int settleTicks() {
      return 20;
    }

    /** Centers of the sign boards in frame pixels as captured at 1280x720, by wood (west to east) then kind (bottom to top) */
    private static final float[][] CENTERS = {
      {196, 224, 200, 203}, {492, 501, 493, 494}, {788, 779, 787, 787}, {1084, 1056, 1095, 1077}};
    /** Row centers of the sign cells in frame pixels, bottom (standing) to top (ceiling hanging) */
    private static final float[] ROWS = {446, 394, 337, 262};
    /** Half size of a cell in frame pixels, inside the smallest board (the wall sign) */
    private static final float HALF_WIDTH = 18, HALF_HEIGHT = 8;
    /** Wood colors as captured, by wood type */
    private static final List<IntPredicate> WOOD_COLORS = List.of(
      hued(85, 150, 0.35f, 80), hued(170, 200, 0.4f, 80), hued(0, 15, 0.5f, 80).or(hued(345, 360, 0.5f, 80)),
      // enderbark is near black, the wall behind is white concrete
      color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) < 90);

    @Override
    public void close(UiTestContext ctx) {
      List<String> problems = new ArrayList<>();
      try (NativeImage image = ctx.captureFrame()) {
        int magenta = countFrameRegion(image, new float[] {0, 0, 1, 1}, NAME + ": missing texture magenta", MISSING_MAGENTA);
        if (magenta > 0) {
          problems.add(magenta + " missing texture pixels in the frame");
        }
        for (int i = 0; i < WOODS.size(); i++) {
          for (int kind = 0; kind < KINDS.size(); kind++) {
            float x = CENTERS[i][kind], y = ROWS[kind];
            float[] cell = {(x - HALF_WIDTH) / 1280f, (y - HALF_HEIGHT) / 720f, (x + HALF_WIDTH) / 1280f, (y + HALF_HEIGHT) / 720f};
            int wood = countFrameRegion(image, cell, NAME + ": " + WOODS.get(i) + " " + KINDS.get(kind), WOOD_COLORS.get(i));
            int total = Math.round((cell[2] - cell[0]) * image.getWidth()) * Math.round((cell[3] - cell[1]) * image.getHeight());
            if (wood * 4 < total) {
              problems.add(WOODS.get(i) + " " + KINDS.get(kind) + " sign shows its wood in only " + wood + " of " + total + " pixels");
            }
          }
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems));
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
    }
  }

  /**
   * The sign edit screen of one Tinkers wood type (26.2: {@code SignEditScreen} blits {@code <ns>:textures/gui/signs/<wood>.png} instead of
   * drawing the sign model). Places a standing sign next to the player and opens its edit screen; asserts the board shows the wood color and no
   * missing texture magenta anywhere in the frame.
   * @param index  Wood type, index into {@link WoodSignsScenario#WOODS}
   */
  private record SignEditScreenScenario(int index) implements UiTestScenario {
    private static final BlockPos SIGN = SITE.offset(345, 1, 0);

    private String wood() {
      return WoodSignsScenario.WOODS.get(index);
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource("sign_edit_screen_" + wood());
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (SIGN.getX() + 0.5) + " " + SIGN.getY() + " " + (SIGN.getZ() + 2.5) + " 180 0");
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState concrete = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(SIGN.offset(-2, 0, -2), SIGN.offset(2, 3, 4))) {
          level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(SIGN.offset(-2, -1, -2), SIGN.offset(2, -1, 4))) {
          level.setBlockAndUpdate(pos, concrete);
        }
        level.setBlockAndUpdate(SIGN, WoodSignsScenario.woods().get(index).getSign().defaultBlockState().setValue(StandingSignBlock.ROTATION, 8));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      if (!(Objects.requireNonNull(ctx.mc().level).getBlockEntity(SIGN) instanceof SignBlockEntity sign)) {
        throw new IllegalStateException("sign_edit_screen: no " + wood() + " sign on the client at " + SIGN);
      }
      ctx.setScreen(new SignEditScreen(sign, SignTextSlot.FRONT, false));
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      String name = "sign_edit_screen_" + wood();
      if (!(ctx.screen() instanceof SignEditScreen)) {
        throw new IllegalStateException(name + ": the sign edit screen closed on its own, found " + ctx.screen());
      }
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      List<String> problems = new ArrayList<>();
      try (NativeImage image = ctx.captureFrame()) {
        int magenta = countFrameRegion(image, new float[] {0, 0, 1, 1}, name + ": missing texture magenta", MISSING_MAGENTA);
        if (magenta > 0) {
          problems.add(magenta + " missing texture pixels in the frame");
        }
        // the board: 24x12 texture pixels scaled by 3.9 around (width / 2, 90 + 27 - 13 * 3.9), sampled inside its frame
        float[] board = guiRegion(guiWidth / 2 - 40, 72, guiWidth / 2 + 40, 108, guiWidth, guiHeight);
        int woodPixels = countFrameRegion(image, board, name + ": board wood", WoodSignsScenario.WOOD_COLORS.get(index));
        int total = Math.round((board[2] - board[0]) * image.getWidth()) * Math.round((board[3] - board[1]) * image.getHeight());
        if (woodPixels * 2 < total) {
          problems.add("the board shows its wood in only " + woodPixels + " of " + total + " pixels");
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
    }
  }

  /** Fills the fluid handler of the block at the position through its capability in one committed transaction, failing unless all of it fits. */
  private static void fillFluid(ServerLevel level, BlockPos pos, @Nullable Direction side, FluidStack fluid) {
    ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
    if (handler == null) {
      throw new IllegalStateException("No fluid handler at " + pos + ", found " + level.getBlockState(pos));
    }
    int filled;
    try (Transaction tx = Transaction.openRoot()) {
      filled = handler.insert(FluidResource.of(fluid), fluid.getAmount(), tx);
      tx.commit();
    }
    if (filled != fluid.getAmount()) {
      throw new IllegalStateException(level.getBlockState(pos) + " at " + pos + " accepted only " + filled + "/" + fluid.getAmount() + " mB");
    }
  }

  /** Gets the client side block entity at the position as the given type, failing with a scenario specific message otherwise. */
  private static <T> T clientBlockEntity(UiTestContext ctx, BlockPos pos, Class<T> type, String scenario) {
    BlockEntity be = Objects.requireNonNull(ctx.mc().level).getBlockEntity(pos);
    if (!type.isInstance(be)) {
      throw new IllegalStateException(scenario + " expected a " + type.getSimpleName() + " at " + pos + " on the client, found " + be);
    }
    return type.cast(be);
  }

  /**
   * No menu: the fluid holding block entity renderers in the world, which 1.21.9 moved to extracted render states. From left to right: a melter
   * on a fuel tank holding molten gold, an alloyer holding molten cobalt, a gauge on a half full tank of molten copper, and a tank pouring molten
   * iron through a faucet into a channel, which flows sideways into a second channel and down into a casting basin. The capture is taken mid
   * pour, so the faucet stream, both channel flows and the partially filled basin show.
   */
  private static class FluidBlocksScenario implements UiTestScenario {
    private static final String NAME = "fluid_blocks";
    private final BlockPos origin = SITE.offset(110, 0, 0);
    private final BlockPos melter = origin.offset(0, 1, -3);
    private final BlockPos alloyer = origin.offset(0, 1, -1);
    private final BlockPos gauge = origin.offset(0, 1, 1);
    private final BlockPos faucet = origin.offset(0, 2, 3);
    private final BlockPos basin = origin.offset(0, 0, 4);

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() - 5) + " " + origin.getY() + " " + origin.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // the saved world persists across runs: clear the site first so every block entity starts empty
        for (int y = 0; y <= 2; y++) {
          for (int z = -3; z <= 4; z++) {
            level.setBlockAndUpdate(origin.offset(0, y, z), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(origin.offset(1, y, z), Blocks.AIR.defaultBlockState());
          }
        }
        // melter facing the camera; the fuel tank goes in after it so its shape update forms the melter (see MelterScenario)
        level.setBlockAndUpdate(melter, TinkerSmeltery.searedMelter.get().defaultBlockState().setValue(ControllerBlock.FACING, Direction.WEST));
        level.setBlockAndUpdate(melter.below(), TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, melter.below(), new FluidStack(Fluids.LAVA, 2000));
        fillFluid(level, melter, null, new FluidStack(TinkerFluids.moltenGold.get(), FluidValues.INGOT * 12));
        // alloyer facing the camera, half full
        level.setBlockAndUpdate(alloyer, TinkerSmeltery.scorchedAlloyer.get().defaultBlockState().setValue(ControllerBlock.FACING, Direction.WEST));
        level.setBlockAndUpdate(alloyer.below(), TinkerSmeltery.scorchedTank.get(TankType.FUEL_TANK).defaultBlockState());
        fillFluid(level, alloyer, null, new FluidStack(TinkerFluids.moltenCobalt.get(), FluidValues.INGOT * 24));
        // gauge on the camera side of a half full ingot tank
        BlockPos gaugeTank = gauge.east();
        level.setBlockAndUpdate(gaugeTank, TinkerSmeltery.searedTank.get(TankType.INGOT_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, gaugeTank, new FluidStack(TinkerFluids.moltenCopper.get(), FluidValues.INGOT * 24));
        level.setBlockAndUpdate(gauge, TinkerSmeltery.obsidianGauge.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        // pour rig, built bottom up: basin, the channel above it flowing down, the channel feeding it, the source tank and its faucet.
        // 7 ingots never fill the 9 ingot block cast, so the basin stays partially filled
        level.setBlockAndUpdate(basin, TinkerSmeltery.searedBasin.get().defaultBlockState());
        level.setBlockAndUpdate(basin.above(), TinkerSmeltery.searedChannel.get().defaultBlockState()
          .setValue(ChannelBlock.DOWN, true).setValue(ChannelBlock.NORTH, ChannelBlock.ChannelConnection.IN));
        level.setBlockAndUpdate(faucet.below(), TinkerSmeltery.searedChannel.get().defaultBlockState()
          .setValue(ChannelBlock.SOUTH, ChannelBlock.ChannelConnection.OUT));
        BlockPos source = faucet.east();
        level.setBlockAndUpdate(source, TinkerSmeltery.searedTank.get(TankType.INGOT_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, source, new FluidStack(TinkerFluids.moltenIron.get(), FluidValues.INGOT * 7));
        level.setBlockAndUpdate(faucet, TinkerSmeltery.searedFaucet.get().defaultBlockState().setValue(FaucetBlock.FACING, Direction.WEST));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 30; // block entity data sync + chunk remesh
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(faucet); // opens the tap
      ctx.lookAt(origin.offset(0, 1, 1));
    }

    @Override
    public int settleTicks() {
      return 40; // the 630 mB source pours at 10 mB per tick, so this is mid pour
    }

    @Override
    public void close(UiTestContext ctx) {
      // every renderer must have something to draw, else the capture says nothing
      if (clientBlockEntity(ctx, melter, MelterBlockEntity.class, NAME).getTank().getFluid().isEmpty()) {
        throw new IllegalStateException(NAME + ": the melter tank is empty on the client");
      }
      if (clientBlockEntity(ctx, alloyer, AlloyerBlockEntity.class, NAME).getTank().getFluid().isEmpty()) {
        throw new IllegalStateException(NAME + ": the alloyer tank is empty on the client");
      }
      if (!clientBlockEntity(ctx, faucet, FaucetBlockEntity.class, NAME).isPouring()) {
        throw new IllegalStateException(NAME + ": the faucet is not pouring at capture");
      }
      int basinFluid = clientBlockEntity(ctx, basin, CastingBlockEntity.class, NAME).getTank().getFluid().getAmount();
      if (basinFluid <= 0 || basinFluid >= FluidValues.INGOT * 7) {
        throw new IllegalStateException(NAME + ": expected the basin partially filled through the channels at capture, found " + basinFluid + " mB");
      }
      // the stream from the faucet down to the channel
      Vec3 stream = Vec3.atBottomCenterOf(faucet);
      try (NativeImage image = ctx.captureFrame()) {
        WornArmorScenario.assertFrameRegion(image, RenderPathScenarios.projectedRegion(ctx.mc(), 0, stream.add(0, 0.05, -0.05), stream.add(0, -0.3, 0.05)),
          NAME + ": molten iron stream", color -> ARGB.red(color) >= 100 && ARGB.red(color) - Math.max(ARGB.green(color), ARGB.blue(color)) >= 60);
      }
    }
  }

  /**
   * No menu: a casting table (ingot cast) and a casting basin filled with molten gold through their fluid capability, captured while the
   * recipe output fades in tinted orange to white. The game is frozen with {@code /tick freeze} once the table is past half its cooling
   * time, so the capture always shows the table mid fade (and the slower basin earlier in its fade).
   */
  private static class CastingCoolingScenario implements UiTestScenario {
    private final String name;
    private final BlockPos table;
    private final BlockPos basin;
    private final BlockPos origin;
    /** If true, the outputs are an enchanted looking ingot and a slime block, whose own quads are translucent, instead of the gold ingot and block */
    private final boolean special;
    private final Consumer<ClientTickEvent.Post> freezer = this::freezeWhenHalfCooled;
    private boolean frozen = false;

    /** Top of the casting table, as fractions of the frame */
    private static final float[] TABLE_REGION = {350 / 1280f, 266 / 720f, 560 / 1280f, 300 / 720f};
    /** Purple glint over the orange tinted gold: blue close to or above green (about 900 pixels as captured, 0 without the glint) */
    private static final IntPredicate GLINT = color -> ARGB.red(color) - ARGB.green(color) >= 40 && ARGB.blue(color) >= ARGB.green(color) - 29;
    private static final int MIN_GLINT_PIXELS = 150;

    private CastingCoolingScenario(String name, BlockPos origin, boolean special) {
      this.name = name;
      this.origin = origin;
      this.table = origin.offset(0, 0, -1);
      this.basin = origin.offset(0, 0, 1);
      this.special = special;
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource(name);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      frozen = false;
      ctx.sendCommand("tp @s " + (origin.getX() - 3) + " " + origin.getY() + " " + origin.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // replace both blocks so leftovers of a previous run (outputs, casts) are gone
        level.setBlockAndUpdate(table, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(basin, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(table, TinkerSmeltery.searedTable.get().defaultBlockState());
        level.setBlockAndUpdate(basin, TinkerSmeltery.searedBasin.get().defaultBlockState());
        if (level.getBlockEntity(table) instanceof CastingBlockEntity casting) {
          casting.setItem(CastingBlockEntity.INPUT, new ItemStack(TinkerSmeltery.ingotCast.get()));
        } else {
          throw new IllegalStateException("Expected casting table at " + table + ", found " + level.getBlockEntity(table));
        }
        if (special && level.getBlockEntity(basin) instanceof CastingBlockEntity basinCasting) {
          basinCasting.setItem(CastingBlockEntity.INPUT, new ItemStack(TinkerWorld.congealedSlime.get(SlimeType.EARTH)));
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // a full fill starts the recipe on commit
        fillFluid(level, table, Direction.UP, new FluidStack(TinkerFluids.moltenGold.get(), FluidValues.INGOT));
        fillFluid(level, basin, Direction.UP, special ? new FluidStack(TinkerFluids.earthSlime.get(), FluidValues.SLIMEBALL * 5) : new FluidStack(TinkerFluids.moltenGold.get(), FluidValues.METAL_BLOCK));
      });
      ctx.lookAt(origin);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, freezer);
    }

    /** Freezes the game once the client table is past 55% of its cooling time; the renderer fades from the client timer. */
    private void freezeWhenHalfCooled(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (frozen || mc.level == null || !(mc.level.getBlockEntity(table) instanceof CastingBlockEntity casting)) {
        return;
      }
      int coolingTime = casting.getCoolingTime();
      if (special && coolingTime > 0) {
        // the stack the renderer draws while cooling
        casting.getRecipeOutput().set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
      }
      if (coolingTime > 0 && casting.getTimer() * 100 >= coolingTime * 55) {
        new UiTestContext(mc).sendCommand("tick freeze");
        frozen = true;
        NeoForge.EVENT_BUS.unregister(freezer);
      }
    }

    @Override
    public int settleTicks() {
      return 80; // the gold ingot cools in about 65 ticks, the freeze lands past half of it
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!frozen) {
        throw new IllegalStateException(name + ": the casting table never got past half its cooling time");
      }
      for (BlockPos pos : List.of(table, basin)) {
        CastingBlockEntity casting = clientBlockEntity(ctx, pos, CastingBlockEntity.class, name);
        if (casting.getCoolingTime() <= 0 || casting.getTimer() <= 0 || casting.getTimer() >= casting.getCoolingTime()
            || !casting.getItem(CastingBlockEntity.OUTPUT).isEmpty() || casting.getRecipeOutput().isEmpty()) {
          throw new IllegalStateException(name + ": expected the casting at " + pos + " mid cooling, found timer " + casting.getTimer() + "/" + casting.getCoolingTime()
                                          + ", output " + casting.getItem(CastingBlockEntity.OUTPUT) + ", recipe output " + casting.getRecipeOutput());
        }
      }
      if (special) {
        try (NativeImage image = ctx.captureFrame()) {
          int glint = countFrameRegion(image, TABLE_REGION, name + ": glint on the cooling ingot", GLINT);
          if (glint < MIN_GLINT_PIXELS) {
            throw new IllegalStateException(name + ": no glint on the half transparent cooling ingot, " + glint + " pixels (expected at least " + MIN_GLINT_PIXELS + ")");
          }
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(freezer);
      ctx.sendCommand("tick unfreeze");
    }
  }

  /**
   * No menu: the smeltery tank fluids drawn in the world by {@code HeatingStructureBlockEntityRenderer} / {@code SmelteryTankRenderer}. A smeltery
   * with a 1x1x3 inside (open top, empty fuel tank so nothing alloys) holds a third of molten cobalt at the bottom and a third of ichor, a gas,
   * above it; the camera looks through a column of seared glass in the west wall. Asserts the cobalt layer is blue, the gas layer is ichor
   * orange and the empty top third shows neither.
   */
  private static class SmelteryTankWorldScenario implements UiTestScenario {
    private static final String NAME = "smeltery_tank_world";
    private final BlockPos origin = SITE.offset(190, 0, 0);
    private final BlockPos controller = origin.offset(1, 1, 2);
    /** Each fluid fills a third of the 1x1x3 inside (12 ingots per block) */
    private static final int LAYER = FluidValues.INGOT * 12;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() - 2.5) + " " + origin.getY() + " " + (origin.getZ() + 1.5));
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // the saved world persists across runs: clear the site first so the controller starts with an empty tank
        for (int x = 0; x < 3; x++) {
          for (int y = 0; y <= 3; y++) {
            for (int z = 0; z < 3; z++) {
              level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
          }
        }
        BlockState bricks = TinkerSmeltery.searedBricks.get().defaultBlockState();
        BlockState glass = TinkerSmeltery.searedGlass.get().defaultBlockState();
        for (int x = 0; x < 3; x++) {
          for (int z = 0; z < 3; z++) {
            level.setBlockAndUpdate(origin.offset(x, 0, z), bricks);
            // walls 3 high around the 1x1 inside, the west middle column is glass for the camera
            if (x != 1 || z != 1) {
              for (int y = 1; y <= 3; y++) {
                level.setBlockAndUpdate(origin.offset(x, y, z), x == 0 && z == 1 ? glass : bricks);
              }
            }
          }
        }
        // empty fuel tank in the east wall: the structure needs a tank, no fuel keeps the fluids from alloying
        level.setBlockAndUpdate(origin.offset(2, 1, 1), TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        level.setBlockAndUpdate(controller, TinkerSmeltery.smelteryController.get().defaultBlockState().setValue(ControllerBlock.FACING, Direction.SOUTH));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // ticks for the multiblock structure to finish forming, see SmelteryScenario
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.runOnServer(() -> {
        if (!(ctx.serverLevel().getBlockEntity(controller) instanceof HeatingStructureBlockEntity smeltery) || smeltery.getStructure() == null) {
          throw new IllegalStateException(NAME + ": expected a formed smeltery at " + controller + ", found " + ctx.serverLevel().getBlockEntity(controller));
        }
        // bottom up: the liquid first, then the gas
        for (FluidStack fluid : List.of(new FluidStack(TinkerFluids.moltenCobalt.get(), LAYER), new FluidStack(TinkerFluids.ichor.get(), LAYER))) {
          int filled;
          try (Transaction tx = Transaction.openRoot()) {
            filled = smeltery.getTank().insert(FluidResource.of(fluid), fluid.getAmount(), tx);
            tx.commit();
          }
          if (filled != fluid.getAmount()) {
            throw new IllegalStateException(NAME + ": the smeltery tank accepted only " + filled + "/" + fluid.getAmount() + " mB of " + fluid);
          }
        }
      });
      // center of the middle glass block, the gas layer
      ctx.lookAt(origin.offset(0, 2, 1));
    }

    @Override
    public int settleTicks() {
      return 20; // tank sync
    }

    /** Molten cobalt through the glass, as fractions of the frame: average #3875BE as captured */
    private static final float[] LIQUID_REGION = {600 / 1280f, 470 / 720f, 680 / 1280f, 540 / 720f};
    private static final IntPredicate COBALT = hued(195, 240, 0.4f, 60);
    /** Ichor through the glass: average #C84507 as captured */
    private static final float[] GAS_REGION = {600 / 1280f, 320 / 720f, 680 / 1280f, 400 / 720f};
    private static final IntPredicate ICHOR = hued(10, 45, 0.4f, 80);
    /** Empty top third of the inside, just above the gas: the dark far wall (higher up, the sky shows through the open top) */
    private static final float[] EMPTY_REGION = {600 / 1280f, 262 / 720f, 680 / 1280f, 300 / 720f};

    @Override
    public void close(UiTestContext ctx) {
      // the client tank must hold both fluids, one of them a gas, else the capture says nothing about the gas path
      List<FluidStack> fluids = clientBlockEntity(ctx, controller, HeatingStructureBlockEntity.class, NAME).getTank().getFluids();
      if (fluids.size() != 2 || !fluids.get(1).getFluid().getFluidType().isLighterThanAir() || fluids.get(0).getFluid().getFluidType().isLighterThanAir()) {
        throw new IllegalStateException(NAME + ": expected a liquid below a gas in the client tank, found " + fluids);
      }
      // the frame just captured is still in the main target
      try (NativeImage image = ctx.captureFrame()) {
        WornArmorScenario.assertFrameRegion(image, LIQUID_REGION, NAME + ": molten cobalt layer", COBALT);
        WornArmorScenario.assertFrameRegion(image, GAS_REGION, NAME + ": ichor gas layer", ICHOR);
        WornArmorScenario.assertFrameRegion(image, EMPTY_REGION, NAME + ": empty top of the tank", ICHOR.negate().and(COBALT.negate()));
      }
    }
  }

  /** Screen that draws nothing and does not pause the game, so the world keeps running behind it without the vanilla attack key handling. */
  private static class PassThroughScreen extends Screen {
    private PassThroughScreen() {
      super(Component.empty());
    }

    @Override
    public boolean isPauseScreen() {
      return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {}
  }

  /**
   * No menu: the player holds a sledge hammer (3x3) and looks at the center of a 3x3 stone wall, so the extra block outlines from
   * {@code ToolRenderEvents} (1.21.9: a custom block outline renderer) draw around the 8 neighbors next to the vanilla outline, black or with the
   * high contrast outline option. With {@code breaking}, the center block is mined to half progress in survival, so the extra block breaking
   * overlay shows too. Mining runs behind a {@link PassThroughScreen}: with no screen, vanilla stops any mining every tick the attack key is up.
   */
  private static class AoeOutlineScenario implements UiTestScenario {
    private final String name;
    private final BlockPos center;
    private final boolean highContrast;
    private final boolean breaking;
    /** Block of the wall */
    private final Block block;
    private final Consumer<ClientTickEvent.Post> miner = this::mineTick;
    private boolean previousHighContrast;
    private boolean started;

    private AoeOutlineScenario(String name, BlockPos center, boolean highContrast, boolean breaking, Block block) {
      this.name = name;
      this.center = center.above();
      this.highContrast = highContrast;
      this.breaking = breaking;
      this.block = block;
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource(name);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      started = false;
      previousHighContrast = ctx.mc().options.highContrastBlockOutline().get();
      ctx.mc().options.highContrastBlockOutline().set(highContrast);
      // survival: creative breaks blocks instantly
      ctx.sendCommand("gamemode survival");
      ctx.sendCommand("tp @s " + (center.getX() - 3) + " " + (center.getY() - 1) + " " + center.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        for (int y = -1; y <= 1; y++) {
          for (int z = -1; z <= 1; z++) {
            level.setBlockAndUpdate(center.offset(0, y, z), block.defaultBlockState());
          }
        }
        // outside the 3x3: a face of the same block in the same light that no breaking overlay touches, the control for the crack asserts
        level.setBlockAndUpdate(control(), breaking ? block.defaultBlockState() : Blocks.AIR.defaultBlockState());
        ToolStack hammer = ToolStack.createTool(TinkerTools.sledgeHammer.get(), TinkerTools.sledgeHammer.get().getToolDefinition(), MaterialNBT.of(
          MaterialVariant.of(MaterialIds.iron, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.iron, ""), MaterialVariant.of(MaterialIds.iron, "")));
        Inventory inventory = level.getServer().getPlayerList().getPlayers().getFirst().getInventory();
        inventory.clearContent();
        inventory.setItem(0, hammer.createStack());
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.player().getInventory().setSelectedSlot(0);
      ctx.lookAt(center);
      if (breaking) {
        ctx.setScreen(new PassThroughScreen());
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, miner);
      }
    }

    /** Starts mining the center block, then keeps mining until half way and stops there, leaving the progress in place. */
    private void mineTick(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      MultiPlayerGameMode gameMode = mc.gameMode;
      if (gameMode == null || !(UiTestContext.current().screen() instanceof PassThroughScreen)) {
        return;
      }
      if (!started) {
        gameMode.startDestroyBlock(center, Direction.WEST);
        started = true;
      } else if (gameMode.getDestroyStage() >= 5) {
        NeoForge.EVENT_BUS.unregister(miner);
      } else {
        gameMode.continueDestroyBlock(center, Direction.WEST);
      }
    }

    @Override
    public int settleTicks() {
      return breaking ? 60 : 20;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.mc().hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(center)) {
        throw new IllegalStateException(name + " expected the crosshair on " + center + ", found " + ctx.mc().hitResult);
      }
      if (!ctx.player().getMainHandItem().is(TinkerTools.sledgeHammer.get())) {
        throw new IllegalStateException(name + " expected a sledge hammer in the main hand, found " + ctx.player().getMainHandItem());
      }
      if (breaking) {
        MultiPlayerGameMode gameMode = Objects.requireNonNull(ctx.mc().gameMode);
        // MIN_CRACKS was calibrated at stage 5 (where mineTick stops), an earlier stage cracks too little for it
        if (!gameMode.isDestroying() || gameMode.getDestroyStage() < 5) {
          throw new IllegalStateException(name + " expected the center block mined to stage 5, found stage " + gameMode.getDestroyStage());
        }
        assertCracks(ctx);
      }
      ctx.setScreen(null);
    }

    /** If true, the wall is see-through: its faces show the grass or the sky behind, so only the top row, in front of the sky, is measured */
    private boolean translucent() {
      return block == Blocks.ICE;
    }

    /** Block of the wall's material left of the 3x3 wall, outside the hammer's area */
    private BlockPos control() {
      return center.offset(0, translucent() ? 1 : 0, -2);
    }

    /** Crack pixels of the breaking overlay: the destroy stage texture multiplied onto stone, darker than any stone texel in this light */
    private static final IntPredicate CRACK = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) < 55;
    /** Crack pixels on ice in front of the sky: brightest channel 140-149 as captured (35 % of a face at stage 5), the clean ice 170-179 */
    private static final IntPredicate ICE_CRACK = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) < 158;
    /** Minimum share of crack pixels on a mined face (stage 5: about 28 %), and the most allowed on the untouched control face */
    private static final double MIN_CRACKS = 0.1, MAX_CONTROL_CRACKS = 0.03;

    /**
     * The extra block breaking overlay ({@code ToolRenderEvents}, 26.2: {@code SubmitNodeCollector#submitBreakingBlockModel} from the client level's
     * destroying blocks) must crack the neighbors like vanilla cracks the center block, while the control block outside the 3x3 stays clean. Checks
     * the middle of each west face (away from the outlines) in the top and middle rows; the bottom row sits behind the hotbar and hearts.
     */
    private void assertCracks(UiTestContext ctx) {
      IntPredicate crack = translucent() ? ICE_CRACK : CRACK;
      try (NativeImage image = ctx.captureFrame()) {
        List<String> problems = new ArrayList<>();
        double control = RenderPathScenarios.regionStats(image, RenderPathScenarios.westFaceRegion(ctx.mc(), control(), 0.25), name + ": control face outside the 3x3", crack).share();
        if (control > MAX_CONTROL_CRACKS) {
          problems.add(String.format(Locale.ROOT, "control face %.1f%% cracks", control * 100));
        }
        for (int y = translucent() ? 1 : 0; y <= 1; y++) {
          for (int z = -1; z <= 1; z++) {
            BlockPos pos = center.offset(0, y, z);
            double cracks = RenderPathScenarios.regionStats(image, RenderPathScenarios.westFaceRegion(ctx.mc(), pos, 0.25), name + ": face at " + y + "," + z, crack).share();
            if (cracks < MIN_CRACKS) {
              problems.add(String.format(Locale.ROOT, "%s face at %d,%d %.1f%% cracks", y == 0 && z == 0 ? "mined (vanilla)" : "extra", y, z, cracks * 100));
            }
          }
        }
        if (!problems.isEmpty()) {
          throw new IllegalStateException(name + ": breaking overlay wrong, " + String.join("; ", problems));
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(miner);
      ctx.setScreen(null);
      ctx.mc().options.highContrastBlockOutline().set(previousHighContrast);
      ctx.clearInventory();
      ctx.sendCommand("gamemode creative");
    }
  }

  /**
   * Input checks on the tinker station with synthetic events (1.21.9 event based input): picks up a stack from the player inventory,
   * double-clicks the emptied slot to gather the matching stacks (vanilla takes the double click from the event since 1.21.9, the
   * Tinkers screens forward it), then clicks the station tab with the stack still carried, which must not drop it ({@code hasClickedOutside}).
   * Captures the screen with the gathered stack on the cursor.
   */
  private static class StationCarriedClicksScenario implements UiTestScenario {
    private static final String NAME = "station_carried_clicks";
    /** Cobblestone stacks placed in the first main inventory slots, gathered into one stack */
    private static final int[] COUNTS = {10, 20, 5};
    /** First main inventory slot, after the hotbar */
    private static final int FIRST_SLOT = 9;
    private final BlockPos pos = SITE.offset(140, 0, 0);
    private final Consumer<ClientTickEvent.Post> clicker = this::clickTick;
    private int step = 0;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, STATION);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      step = 0;
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        level.setBlockAndUpdate(pos, TinkerTables.tinkerStation.get().defaultBlockState());
        Inventory inventory = level.getServer().getPlayerList().getPlayers().getFirst().getInventory();
        inventory.clearContent();
        for (int i = 0; i < COUNTS.length; i++) {
          inventory.setItem(FIRST_SLOT + i, new ItemStack(Items.COBBLESTONE, COUNTS[i]));
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, clicker);
    }

    /** Finds the menu slot showing the given player inventory slot */
    @Nullable
    private static Slot playerSlot(AbstractContainerMenu menu, int index) {
      for (Slot slot : menu.slots) {
        if (slot.container instanceof Inventory && slot.getContainerSlot() == index) {
          return slot;
        }
      }
      return null;
    }

    /** Presses and releases the left mouse button at the GUI position */
    private static void click(AbstractContainerScreen<?> screen, double x, double y, boolean doubleClick) {
      MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
      screen.mouseClicked(event, doubleClick);
      screen.mouseReleased(event);
    }

    /** One click per tick once the menu is synced, so each click's slot change is applied before the next */
    private void clickTick(ClientTickEvent.Post event) {
      if (!(UiTestContext.current().screen() instanceof TinkerStationScreen screen)) {
        return;
      }
      Slot first = playerSlot(screen.getMenu(), FIRST_SLOT);
      switch (step) {
        case 0 -> {
          if (first == null || !first.getItem().is(Items.COBBLESTONE) || first.getItem().getCount() != COUNTS[0]) {
            return; // menu contents not synced yet
          }
          click(screen, screen.getLeftPos() + first.x + 8, screen.getTopPos() + first.y + 8, false);
          step = 1;
        }
        case 1 -> {
          Objects.requireNonNull(first);
          click(screen, screen.getLeftPos() + first.x + 8, screen.getTopPos() + first.y + 8, true);
          step = 2;
        }
        default -> {
          TinkerTabsWidget tabs = screen.children().stream().filter(TinkerTabsWidget.class::isInstance).map(TinkerTabsWidget.class::cast)
            .findFirst().orElseThrow(() -> new IllegalStateException(NAME + ": the station has no tabs widget"));
          Rect2i area = tabs.getArea();
          click(screen, area.getX() + area.getWidth() / 2.0, area.getY() + area.getHeight() / 2.0, false);
          step = 3;
          NeoForge.EVENT_BUS.unregister(clicker);
        }
      }
    }

    @Override
    public int settleTicks() {
      return 30; // menu round trip + three clicks + slot sync
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof TinkerStationScreen screen)) {
        throw new IllegalStateException(NAME + " expected TinkerStationScreen at capture, found " + ctx.screen());
      }
      if (step != 3) {
        throw new IllegalStateException(NAME + " stopped at click step " + step);
      }
      int total = COUNTS[0] + COUNTS[1] + COUNTS[2];
      ItemStack carried = screen.getMenu().getCarried();
      if (!carried.is(Items.COBBLESTONE) || carried.getCount() != total) {
        throw new IllegalStateException(NAME + " expected " + total + " gathered cobblestone on the cursor, found " + carried);
      }
      for (Slot slot : screen.getMenu().slots) {
        if (slot.container instanceof Inventory && slot.getItem().is(Items.COBBLESTONE)) {
          throw new IllegalStateException(NAME + ": the double click left " + slot.getItem() + " in inventory slot " + slot.getContainerSlot());
        }
      }
      List<ItemEntity> dropped = ctx.player().level().getEntitiesOfClass(ItemEntity.class, ctx.player().getBoundingBox().inflate(16));
      if (!dropped.isEmpty()) {
        throw new IllegalStateException(NAME + ": the tab click dropped " + dropped.getFirst().getItem());
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(clicker);
      ctx.setScreen(null);
      ctx.clearInventory();
    }
  }

  /**
   * JEI and the fluid tanks of our screens: opens a melter on a lava fuel tank, finds the fuel gauge through
   * {@code IScreenWithFluidTank} and asks JEI's screen helper (which calls {@code GuiContainerTankHandler}) what is under the
   * mouse there. The clickable lava must cover that point in screen coordinates, which is what JEI's own mouse-over check uses.
   * Then presses JEI's show uses key (U) over the gauge through the screen key event JEI listens to; the capture is the JEI recipes
   * GUI on the uses of lava.
   */
  private static class JeiTankClickableScenario implements UiTestScenario {
    private static final String NAME = "jei_tank_clickable";
    private final BlockPos pos = SITE.offset(146, 1, 0);
    private final Consumer<ClientTickEvent.Post> poller = this::pressWhenReady;
    private boolean pressed = false;
    @Nullable
    private String failure = null;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI, FLUID);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      pressed = false;
      failure = null;
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + (pos.getY() - 1) + " " + pos.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // same rig as the melter scenario: the tank placed after the melter forms it
        level.setBlockAndUpdate(pos, TinkerSmeltery.searedMelter.get().defaultBlockState());
        BlockPos fuel = pos.below();
        level.setBlockAndUpdate(fuel, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
        SmelteryRigs.fillTank(level, fuel, new FluidStack(Fluids.LAVA, 4000));
      });
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    /** Point of the screen showing lava, or null if the gauge has not received the fuel yet */
    private static int @Nullable [] findLava(MelterScreen screen) {
      for (int y = screen.getTopPos(); y < screen.getTopPos() + screen.getImageHeight(); y++) {
        for (int x = screen.getLeftPos(); x < screen.getLeftPos() + screen.getImageWidth(); x++) {
          IScreenWithFluidTank.FluidLocation fluid = screen.getFluidUnderMouse(x, y);
          if (fluid != null && fluid.fluid().is(Fluids.LAVA)) {
            return new int[] { x, y };
          }
        }
      }
      return null;
    }

    /** Once the gauge shows lava: checks JEI's clickable ingredient there, then presses the show uses key over it */
    private void pressWhenReady(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (pressed || !(UiTestContext.current().screen() instanceof MelterScreen screen)) {
        return;
      }
      int[] point = findLava(screen);
      if (point == null) {
        return;
      }
      pressed = true;
      NeoForge.EVENT_BUS.unregister(poller);
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        failure = "JEI runtime not captured - onRuntimeAvailable never fired";
        return;
      }
      List<IClickableIngredient<?>> clickables = runtime.getScreenHelper().getClickableIngredientUnderMouse(screen, point[0], point[1]).toList();
      IClickableIngredient<?> lava = clickables.stream()
        .filter(clickable -> clickable.getTypedIngredient().getIngredient(NeoForgeTypes.FLUID_STACK).filter(fluid -> fluid.is(Fluids.LAVA)).isPresent())
        .findFirst().orElse(null);
      if (lava == null) {
        failure = "JEI found no lava under the melter fuel gauge at " + point[0] + "," + point[1] + ", found " + clickables;
        return;
      }
      Rect2i area = lava.getArea();
      if (!area.contains(point[0], point[1])) {
        failure = "JEI's clickable lava area (" + area.getX() + "," + area.getY() + " " + area.getWidth() + "x" + area.getHeight()
                  + ") does not contain the mouse at " + point[0] + "," + point[1] + " - not in screen coordinates";
        return;
      }
      new UiTestContext(mc).moveMouse(point[0] + 0.5, point[1] + 0.5);
      // as KeyboardHandler would: screen key events go Pre, the screen, then Post (where JEI handles its hotkeys)
      KeyEvent key = new KeyEvent(InputConstants.KEY_U, 0, 0);
      if (!NeoForge.EVENT_BUS.post(new ScreenEvent.KeyPressed.Pre(screen, key)).isCanceled() && !screen.keyPressed(key)) {
        NeoForge.EVENT_BUS.post(new ScreenEvent.KeyPressed.Post(screen, key));
      }
    }

    @Override
    public int settleTicks() {
      return 40; // menu round trip + fuel sync + recipes GUI
    }

    @Override
    public void close(UiTestContext ctx) {
      if (failure != null) {
        throw new IllegalStateException(NAME + ": " + failure);
      }
      if (!pressed) {
        throw new IllegalStateException(NAME + ": the melter fuel gauge never showed lava, found screen " + ctx.screen());
      }
      if (!(ctx.screen() instanceof IRecipesGui)) {
        throw new IllegalStateException(NAME + ": the show uses key over the lava gauge did not open the JEI recipes GUI, found " + ctx.screen());
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      ctx.parkMouse();
      ctx.setScreen(null);
    }
  }

  /**
   * JEI recipe transfer into the crafting station from its side inventory: the only planks are in a chest next to the station
   * (a native slot over NeoForge's {@code VanillaContainerWrapper} around the chest's {@code Container}, set directly, from
   * {@code IModifiableItemHandlerProvider.find}). JEI's transfer handler for the vanilla stick recipe ({@code CraftingStationTransferInfo})
   * must accept the recipe and move both planks into the grid, and the server must report the transfer as a success (JEI 27 context path).
   * Inventories exposing only a native {@code ResourceHandler} get a side inventory set through transactions since transfer phase 6, covered
   * by the {@code side_inventory_*} gametests.
   */
  private static class JeiRecipeTransferScenario implements UiTestScenario {
    private static final String NAME = "jei_recipe_transfer";
    private static final Identifier STICK = Identifier.withDefaultNamespace("stick");
    private final BlockPos pos = SITE.offset(150, 0, 0);
    private final BlockPos chest = pos.south();
    private final Consumer<ClientTickEvent.Post> poller = this::transferWhenReady;
    private boolean transferred = false;
    @Nullable
    private UiTestTransferContext<?,?> transfer = null;
    @Nullable
    private String failure = null;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI, STATION);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      transferred = false;
      transfer = null;
      failure = null;
      ctx.clearInventory();
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        level.setBlockAndUpdate(pos, TinkerTables.craftingStation.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof CraftingStationBlockEntity station)) {
          throw new IllegalStateException("Expected crafting station at " + pos + ", found " + level.getBlockEntity(pos));
        }
        for (int i = 0; i < 9; i++) {
          station.setItem(i, ItemStack.EMPTY);
        }
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        if (!(level.getBlockEntity(chest) instanceof ChestBlockEntity chestBE)) {
          throw new IllegalStateException("Expected chest at " + chest + ", found " + level.getBlockEntity(chest));
        }
        chestBE.clearContent();
        chestBE.setItem(4, new ItemStack(Items.OAK_PLANKS, 2));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    /** Planks anywhere in the station menu outside the grid (side inventory and player inventory) */
    private static int planksOutsideGrid(CraftingStationContainerMenu menu) {
      int count = 0;
      for (int i = 10; i < menu.slots.size(); i++) {
        ItemStack stack = menu.getSlot(i).getItem();
        if (stack.is(Items.OAK_PLANKS)) {
          count += stack.getCount();
        }
      }
      return count;
    }

    /** Runs JEI's transfer of the stick recipe once the menu shows the planks in the side inventory */
    private void transferWhenReady(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (transferred || !(UiTestContext.current().screen() instanceof AbstractContainerScreen<?> screen) || !(screen.getMenu() instanceof CraftingStationContainerMenu menu)
          || planksOutsideGrid(menu) != 2 || mc.player == null) {
        return;
      }
      transferred = true;
      NeoForge.EVENT_BUS.unregister(poller);
      try {
        IJeiRuntime runtime = JeiTransfer.requireJeiRuntime();
        @SuppressWarnings("unchecked")
        AbstractContainerScreen<CraftingStationContainerMenu> stationScreen = (AbstractContainerScreen<CraftingStationContainerMenu>) screen;
        transfer = JeiTransfer.runJeiTransfer(runtime, stationScreen, RecipeTypes.CRAFTING, JeiTransfer.craftingRecipe(runtime, STICK), STICK.toString());
      } catch (IllegalStateException e) {
        failure = e.getMessage();
      }
    }

    @Override
    public int settleTicks() {
      return 30; // menu round trip + transfer packet + slot sync
    }

    @Override
    public void close(UiTestContext ctx) {
      if (failure != null) {
        throw new IllegalStateException(NAME + ": " + failure);
      }
      if (!(ctx.screen() instanceof AbstractContainerScreen<?> screen) || !(screen.getMenu() instanceof CraftingStationContainerMenu menu)) {
        throw new IllegalStateException(NAME + " expected the crafting station menu at capture, found " + ctx.screen());
      }
      if (!transferred) {
        throw new IllegalStateException(NAME + ": the side inventory never showed the 2 planks of the adjacent chest");
      }
      int inGrid = 0;
      for (int i = 0; i < 9; i++) {
        ItemStack stack = menu.getSlot(i).getItem();
        if (stack.is(Items.OAK_PLANKS)) {
          inGrid += stack.getCount();
        }
      }
      if (inGrid != 2 || planksOutsideGrid(menu) != 0) {
        throw new IllegalStateException(NAME + " expected both planks moved into the grid, found " + inGrid + " in the grid and " + planksOutsideGrid(menu) + " outside");
      }
      JeiTransfer.requireTransferSuccess(NAME, transfer);
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      ctx.setScreen(null);
    }
  }

  /**
   * JEI recipe transfer of a pickaxe into the tinker station through {@code TinkerStationTransferInfo}: the three parts JEI shows first for the
   * pickaxe tool building recipe are in the player inventory, the station keeps its default (repair) layout, whose three input slots take any item.
   * The parts must end up in the station inputs and the server must report the transfer as a success.
   */
  private static class JeiTinkerStationTransferScenario implements UiTestScenario {
    private static final String NAME = "jei_tinker_station_transfer";
    private final BlockPos pos = SITE.offset(174, 0, 0);
    private final Consumer<ClientTickEvent.Post> poller = this::transferWhenReady;
    private final List<ItemStack> parts = new ArrayList<>();
    @Nullable
    private ToolBuildingRecipe recipe = null;
    private boolean transferred = false;
    @Nullable
    private UiTestTransferContext<?,?> transfer = null;
    @Nullable
    private String failure = null;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI, STATION);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      transferred = false;
      transfer = null;
      failure = null;
      parts.clear();
      IJeiRuntime runtime = JeiTransfer.requireJeiRuntime();
      IRecipeManager recipes = runtime.getRecipeManager();
      recipe = recipes.createRecipeLookup(TConstructJEIConstants.TOOL_BUILDING).get()
        .filter(r -> r.getOutput().asItem() == TinkerTools.pickaxe.asItem()).findFirst()
        .orElseThrow(() -> new IllegalStateException(NAME + ": JEI has no pickaxe tool building recipe"));
      IRecipeSlotsView slots = recipes.createRecipeLayoutDrawable(recipes.getRecipeCategory(TConstructJEIConstants.TOOL_BUILDING), recipe, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
        .map(IRecipeLayoutDrawable::getRecipeSlotsView).orElseThrow(() -> new IllegalStateException(NAME + ": JEI could not lay out the pickaxe recipe"));
      slots.getSlotViews(RecipeIngredientRole.INPUT).forEach(view -> view.getItemStacks().filter(stack -> !stack.isEmpty()).findFirst().ifPresent(stack -> parts.add(stack.copy())));
      if (parts.size() != 3) {
        throw new IllegalStateException(NAME + ": expected the pickaxe recipe to show 3 parts, found " + parts);
      }
      ctx.clearInventory();
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      List<ItemStack> toGive = parts.stream().map(ItemStack::copy).toList();
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        level.setBlockAndUpdate(pos, TinkerTables.tinkerStation.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof Container station)) {
          throw new IllegalStateException("Expected a tinker station at " + pos + ", found " + level.getBlockEntity(pos));
        }
        station.clearContent();
        Inventory inventory = level.getServer().getPlayerList().getPlayers().getFirst().getInventory();
        for (int i = 0; i < toGive.size(); i++) {
          inventory.setItem(9 + i, toGive.get(i));
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    /** Counts the parts in the station inputs (true) or anywhere else in the menu (false) */
    private int countParts(TinkerStationContainerMenu menu, boolean inInputs) {
      int count = 0;
      for (Slot slot : menu.slots) {
        if (menu.getInputSlots().contains(slot) == inInputs) {
          ItemStack stack = slot.getItem();
          if (parts.stream().anyMatch(part -> ItemStack.isSameItemSameComponents(part, stack))) {
            count += stack.getCount();
          }
        }
      }
      return count;
    }

    /** Runs JEI's transfer of the pickaxe recipe once the menu shows the parts in the player inventory */
    private void transferWhenReady(ClientTickEvent.Post event) {
      if (transferred || recipe == null || !(UiTestContext.current().screen() instanceof AbstractContainerScreen<?> screen) || !(screen.getMenu() instanceof TinkerStationContainerMenu menu)
          || countParts(menu, false) != parts.size()) {
        return;
      }
      transferred = true;
      NeoForge.EVENT_BUS.unregister(poller);
      try {
        @SuppressWarnings("unchecked")
        AbstractContainerScreen<TinkerStationContainerMenu> stationScreen = (AbstractContainerScreen<TinkerStationContainerMenu>) screen;
        transfer = JeiTransfer.runJeiTransfer(JeiTransfer.requireJeiRuntime(), stationScreen, TConstructJEIConstants.TOOL_BUILDING, recipe, "the pickaxe");
      } catch (IllegalStateException e) {
        failure = e.getMessage();
      }
    }

    @Override
    public int settleTicks() {
      return 30; // menu round trip + transfer packet + slot sync
    }

    @Override
    public void close(UiTestContext ctx) {
      if (failure != null) {
        throw new IllegalStateException(NAME + ": " + failure);
      }
      if (!(ctx.screen() instanceof AbstractContainerScreen<?> screen) || !(screen.getMenu() instanceof TinkerStationContainerMenu menu)) {
        throw new IllegalStateException(NAME + " expected the tinker station menu at capture, found " + ctx.screen());
      }
      if (!transferred) {
        throw new IllegalStateException(NAME + ": the player inventory never showed the 3 pickaxe parts");
      }
      int inInputs = countParts(menu, true);
      int outside = countParts(menu, false);
      if (inInputs != parts.size() || outside != 0) {
        throw new IllegalStateException(NAME + " expected the 3 parts moved into the station inputs, found " + inInputs + " in the inputs and " + outside + " outside");
      }
      JeiTransfer.requireTransferSuccess(NAME, transfer);
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      ctx.setScreen(null);
      ctx.clearInventory();
    }
  }

  /**
   * JEI recipe transfer into a tool's 2x2 crafting grid (workbench modifier) through {@code ToolInventoryTransferInfo}, the path that trims the
   * recipe slots to the small grid: a pickaxe with the workbench modifier is held, 2 planks are in the player inventory, and the stick recipe must
   * move both planks into the grid with a success reported by the server.
   */
  private static class JeiToolInventoryTransferScenario implements UiTestScenario {
    private static final String NAME = "jei_tool_inventory_transfer";
    private static final Identifier STICK = Identifier.withDefaultNamespace("stick");
    private final BlockPos pos = SITE.offset(180, 0, 0);
    private final Consumer<ClientTickEvent.Post> poller = this::transferWhenReady;
    private boolean transferred = false;
    @Nullable
    private UiTestTransferContext<?,?> transfer = null;
    @Nullable
    private String failure = null;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      transferred = false;
      transfer = null;
      failure = null;
      // look straight up so the use hits the air, not a block
      ctx.sendCommand("tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " 0 -90");
      ctx.runOnServer(() -> {
        ToolStack tool = ToolStack.createTool(TinkerTools.pickaxe.get(), TinkerTools.pickaxe.get().getToolDefinition(),
          MaterialNBT.of(MaterialVariant.of(MaterialIds.cobalt, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.iron, "")));
        tool.addModifier(ModifierIds.workbench, 1);
        Inventory inventory = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst().getInventory();
        inventory.clearContent();
        inventory.setItem(0, tool.createStack());
        inventory.setItem(9, new ItemStack(Items.OAK_PLANKS, 2));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      player.getInventory().setSelectedSlot(0);
      Objects.requireNonNull(ctx.mc().gameMode).useItem(player, InteractionHand.MAIN_HAND);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    /** Planks in the tool's crafting grid (true) or anywhere else in the menu (false) */
    private static int planks(ToolContainerMenu menu, boolean inGrid) {
      int count = 0;
      for (int i = 0; i < menu.slots.size(); i++) {
        boolean grid = i >= 1 && i < menu.getToolInventoryStart();
        ItemStack stack = menu.getSlot(i).getItem();
        if (grid == inGrid && stack.is(Items.OAK_PLANKS)) {
          count += stack.getCount();
        }
      }
      return count;
    }

    /** Runs JEI's transfer of the stick recipe once the tool menu shows the planks */
    private void transferWhenReady(ClientTickEvent.Post event) {
      if (transferred || !(UiTestContext.current().screen() instanceof ToolContainerScreen screen) || planks(screen.getMenu(), false) != 2) {
        return;
      }
      transferred = true;
      NeoForge.EVENT_BUS.unregister(poller);
      try {
        IJeiRuntime runtime = JeiTransfer.requireJeiRuntime();
        transfer = JeiTransfer.runJeiTransfer(runtime, screen, RecipeTypes.CRAFTING, JeiTransfer.craftingRecipe(runtime, STICK), STICK.toString());
      } catch (IllegalStateException e) {
        failure = e.getMessage();
      }
    }

    @Override
    public int settleTicks() {
      return 30; // menu round trip + transfer packet + slot sync
    }

    @Override
    public void close(UiTestContext ctx) {
      if (failure != null) {
        throw new IllegalStateException(NAME + ": " + failure);
      }
      if (!(ctx.screen() instanceof ToolContainerScreen screen)) {
        throw new IllegalStateException(NAME + " expected ToolContainerScreen at capture, found " + ctx.screen());
      }
      ToolContainerMenu menu = screen.getMenu();
      int gridSize = menu.getToolInventoryStart() - 1;
      if (gridSize != 4) {
        throw new IllegalStateException(NAME + " expected the workbench 2x2 crafting grid, found " + gridSize + " grid slots");
      }
      if (!transferred) {
        throw new IllegalStateException(NAME + ": the tool menu never showed the 2 planks");
      }
      int inGrid = planks(menu, true);
      int outside = planks(menu, false);
      if (inGrid != 2 || outside != 0) {
        throw new IllegalStateException(NAME + " expected both planks moved into the grid, found " + inGrid + " in the grid and " + outside + " outside");
      }
      JeiTransfer.requireTransferSuccess(NAME, transfer);
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      ctx.setScreen(null);
      // close the menu on the server before clearing: closing hands the crafting grid back to the inventory, which may land after a plain clear
      ctx.runOnServer(() -> {
        ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
        player.closeContainer();
        player.getInventory().clearContent();
      });
      // look ahead again: the following screen captures show the world behind them
      ctx.sendCommand("tp @s ~ ~ ~ 0 0");
    }
  }

  /**
   * JEI helpers of the recipe transfer scenarios. They live in this class, not in {@link TinkerUiTestScenarios}: FML loads that
   * {@code @EventBusSubscriber} class without JEI installed too, and a JEI type in its methods fails mod construction
   * ({@code OptionalModReferenceTest}).
   */
  private static final class JeiTransfer {
    private JeiTransfer() {}

    /** Gets the captured JEI runtime, or throws when {@code onRuntimeAvailable} never fired */
    static IJeiRuntime requireJeiRuntime() {
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
      }
      return runtime;
    }

    /** Finds the crafting recipe with the given id in JEI */
    static RecipeHolder<CraftingRecipe> craftingRecipe(IJeiRuntime runtime, Identifier id) {
      return runtime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING).get()
        .filter(holder -> holder.id().identifier().equals(id)).findFirst()
        .orElseThrow(() -> new IllegalStateException("JEI has no " + id + " crafting recipe"));
    }

    /**
     * Runs a JEI recipe transfer the way the recipes GUI's + button does since JEI 27: through the handler's context overload, first the check
     * without transfer, then the transfer. Throws when JEI has no handler for the menu, cannot lay out the recipe or refuses it.
     * @return  the transfer's context, which records the result the server reports
     */
    static <R, C extends AbstractContainerMenu> UiTestTransferContext<R, C> runJeiTransfer(IJeiRuntime runtime, AbstractContainerScreen<C> screen, IRecipeType<R> type, R recipe, String what) {
      IRecipeManager recipes = runtime.getRecipeManager();
      IRecipeCategory<R> category = recipes.getRecipeCategory(type);
      IRecipeSlotsView slots = recipes.createRecipeLayoutDrawable(category, recipe, runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
        .map(IRecipeLayoutDrawable::getRecipeSlotsView).orElseThrow(() -> new IllegalStateException("JEI could not lay out " + what));
      C menu = screen.getMenu();
      IRecipeTransferHandler<C, R> handler = runtime.getRecipeTransferManager().getRecipeTransferHandler(menu, category)
        .orElseThrow(() -> new IllegalStateException("JEI has no recipe transfer handler for " + type.getUid() + " in " + menu.getClass().getSimpleName()));
      Player player = Objects.requireNonNull(Minecraft.getInstance().player);
      // what the + button checks first, then the click
      IRecipeTransferError error = handler.transferRecipe(new UiTestTransferContext<>(recipe, type, screen, slots, player), false);
      if (error != null) {
        throw new IllegalStateException("JEI refuses to transfer " + what + " into " + menu.getClass().getSimpleName() + ": " + error.getType());
      }
      UiTestTransferContext<R, C> context = new UiTestTransferContext<>(recipe, type, screen, slots, player);
      error = handler.transferRecipe(context, true);
      if (error != null) {
        throw new IllegalStateException("JEI failed to transfer " + what + " into " + menu.getClass().getSimpleName() + ": " + error.getType());
      }
      return context;
    }

    /** Fails unless the server reported the transfer as a success */
    static void requireTransferSuccess(String name, @Nullable UiTestTransferContext<?,?> transfer) {
      RecipeTransferResult result = transfer == null ? null : transfer.result;
      if (result != RecipeTransferResult.SUCCESS) {
        throw new IllegalStateException(name + " expected the server to report the transfer as a success, got " + result);
      }
    }
  }

  /** What JEI's recipes GUI builds for a transfer (its own context class is internal), recording the result the server sends back */
  private static final class UiTestTransferContext<R, C extends AbstractContainerMenu> implements IRecipeTransferContext<R, C> {
    /** Well above the ids JEI hands out itself, which count up from zero */
    private static int nextTransferId = 1_000_000;
    private final int transferId = nextTransferId++;
    private final R recipe;
    private final IRecipeType<R> type;
    private final AbstractContainerScreen<C> screen;
    private final IRecipeSlotsView slots;
    private final Player player;
    @Nullable
    private RecipeTransferResult result = null;

    private UiTestTransferContext(R recipe, IRecipeType<R> type, AbstractContainerScreen<C> screen, IRecipeSlotsView slots, Player player) {
      this.recipe = recipe;
      this.type = type;
      this.screen = screen;
      this.slots = slots;
      this.player = player;
    }

    @Override
    public int getTransferId() {
      return transferId;
    }

    @Override
    public void completeRecipeTransfer(RecipeTransferResult result) {
      this.result = result;
    }

    @Override
    public R getRecipe() {
      return recipe;
    }

    @Override
    public IRecipeType<R> getRecipeType() {
      return type;
    }

    @Override
    public C getContainer() {
      return screen.getMenu();
    }

    @Override
    public AbstractContainerScreen<C> getScreen() {
      return screen;
    }

    @Override
    public IRecipeSlotsView getRecipeSlots() {
      return slots;
    }

    @Override
    public Player getPlayer() {
      return player;
    }

    @Override
    public boolean isMaxTransfer() {
      return false;
    }
  }

  /** Presses a key on a screen as KeyboardHandler would: screen key events go Pre, the screen, then Post (where JEI handles its hotkeys) */
  private static void pressScreenKey(Screen screen, int key) {
    KeyEvent event = new KeyEvent(key, 0, 0);
    if (!NeoForge.EVENT_BUS.post(new ScreenEvent.KeyPressed.Pre(screen, event)).isCanceled() && !screen.keyPressed(event)) {
      NeoForge.EVENT_BUS.post(new ScreenEvent.KeyPressed.Post(screen, event));
    }
  }

  /**
   * JEI on a {@link MultiModuleScreen} with a side panel left of its main window, which moves {@code leftPos} away from where the main
   * window and its slots are drawn ({@link MultiModuleScreen#cornerX}); JEI builds slot areas from {@code getLeftPos()} (JEI 27: NeoForge's {@code getGuiLeft()}), which used to
   * return that {@code leftPos} (areas shifted left by the panel width). Once the screen shows the target, moves the mouse over it, checks
   * the clickable ingredient JEI's screen helper finds there (the expected ingredient, with an area containing the mouse in screen
   * coordinates, which JEI's mouse handling checks) and presses a JEI key over it; the capture is the JEI recipes GUI.
   */
  private abstract static class JeiSidePanelScenario implements UiTestScenario {
    /** Ticks to wait for the screen to render with the mouse over a slot target */
    private static final int HOVER_TIMEOUT = 40;
    private final String name;
    private final int key;
    private final Consumer<ClientTickEvent.Post> poller = this::tick;
    /** 0: waiting for the target, 1: hovering it, 2: done (key pressed or failed) */
    private int stage = 0;
    private int ticks = 0;
    @Nullable
    private Target target = null;
    @Nullable
    private String failure = null;

    /** Point to hover in screen coordinates, and for slots the slot vanilla must report as hovered there */
    protected record Target(int x, int y, @Nullable Slot slot) {
      static Target slot(MultiModuleScreen<?> screen, Slot slot) {
        return new Target(screen.cornerX + slot.x + 8, screen.cornerY + slot.y + 8, slot);
      }
    }

    protected JeiSidePanelScenario(String name, int key) {
      this.name = name;
      this.key = key;
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource(name);
    }

    /** Target on the open screen, or null if the screen does not show it (yet) */
    @Nullable
    protected abstract Target findTarget(MultiModuleScreen<?> screen);

    /** Checks if the clickable ingredient is the one expected at the target */
    protected abstract boolean isExpected(IClickableIngredient<?> clickable);

    /** Resets the state, call at the start of {@link #prepare} */
    protected void reset() {
      stage = 0;
      ticks = 0;
      target = null;
      failure = null;
    }

    /** Starts watching the screen, call from {@link #open} */
    protected void startPolling() {
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    private static String describe(List<Rect2i> areas) {
      return areas.stream().map(area -> area.getX() + "," + area.getY() + " " + area.getWidth() + "x" + area.getHeight()).toList().toString();
    }

    private void fail(String message) {
      failure = message;
      stage = 2;
      NeoForge.EVENT_BUS.unregister(poller);
    }

    private void tick(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (stage == 2 || !(UiTestContext.current().screen() instanceof MultiModuleScreen<?> screen)) {
        return;
      }
      ticks++;
      if (stage == 0) {
        // let the screen render a few frames first, slot positions of the side panels follow their module on render
        target = ticks < 5 ? null : findTarget(screen);
        if (target == null) {
          return;
        }
        if (screen.getModuleAreas().stream().noneMatch(area -> area.getX() < screen.cornerX)) {
          fail("the screen has no side panel left of its main window (corner " + screen.cornerX + ", modules " + describe(screen.getModuleAreas()) + ")");
          return;
        }
        stage = 1;
        ticks = 0;
        new UiTestContext(mc).moveMouse(target.x + 0.5, target.y + 0.5);
        return;
      }
      // wait for a render with the mouse there, which updates vanilla's hovered slot (what JEI reads for slots)
      assert target != null;
      if (target.slot != null && screen.getHoveredSlot() != target.slot) {
        if (ticks > HOVER_TIMEOUT) {
          fail("vanilla hovers " + screen.getHoveredSlot() + " instead of slot " + target.slot.index + " with the mouse at " + target.x + "," + target.y);
        }
        return;
      }
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        fail("JEI runtime not captured - onRuntimeAvailable never fired");
        return;
      }
      List<IClickableIngredient<?>> clickables = runtime.getScreenHelper().getClickableIngredientUnderMouse(screen, target.x, target.y).toList();
      IClickableIngredient<?> clickable = clickables.stream().filter(this::isExpected).findFirst().orElse(null);
      if (clickable == null) {
        fail("JEI found no expected ingredient under the mouse at " + target.x + "," + target.y + ", found " + clickables);
        return;
      }
      Rect2i area = clickable.getArea();
      if (!area.contains(target.x, target.y)) {
        fail("JEI's clickable area (" + area.getX() + "," + area.getY() + " " + area.getWidth() + "x" + area.getHeight() + ") does not contain the mouse at "
             + target.x + "," + target.y + " (gui left/top " + screen.getLeftPos() + "," + screen.getTopPos() + ", main window corner " + screen.cornerX + "," + screen.cornerY
             + ", modules " + describe(screen.getModuleAreas()) + ")");
        return;
      }
      stage = 2;
      NeoForge.EVENT_BUS.unregister(poller);
      pressScreenKey(screen, key);
    }

    @Override
    public int settleTicks() {
      return 60; // menu round trip + sync + hover + recipes GUI
    }

    @Override
    public void close(UiTestContext ctx) {
      if (failure != null) {
        throw new IllegalStateException(name + ": " + failure);
      }
      if (stage != 2) {
        throw new IllegalStateException(name + ": the screen never showed the target (stage " + stage + "), found screen " + ctx.screen());
      }
      if (!(ctx.screen() instanceof IRecipesGui)) {
        throw new IllegalStateException(name + ": the JEI key over the target did not open the JEI recipes GUI, found " + ctx.screen());
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      ctx.parkMouse();
      ctx.setScreen(null);
    }
  }

  /**
   * Show recipes (R) over an item in the main crafting grid of a crafting station whose side panel shows the chest next to it: the grid
   * slot is drawn from the main window corner, while the GUI left JEI reads includes the side panel.
   */
  private static class JeiCraftingStationSlotScenario extends JeiSidePanelScenario {
    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI, STATION);
    }

    private final BlockPos pos = SITE.offset(156, 0, 0);

    JeiCraftingStationSlotScenario() {
      super("jei_crafting_station_slot", InputConstants.KEY_R);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      reset();
      ctx.clearInventory();
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        level.setBlockAndUpdate(pos, TinkerTables.craftingStation.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof CraftingStationBlockEntity station)) {
          throw new IllegalStateException("Expected crafting station at " + pos + ", found " + level.getBlockEntity(pos));
        }
        for (int i = 0; i < 9; i++) {
          station.setItem(i, ItemStack.EMPTY);
        }
        station.setItem(0, new ItemStack(Items.OAK_PLANKS));
        BlockPos chest = pos.south();
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        if (!(level.getBlockEntity(chest) instanceof ChestBlockEntity chestBE)) {
          throw new IllegalStateException("Expected chest at " + chest + ", found " + level.getBlockEntity(chest));
        }
        chestBE.clearContent();
        chestBE.setItem(0, new ItemStack(Items.STICK));
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.useBlock(pos);
      startPolling();
    }

    @Nullable
    @Override
    protected Target findTarget(MultiModuleScreen<?> screen) {
      if (screen.getMenu() instanceof CraftingStationContainerMenu menu && menu.getSlot(0).getItem().is(Items.OAK_PLANKS)) {
        return Target.slot(screen, menu.getSlot(0));
      }
      return null;
    }

    @Override
    protected boolean isExpected(IClickableIngredient<?> clickable) {
      return clickable.getTypedIngredient().getIngredient(VanillaTypes.ITEM_STACK).filter(stack -> stack.is(Items.OAK_PLANKS)).isPresent();
    }
  }

  /** Builds the smallest smeltery at the origin, standing in front of its controller */
  private static void buildSmelteryFacingPlayer(UiTestContext ctx, BlockPos origin, AtomicReference<BlockPos> controller) {
    ctx.sendCommand("tp @s " + (origin.getX() + 1) + " " + origin.getY() + " " + (origin.getZ() + 5));
    ctx.runOnServer(() -> controller.set(SmelteryRigs.buildSmeltery(ctx.serverLevel(), origin)));
  }

  /**
   * Show uses (U) over an item in a melting slot of a smeltery: the melting slots are in the side panel left of the main window, drawn
   * from the main window corner like every slot. A feather has no melting recipe, so it stays in the slot.
   */
  private static class JeiSmelterySlotScenario extends JeiSidePanelScenario {
    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI, FLUID);
    }

    private final AtomicReference<BlockPos> controller = new AtomicReference<>();

    JeiSmelterySlotScenario() {
      super("jei_smeltery_slot", InputConstants.KEY_U);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      reset();
      buildSmelteryFacingPlayer(ctx, SITE.offset(162, 0, 0), controller);
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // structure formation, see SmelteryScenario
    }

    @Override
    public void open(UiTestContext ctx) {
      BlockPos pos = controller.get();
      ctx.runOnServer(() -> SmelteryRigs.insertMeltable(ctx.serverLevel(), pos, new ItemStack(Items.FEATHER)));
      ctx.useBlock(pos);
      startPolling();
    }

    @Nullable
    @Override
    protected Target findTarget(MultiModuleScreen<?> screen) {
      if (screen instanceof HeatingStructureScreen) {
        for (Slot slot : screen.getMenu().slots) {
          if (slot.getItem().is(Items.FEATHER)) {
            return Target.slot(screen, slot);
          }
        }
      }
      return null;
    }

    @Override
    protected boolean isExpected(IClickableIngredient<?> clickable) {
      return clickable.getTypedIngredient().getIngredient(VanillaTypes.ITEM_STACK).filter(stack -> stack.is(Items.FEATHER)).isPresent();
    }
  }

  /**
   * Show uses (U) over the molten iron in a smeltery tank, the tank clickable of {@code GuiContainerTankHandler} on the screen with the
   * most offset coordinates: the main window corner is right of the GUI left because of the melting side panel.
   */
  private static class JeiSmelteryTankScenario extends JeiSidePanelScenario {
    @Override
    public Set<String> tags() {
      return Set.of(JEI, GUI, FLUID);
    }

    private final AtomicReference<BlockPos> controller = new AtomicReference<>();

    JeiSmelteryTankScenario() {
      super("jei_smeltery_tank_clickable", InputConstants.KEY_U);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      reset();
      buildSmelteryFacingPlayer(ctx, SITE.offset(168, 0, 0), controller);
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // structure formation, see SmelteryScenario
    }

    @Override
    public void open(UiTestContext ctx) {
      BlockPos pos = controller.get();
      ctx.runOnServer(() -> {
        if (!(ctx.serverLevel().getBlockEntity(pos) instanceof HeatingStructureBlockEntity smeltery)) {
          throw new IllegalStateException("Expected smeltery controller at " + pos + ", found " + ctx.serverLevel().getBlockEntity(pos));
        }
        int amount = FluidValues.INGOT * 4;
        try (Transaction tx = Transaction.openRoot()) {
          int filled = smeltery.getFluidCapability().insert(FluidResource.of(new FluidStack(TinkerFluids.moltenIron.get(), amount)), amount, tx);
          if (filled != amount) {
            throw new IllegalStateException("Smeltery at " + pos + " accepted only " + filled + "/" + amount + "mb of molten iron (not formed yet?)");
          }
          tx.commit();
        }
      });
      ctx.useBlock(pos);
      startPolling();
    }

    @Nullable
    @Override
    protected Target findTarget(MultiModuleScreen<?> screen) {
      if (screen instanceof HeatingStructureScreen smeltery) {
        for (int y = screen.getTopPos(); y < screen.getTopPos() + screen.getImageHeight(); y++) {
          for (int x = screen.getLeftPos(); x < screen.getLeftPos() + screen.getImageWidth(); x++) {
            IScreenWithFluidTank.FluidLocation fluid = smeltery.getFluidUnderMouse(x, y);
            if (fluid != null && fluid.fluid().is(TinkerFluids.moltenIron.get())) {
              return new Target(x, y, null);
            }
          }
        }
      }
      return null;
    }

    @Override
    protected boolean isExpected(IClickableIngredient<?> clickable) {
      return clickable.getTypedIngredient().getIngredient(NeoForgeTypes.FLUID_STACK).filter(fluid -> fluid.is(TinkerFluids.moltenIron.get())).isPresent();
    }
  }
}
