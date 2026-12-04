package slimeknights.tconstruct.client.uitest;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.lwjgl.glfw.GLFW;
import slimeknights.mantle.client.screen.MultiModuleScreen;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.client.screen.HeatingStructureScreen;
import slimeknights.tconstruct.smeltery.client.screen.IScreenWithFluidTank;
import slimeknights.tconstruct.smeltery.client.screen.MelterScreen;
import com.google.common.collect.Ordering;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.blay09.mods.craftingtweaks.client.GuiTweakButton;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.joml.Matrix4f;
import org.objectweb.asm.Type;
import slimeknights.mantle.block.entity.IRetexturedBlockEntity;
import slimeknights.mantle.client.render.RenderTargetCapture;
import slimeknights.mantle.client.screen.book.BookScreen;
import slimeknights.mantle.client.screen.book.element.StructureElement;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.mantle.client.uitest.UiTestScenarios;
import slimeknights.mantle.client.uitest.UiTestSuite;
import slimeknights.mantle.registration.object.EnumObject;
import slimeknights.mantle.util.RetexturedHelper;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.fluids.fluids.PotionFluidType;
import slimeknights.tconstruct.gadgets.TinkerGadgets;
import slimeknights.tconstruct.library.client.armor.ArmorModelManager.ArmorModelDispatcher;
import slimeknights.tconstruct.library.client.armor.TinkerArmorLayer;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.TextureType;
import slimeknights.tconstruct.library.client.armor.texture.TintedArmorTexture;
import slimeknights.tconstruct.library.client.armor.texture.TrimArmorTextureSupplier.TrimArmorTexture;
import slimeknights.tconstruct.library.client.item.ModifiableItemClientExtension;
import slimeknights.tconstruct.library.client.model.TinkerItemProperties;
import slimeknights.tconstruct.library.client.materials.MaterialRenderInfo;
import slimeknights.tconstruct.library.client.materials.MaterialRenderInfoLoader;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.recipe.FluidValues;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.MaterialIdNBT;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.shared.CommonsClientEvents;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.gametest.SmelteryRigs;
import slimeknights.tconstruct.plugin.jei.JEIPlugin;
import slimeknights.tconstruct.plugin.jei.TConstructJEIConstants;
import slimeknights.tconstruct.plugin.jei.entity.DefaultEntityMeltingRecipe;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;
import slimeknights.tconstruct.smeltery.item.CopperCanItem;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.CraftingStationBlockEntity;
import slimeknights.tconstruct.tables.menu.CraftingStationContainerMenu;
import slimeknights.tconstruct.tables.client.inventory.TinkerStationScreen;
import slimeknights.tconstruct.tables.client.inventory.ToolTableScreen;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.ToolClientEvents;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.modules.cosmetic.TrimModule;
import slimeknights.tconstruct.world.TinkerHeadType;
import slimeknights.tconstruct.world.TinkerWorld;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Registers TConstruct's automated GUI screenshot scenarios (active only with -Dmantle.uitest=true). */
// NeoForge 21.8 removed EventBusSubscriber.bus(): the bus is inferred per event, FMLClientSetupEvent is a mod-bus event
@EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT)
public class TinkerUiTestScenarios {
  /** Fixed build site in the committed superflat world, far from spawn interference. */
  private static final BlockPos SITE = new BlockPos(100, -60, 100);

  @SubscribeEvent
  static void clientSetup(FMLClientSetupEvent event) {
    if (!UiTestScenarios.isActive()) {
      return;
    }
    UiTestScenarios.register(new BlockGuiScenario("tinker_station", SITE.offset(0, 0, 0), () -> TinkerTables.tinkerStation.get().defaultBlockState()));
    UiTestScenarios.register(new BlockGuiScenario("part_builder", SITE.offset(4, 0, 0), () -> TinkerTables.partBuilder.get().defaultBlockState()));
    // Crafting Tweaks pilot: opens the crafting station so its CT convenience buttons (rotate/balance/clear) render in the shot.
    UiTestScenarios.register(new BlockGuiScenario("crafting_station", SITE.offset(70, 0, 0), () -> TinkerTables.craftingStation.get().defaultBlockState()));
    UiTestScenarios.register(new SmelteryScenario());
    UiTestScenarios.register(new MelterScenario());
    UiTestScenarios.register(new CastingPourScenario());
    UiTestScenarios.register(new BookScenario());
    UiTestScenarios.register(JeiCategoryScenario.melting());
    UiTestScenarios.register(new JeiItemListCleanupScenario());
    UiTestScenarios.register(new BookInteriorScenario());
    UiTestScenarios.register(new StationReflowScenario());
    UiTestScenarios.register(new StationCollapsedScenario());
    UiTestScenarios.register(new StationCollapsedOverlayScenario());
    UiTestScenarios.register(new ExtraHeartsScenario());
    UiTestScenarios.register(new ExtraHeartsCreativeScenario());
    UiTestScenarios.register(new DynamicBlockModelsScenario());
    UiTestScenarios.register(new HeadItemsScenario());
    UiTestScenarios.register(new DynamicItemIconsScenario());
    UiTestScenarios.register(new TrimmedArmorScenario());
    UiTestScenarios.register(new WornArmorScenario());
    JeiCategoryScenario.registerOthers(UiTestScenarios::register);
    UiTestScenarios.register(new BookStructureScenario());
    UiTestScenarios.register(new ThrowUsePoseScenario());
    UiTestScenarios.register(new UseStateModelScenario(UseState.BOW_PULLING));
    UiTestScenarios.register(new UseStateModelScenario(UseState.JAVELIN_THROWING));
    UiTestScenarios.register(new BlockPoseScenario(BlockingItem.PLATE_SHIELD));
    UiTestScenarios.register(new BlockPoseScenario(BlockingItem.SWORD));
    UiTestScenarios.register(new ClientExtensionsRegisteredScenario());
    UiTestScenarios.register(new HiddenEffectsHudScenario());
    UiTestScenarios.register(new PotionFluidTintScenario());
    UiTestScenarios.register(new CrossbowChargePoseScenario());
    UiTestScenarios.register(new ZoomUsePoseScenario());
    UiTestScenarios.register(new EffectIconsHudScenario());
    UiTestScenarios.register(new EffectIconsInventoryScenario());
    if (ModList.get().isLoaded("craftingtweaks")) {
      UiTestScenarios.register(new CraftingTweaksRotateScenario());
    }
    // registered after the existing scenarios, so none of them gets a new predecessor
    UiTestScenarios.register(new JeiTankClickableScenario());
    UiTestScenarios.register(new JeiSmelteryTankScenario());
    UiTestScenarios.register(new JeiSmelterySlotScenario());
    UiTestScenarios.register(new JeiCraftingStationSlotScenario());
    UiTestScenarios.register(new BookEscapeLayerScenario());
    UiTestScenarios.register(new SpawnEggTintScenario());
  }

  /**
   * Tinkers spawn eggs keep the pre 1.21.5 look: the vanilla two layer template tinted with the colors the eggs register with, baked by
   * {@code SpawnEggTextureProvider} into one texture per egg. Before that the egg models still parented {@code item/template_spawn_egg},
   * which 1.21.5 removed, so the eggs drew as the missing model. Draws the three eggs at 4x over black squares on a plain screen and checks
   * each shows its primary color.
   */
  private static class SpawnEggTintScenario implements UiTestScenario {
    private static final String NAME = "spawn_egg_tints";
    /** GUI size of each drawn egg */
    private static final int SIZE = 64;
    /** Egg left edges, GUI coordinates, top at {@link #SIZE} / 2 */
    private static final int[] LEFT = { 20, 100, 180 };

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    private static List<ItemStack> eggs() {
      // EntityObject#asItem is the spawn egg
      return List.of(new ItemStack(TinkerWorld.skySlimeEntity), new ItemStack(TinkerWorld.enderSlimeEntity), new ItemStack(TinkerWorld.terracubeEntity));
    }

    @Override
    public void open(UiTestContext ctx) {
      List<ItemStack> eggs = eggs();
      ctx.mc().setScreen(new Screen(Component.literal("uitest spawn eggs")) {
        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
          super.render(graphics, mouseX, mouseY, partialTick);
          for (int i = 0; i < eggs.size(); i++) {
            int x = LEFT[i], y = SIZE / 2;
            graphics.fill(x, y, x + SIZE, y + SIZE, 0xFF000000);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y);
            graphics.pose().scale(SIZE / 16f, SIZE / 16f);
            graphics.renderItem(eggs.get(i), 0, 0);
            graphics.pose().popMatrix();
          }
        }

        @Override
        public boolean isPauseScreen() {
          return false;
        }
      });
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      try {
        int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
        String[] names = { "sky slime (cyan)", "ender slime (purple)", "terracube (blue grey)" };
        List<IntPredicate> primary = List.of(
          hued(170, 200, 0.4f, 100),
          // the egg's purples sit near 275 degrees; capped below 300, the magenta of the missing texture
          hued(260, 290, 0.4f, 40),
          // low saturation: blue clearly above red, which a grey (untinted) pixel never is
          color -> ARGB.blue(color) >= 80 && ARGB.blue(color) - ARGB.red(color) >= 15);
        // the suite captured this same frame just before close() (RenderTargetCapture, no frame rendered in between)
        try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
          List<String> failures = new ArrayList<>();
          for (int i = 0; i < LEFT.length; i++) {
            int x = LEFT[i], y = SIZE / 2;
            String description = NAME + ": " + names[i] + " egg";
            int bright = countGuiRegion(image, x, y, x + SIZE, y + SIZE, guiWidth, guiHeight, description + ", drawn pixels",
                                        color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 40);
            int tinted = countGuiRegion(image, x, y, x + SIZE, y + SIZE, guiWidth, guiHeight, description + ", primary color pixels", primary.get(i));
            if (bright < 1000) {
              failures.add(description + " is not drawn (" + bright + " pixels over black)");
            } else if (tinted * 4 < bright) {
              failures.add(description + " is not tinted (" + tinted + " of " + bright + " drawn pixels in its primary color)");
            }
          }
          if (!failures.isEmpty()) {
            throw new IllegalStateException(String.join("; ", failures));
          }
        }
      } finally {
        ctx.mc().setScreen(null);
      }
    }
  }

  /**
   * Escape on a Mantle book pushed as a GUI layer over another screen closes only the book: {@code BookScreen#keyPressed} used to call
   * {@code super.keyPressed} twice for keys it does not handle, so Escape ran {@code onClose} (a GUI layer pop) twice and also closed the
   * screen below. The capture shows the screen below (a plain background).
   */
  private static class BookEscapeLayerScenario implements UiTestScenario {
    private static final String NAME = "book_escape_layer";
    @Nullable
    private Screen parent = null;

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(NAME);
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
      Minecraft mc = ctx.mc();
      ctx.player().getInventory().setSelectedSlot(0);
      InteractionResult result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND).getItem().use(mc.level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result == InteractionResult.PASS || !(mc.screen instanceof BookScreen book)) {
        throw new IllegalStateException(NAME + ": the book screen did not open, found " + mc.screen);
      }
      parent = new Screen(Component.literal("uitest book parent")) {};
      mc.setScreen(parent);
      mc.pushGuiLayer(book);
      if (mc.screen != book) {
        throw new IllegalStateException(NAME + ": pushing the book as a GUI layer left " + mc.screen + " open");
      }
      book.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
    }

    @Override
    public void close(UiTestContext ctx) {
      Screen open = ctx.mc().screen;
      Screen expected = parent;
      parent = null;
      ctx.mc().setScreen(null);
      if (open != expected) {
        throw new IllegalStateException(NAME + ": one Escape on the book should leave the screen below open, found " + open);
      }
    }
  }

  /** First point of the screen (in screen coordinates) whose fluid under the mouse is the given fluid, or null */
  @Nullable
  private static int[] findFluid(AbstractContainerScreen<?> screen, IScreenWithFluidTank tanks, Fluid fluid) {
    for (int y = screen.getGuiTop(); y < screen.getGuiTop() + screen.getYSize(); y++) {
      for (int x = screen.getGuiLeft(); x < screen.getGuiLeft() + screen.getXSize(); x++) {
        IScreenWithFluidTank.FluidLocation location = tanks.getFluidUnderMouse(x, y);
        if (location != null && location.fluid().is(fluid)) {
          return new int[] { x, y };
        }
      }
    }
    return null;
  }

  /** Sets the slot vanilla treats as hovered (updated from the mouse on each render), by reflection: the field is protected */
  private static void setHoveredSlot(AbstractContainerScreen<?> screen, Slot slot) {
    try {
      Field field = AbstractContainerScreen.class.getDeclaredField("hoveredSlot");
      field.setAccessible(true);
      field.set(screen, slot);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("could not set the hovered slot", e);
    }
  }

  /**
   * JEI clickable ingredients on our screens must have their area in screen coordinates, like the mouse position JEI checks them against.
   * Once the screen shows the target, asks JEI's screen helper for the ingredient there in a client tick, passing the point directly (the
   * suite isolates the game from OS mouse input, so the cursor is never moved) and checks the area contains the point. Slot targets set the
   * screen's hovered slot first, which vanilla otherwise updates from the mouse on render and JEI reads for slots.
   * The JEI helpers live in this class, not in {@link TinkerUiTestScenarios}: FML loads that {@code @EventBusSubscriber} class without JEI
   * installed too, and a JEI type in its methods fails mod construction ({@code OptionalModReferenceTest}).
   */
  private abstract static class JeiClickableScenario implements UiTestScenario {
    private final String name;
    private final Consumer<ClientTickEvent.Post> poller = this::tick;
    private boolean done = false;
    private int ticks = 0;
    @Nullable
    private String failure = null;

    /** Point to check in screen coordinates, and for slots the slot to hover */
    protected record Target(int x, int y, @Nullable Slot slot) {}

    protected JeiClickableScenario(String name) {
      this.name = name;
    }

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(name);
    }

    /** Target on the open screen, or null if the screen does not show it (yet) */
    @Nullable
    protected abstract Target findTarget(Screen screen);

    /** Checks if the clickable ingredient is the one expected at the target */
    protected abstract Predicate<IClickableIngredient<?>> expected();

    /** Extra check on the screen before the lookup, returns a failure message or null */
    @Nullable
    protected String checkScreen(Screen screen) {
      return null;
    }

    /** Clickable ingredient JEI's screen helper (which calls our {@code GuiContainerTankHandler} and its own slot logic) finds at the point */
    @Nullable
    private static IClickableIngredient<?> jeiClickableAt(Screen screen, int x, int y, Predicate<IClickableIngredient<?>> expected, List<String> found) {
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
      }
      List<IClickableIngredient<?>> clickables = runtime.getScreenHelper().getClickableIngredientUnderMouse(screen, x, y).toList();
      for (IClickableIngredient<?> clickable : clickables) {
        Rect2i area = clickable.getArea();
        found.add(clickable.getTypedIngredient().getIngredient() + " @ " + area.getX() + "," + area.getY() + " " + area.getWidth() + "x" + area.getHeight());
      }
      return clickables.stream().filter(expected).findFirst().orElse(null);
    }

    /** Predicate for a clickable fluid ingredient */
    protected static Predicate<IClickableIngredient<?>> isFluid(Fluid fluid) {
      return clickable -> clickable.getTypedIngredient().getIngredient(NeoForgeTypes.FLUID_STACK).filter(stack -> stack.is(fluid)).isPresent();
    }

    /** Predicate for a clickable item ingredient */
    protected static Predicate<IClickableIngredient<?>> isItem(Item item) {
      return clickable -> clickable.getTypedIngredient().getIngredient(VanillaTypes.ITEM_STACK).filter(stack -> stack.is(item)).isPresent();
    }

    /** Resets the state and starts watching the screen, call from {@link #open} after opening it */
    protected void startPolling() {
      done = false;
      ticks = 0;
      failure = null;
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    private void finish(@Nullable String message) {
      failure = message;
      done = true;
      NeoForge.EVENT_BUS.unregister(poller);
    }

    private void tick(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (done || mc.screen == null) {
        return;
      }
      ticks++;
      // let the screen render a few frames first, slot positions of the side panels follow their module on render
      Target target = ticks < 5 ? null : findTarget(mc.screen);
      if (target == null) {
        return;
      }
      String screenFailure = checkScreen(mc.screen);
      if (screenFailure != null) {
        finish(screenFailure);
        return;
      }
      if (target.slot() != null) {
        if (!(mc.screen instanceof AbstractContainerScreen<?> container)) {
          finish("a slot target on " + mc.screen + ", which is no container screen");
          return;
        }
        setHoveredSlot(container, target.slot());
      }
      List<String> found = new ArrayList<>();
      IClickableIngredient<?> clickable = jeiClickableAt(mc.screen, target.x(), target.y(), expected(), found);
      if (clickable == null) {
        finish("JEI found no expected ingredient at " + target.x() + "," + target.y() + ", found " + found);
        return;
      }
      Rect2i area = clickable.getArea();
      if (!area.contains(target.x(), target.y())) {
        String gui = mc.screen instanceof AbstractContainerScreen<?> container ? " (gui left/top " + container.getGuiLeft() + "," + container.getGuiTop() + ")" : "";
        finish("JEI's clickable area (" + area.getX() + "," + area.getY() + " " + area.getWidth() + "x" + area.getHeight() + ") does not contain the point "
               + target.x() + "," + target.y() + gui + " - not in screen coordinates");
        return;
      }
      finish(null);
    }

    @Override
    public int settleTicks() {
      return 40; // menu round trip + sync + a few frames
    }

    @Override
    public void close(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      Screen open = ctx.mc().screen;
      ctx.mc().setScreen(null);
      if (failure != null) {
        throw new IllegalStateException(name + ": " + failure);
      }
      if (!done) {
        throw new IllegalStateException(name + ": the screen never showed the target, found screen " + open);
      }
    }
  }

  /** The melter fuel gauge on a lava fuel tank: {@code GuiContainerTankHandler} over a plain container screen (GUI left/top offset) */
  private static class JeiTankClickableScenario extends JeiClickableScenario {
    private final BlockPos pos = SITE.offset(120, 1, 0);

    JeiTankClickableScenario() {
      super("jei_tank_clickable");
    }

    @Override
    public void prepare(UiTestContext ctx) {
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
      startPolling();
    }

    @Nullable
    @Override
    protected Target findTarget(Screen screen) {
      if (screen instanceof MelterScreen melter) {
        int[] point = findFluid(melter, melter, Fluids.LAVA);
        return point == null ? null : new Target(point[0], point[1], null);
      }
      return null;
    }

    @Override
    protected Predicate<IClickableIngredient<?>> expected() {
      return isFluid(Fluids.LAVA);
    }
  }

  /** Base for the smeltery screen scenarios: a formed smeltery, whose melting slots sit in a side panel left of the main window */
  private abstract static class JeiSmelteryScenario extends JeiClickableScenario {
    private final BlockPos origin;
    /** volatile: written on the server thread in prepare, read on the client thread in open */
    protected volatile BlockPos controller;

    JeiSmelteryScenario(String name, BlockPos origin) {
      super(name);
      this.origin = origin;
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() + 1) + " " + origin.getY() + " " + (origin.getZ() + 5));
      ctx.runOnServer(() -> controller = SmelteryRigs.buildSmeltery(ctx.serverLevel(), origin));
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // structure formation, see SmelteryScenario
    }

    @Nullable
    @Override
    protected String checkScreen(Screen screen) {
      if (screen instanceof MultiModuleScreen<?> multi && multi.getModuleAreas().stream().noneMatch(area -> area.getX() < multi.cornerX)) {
        return "the screen has no side panel left of its main window (corner " + multi.cornerX + ", modules " + multi.getModuleAreas().size() + ")";
      }
      return null;
    }
  }

  /** The molten iron of a smeltery tank: the screen with the most offset coordinates, its main window corner right of the GUI left */
  private static class JeiSmelteryTankScenario extends JeiSmelteryScenario {
    JeiSmelteryTankScenario() {
      super("jei_smeltery_tank_clickable", SITE.offset(126, 0, 0));
    }

    @Override
    public void open(UiTestContext ctx) {
      BlockPos pos = controller;
      ctx.runOnServer(() -> {
        if (!(ctx.serverLevel().getBlockEntity(pos) instanceof HeatingStructureBlockEntity smeltery)) {
          throw new IllegalStateException("Expected smeltery controller at " + pos + ", found " + ctx.serverLevel().getBlockEntity(pos));
        }
        int amount = FluidValues.INGOT * 4;
        int filled = smeltery.getFluidCapability().fill(new FluidStack(TinkerFluids.moltenIron.get(), amount), FluidAction.EXECUTE);
        if (filled != amount) {
          throw new IllegalStateException("Smeltery at " + pos + " accepted only " + filled + "/" + amount + "mb of molten iron (not formed yet?)");
        }
      });
      ctx.useBlock(pos);
      startPolling();
    }

    @Nullable
    @Override
    protected Target findTarget(Screen screen) {
      if (screen instanceof HeatingStructureScreen smeltery) {
        int[] point = findFluid(smeltery, smeltery, TinkerFluids.moltenIron.get());
        return point == null ? null : new Target(point[0], point[1], null);
      }
      return null;
    }

    @Override
    protected Predicate<IClickableIngredient<?>> expected() {
      return isFluid(TinkerFluids.moltenIron.get());
    }
  }

  /** An item in a smeltery melting slot, drawn in the side panel from the main window corner. A feather has no melting recipe, so it stays. */
  private static class JeiSmelterySlotScenario extends JeiSmelteryScenario {
    JeiSmelterySlotScenario() {
      super("jei_smeltery_slot", SITE.offset(132, 0, 0));
    }

    @Override
    public void open(UiTestContext ctx) {
      BlockPos pos = controller;
      ctx.runOnServer(() -> SmelteryRigs.insertMeltable(ctx.serverLevel(), pos, new ItemStack(Items.FEATHER)));
      ctx.useBlock(pos);
      startPolling();
    }

    @Nullable
    @Override
    protected Target findTarget(Screen screen) {
      if (screen instanceof HeatingStructureScreen smeltery) {
        for (Slot slot : smeltery.getMenu().slots) {
          if (slot.getItem().is(Items.FEATHER)) {
            return new Target(smeltery.cornerX + slot.x + 8, smeltery.cornerY + slot.y + 8, slot);
          }
        }
      }
      return null;
    }

    @Override
    protected Predicate<IClickableIngredient<?>> expected() {
      return isItem(Items.FEATHER);
    }
  }

  /** An item in the main crafting grid of a crafting station whose side panel shows the chest next to it */
  private static class JeiCraftingStationSlotScenario extends JeiClickableScenario {
    private final BlockPos pos = SITE.offset(138, 0, 0);

    JeiCraftingStationSlotScenario() {
      super("jei_crafting_station_slot");
    }

    @Override
    public void prepare(UiTestContext ctx) {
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
    protected String checkScreen(Screen screen) {
      if (screen instanceof MultiModuleScreen<?> multi && multi.getModuleAreas().stream().noneMatch(area -> area.getX() < multi.cornerX)) {
        return "the crafting station shows no side panel left of its main window (corner " + multi.cornerX + ", modules " + multi.getModuleAreas().size() + ")";
      }
      return null;
    }

    @Nullable
    @Override
    protected Target findTarget(Screen screen) {
      if (screen instanceof MultiModuleScreen<?> multi && multi.getMenu() instanceof CraftingStationContainerMenu menu && menu.getSlot(0).getItem().is(Items.OAK_PLANKS)) {
        Slot slot = menu.getSlot(0);
        return new Target(multi.cornerX + slot.x + 8, multi.cornerY + slot.y + 8, slot);
      }
      return null;
    }

    @Override
    protected Predicate<IClickableIngredient<?>> expected() {
      return isItem(Items.OAK_PLANKS);
    }
  }

  /** Places a single block and opens its GUI. */
  private record BlockGuiScenario(String name, BlockPos pos, Supplier<BlockState> state) implements UiTestScenario {
    @Override
    public ResourceLocation id() {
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
    public ResourceLocation id() {
      return TConstruct.getResource("smeltery");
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
    public ResourceLocation id() {
      return TConstruct.getResource("melter");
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
    public ResourceLocation id() {
      return TConstruct.getResource("casting_pour");
    }

    @Override
    public void prepare(UiTestContext ctx) {
      BlockPos origin = SITE.offset(30, 0, 0);
      ctx.sendCommand("tp @s " + (origin.getX() - 3) + " " + origin.getY() + " " + origin.getZ());
      ctx.runOnServer(() -> rig = SmelteryRigs.buildCastingRig(ctx.serverLevel(), origin));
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
    public ResourceLocation id() {
      return TConstruct.getResource("book_materials_and_you");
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
    public ResourceLocation id() {
      return TConstruct.getResource("book_interior");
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
      if (!(ctx.mc().screen instanceof BookScreen book)) {
        throw new IllegalStateException("expected BookScreen after use(), found " + ctx.mc().screen);
      }
      // advance cover -> index -> first full spread; same logic the next-page arrow button runs
      book.nextPage();
      book.nextPage();
    }

    @Override
    public int settleTicks() {
      return 40; // book textures/pages lazy-load
    }
  }

  /** No GUI: asserts the JEI runtime cleanup left no modifier crystal / creative slot item entries. */
  private static class JeiItemListCleanupScenario implements UiTestScenario {
    @Override
    public ResourceLocation id() {
      return TConstruct.getResource("jei_item_list_cleanup");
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
   * Opens the JEI recipes GUI on one Tinkers recipe category and captures its first page. Fails when the runtime is missing,
   * the category is not registered, no recipe of the type matches {@code mustShow} (any recipe by default), or the recipes
   * GUI did not open. The mouse is parked in the corner every tick while open, so no hover tooltip covers the recipes.
   * The JEI recipe types are only named in this class, not in {@link TinkerUiTestScenarios}: FML loads that {@code @EventBusSubscriber}
   * class without JEI installed too, and a JEI type in its methods fails mod construction ({@code OptionalModReferenceTest}).
   */
  private static class JeiCategoryScenario<T> implements UiTestScenario {
    private final String name;
    private final RecipeType<T> type;
    private final String mustShowDescription;
    /** A recipe JEI must list, e.g. one kind the category dropped before (JEI only logs recipes that fail to lay out) */
    private final Predicate<T> mustShow;
    /** Re-parks every tick: a recentering cursor event from opening the screen may land after open() */
    private final Consumer<ClientTickEvent.Post> mouseParker = event -> new UiTestContext(Minecraft.getInstance()).parkMouse();

    private JeiCategoryScenario(String name, RecipeType<T> type, String mustShowDescription, Predicate<T> mustShow) {
      this.name = name;
      this.type = type;
      this.mustShowDescription = mustShowDescription;
      this.mustShow = mustShow;
    }

    private JeiCategoryScenario(String name, RecipeType<T> type) {
      this(name, type, "any recipe", recipe -> true);
    }

    /** The melting category scenario */
    static JeiCategoryScenario<?> melting() {
      return new JeiCategoryScenario<>("melting", TConstructJEIConstants.MELTING);
    }

    /** Registers every other Tinkers JEI category (JEIPlugin#registerCategories), see {@link #melting()} */
    static void registerOthers(Consumer<UiTestScenario> register) {
      register.accept(new JeiCategoryScenario<>("casting_table", TConstructJEIConstants.CASTING_TABLE));
      register.accept(new JeiCategoryScenario<>("casting_basin", TConstructJEIConstants.CASTING_BASIN));
      // patternless (pick up) molding recipes have a null pattern, which the category used to NPE on
      register.accept(new JeiCategoryScenario<>("molding", TConstructJEIConstants.MOLDING, "a recipe without pattern", recipe -> recipe.getPattern() == null));
      register.accept(new JeiCategoryScenario<>("alloy", TConstructJEIConstants.ALLOY));
      // the generated default recipe is always there, so require a datapack recipe (synced to the client)
      register.accept(new JeiCategoryScenario<>("entity_melting", TConstructJEIConstants.ENTITY_MELTING, "a datapack recipe", recipe -> !(recipe instanceof DefaultEntityMeltingRecipe)));
      register.accept(new JeiCategoryScenario<>("foundry", TConstructJEIConstants.FOUNDRY));
      register.accept(new JeiCategoryScenario<>("modifiers", TConstructJEIConstants.MODIFIERS));
      register.accept(new JeiCategoryScenario<>("severing", TConstructJEIConstants.SEVERING));
      register.accept(new JeiCategoryScenario<>("tool_building", TConstructJEIConstants.TOOL_BUILDING));
      register.accept(new JeiCategoryScenario<>("part_builder", TConstructJEIConstants.PART_BUILDER));
      register.accept(new JeiCategoryScenario<>("worktable", TConstructJEIConstants.MODIFIER_WORKTABLE));
    }

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource("jei_" + name + "_category");
    }

    @Override
    public void prepare(UiTestContext ctx) { /* nothing to build; JEI's async indexing captures the runtime long before the JEI scenarios */ }

    @Override
    public void open(UiTestContext ctx) {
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
      runtime.getRecipesGui().showTypes(List.of(type));
      ctx.parkMouse();
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, mouseParker);
    }

    @Override
    public int settleTicks() {
      return 30; // recipe layouts/item renders settle
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.mc().screen instanceof IRecipesGui)) {
        throw new IllegalStateException(id().getPath() + " expected the JEI recipes GUI at capture, found " + ctx.mc().screen);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(mouseParker);
      ctx.mc().setScreen(null);
    }
  }

  /**
   * Opens "Mighty Smelting" on the smeltery structure page and captures the 3D multiblock preview, drawn by Mantle's
   * {@code StructurePiPRenderer} as a picture-in-picture with absolute bounds.
   */
  private static class BookStructureScenario implements UiTestScenario {
    private static final String PAGE = "smeltery.structure";

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource("book_structure");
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
      if (!(ctx.mc().screen instanceof BookScreen book)) {
        throw new IllegalStateException("expected BookScreen after use(), found " + ctx.mc().screen);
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
    public ResourceLocation id() {
      return TConstruct.getResource("crafting_tweaks_rotate");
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
      if (rotated || !(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> screen)
          || !(screen.getMenu() instanceof CraftingStationContainerMenu menu) || !menu.getSlot(0).getItem().is(Items.STICK)) {
        return;
      }
      for (GuiEventListener child : screen.children()) {
        if (child instanceof GuiTweakButton button && button.getTooltipComponents().stream().anyMatch(CraftingTweaksRotateScenario::isRotateTooltip)) {
          button.onClick(button.getX(), button.getY());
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
      if (!(ctx.mc().screen instanceof AbstractContainerScreen<?> screen) || !(screen.getMenu() instanceof CraftingStationContainerMenu menu)) {
        throw new IllegalStateException("crafting_tweaks_rotate expected the crafting station menu at capture, found " + ctx.mc().screen);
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
      ctx.mc().setScreen(null);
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
    public ResourceLocation id() {
      return TConstruct.getResource("station_reflow");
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
      if (!(ctx.mc().screen instanceof TinkerStationScreen)) {
        throw new IllegalStateException("station_reflow expected TinkerStationScreen at capture, found " + ctx.mc().screen);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.mc().setScreen(null);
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
    public ResourceLocation id() {
      return TConstruct.getResource("station_collapsed");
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
      if (!(ctx.mc().screen instanceof TinkerStationScreen)) {
        throw new IllegalStateException("station_collapsed expected TinkerStationScreen at capture, found " + ctx.mc().screen);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.mc().setScreen(null);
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
    public ResourceLocation id() {
      return TConstruct.getResource("station_collapsed_overlay");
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
      if (Minecraft.getInstance().screen instanceof TinkerStationScreen station) {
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
      if (!(ctx.mc().screen instanceof TinkerStationScreen station)) {
        throw new IllegalStateException("station_collapsed_overlay expected TinkerStationScreen at capture, found " + ctx.mc().screen);
      }
      // fail loudly if the overlay never opened - otherwise a collapsed-but-no-overlay PNG would still pass the run
      if (station.getOpenOverlay() != ToolTableScreen.OverlayPanel.TOOL_INFO) {
        throw new IllegalStateException("station_collapsed_overlay expected TOOL_INFO overlay open at capture, found " + station.getOpenOverlay());
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(this.overlayPoller); // still registered if the screen never resolved and it never fired
      ctx.mc().setScreen(null);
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
    public ResourceLocation id() {
      return TConstruct.getResource("dynamic_block_models");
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
    public ResourceLocation id() {
      return TConstruct.getResource("head_items");
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs, without main inventory or player preview
      ctx.sendCommand("gamemode survival");
      ctx.sendCommand("clear @s");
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
        ResourceLocation texture = BuiltInRegistries.ITEM.getKey(egg.asItem()).withPath(path -> "textures/item/" + path + ".png");
        if (ctx.mc().getResourceManager().getResource(texture).isEmpty()) {
          throw new IllegalStateException("missing spawn egg texture " + texture);
        }
      }
      LocalPlayer player = Objects.requireNonNull(ctx.mc().player);
      player.getInventory().setSelectedSlot(0); // hotbar.0 -> the blaze head is held
      ctx.mc().setScreen(new InventoryScreen(player));
      // the screen opens with the cursor centered, over an inventory slot: its tooltip would cover the capture
      ctx.parkMouse();
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      // here rather than in close() so a failed assert in open() doesn't leave the rest of the suite in survival
      ctx.mc().setScreen(null);
      ctx.sendCommand("clear @s");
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
    public ResourceLocation id() {
      return TConstruct.getResource("dynamic_item_icons");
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
        TinkerTools.pickaxe.get().getRenderTool(),
        TinkerTools.arrow.get().getRenderTool(),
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
      // resolve each stack like GuiGraphics#renderItem does, twice: the identity must be stable for the atlas to reuse it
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
      ctx.mc().setScreen(new InventoryScreen(player));
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      // here rather than in close() so a failed assert in open() doesn't leave the rest of the suite in survival
      ctx.mc().setScreen(null);
      ctx.sendCommand("clear @s");
      ctx.sendCommand("gamemode creative");
    }
  }

  /**
   * No menu: boosts the player past 20 HP and captures the in-world HUD to verify Mantle's custom extra-heart renderer. In survival, as the
   * health row only draws there; asserts the orange extra hearts in the health row, the positive control for {@code extra_hearts_creative}.
   */
  private static class ExtraHeartsScenario implements UiTestScenario {
    private final BlockPos pos = SITE.offset(60, 0, 0);
    /** Game mode before the scenario, restored in cleanup */
    private GameType previousMode = GameType.CREATIVE;

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource("extra_hearts");
    }

    @Override
    public void prepare(UiTestContext ctx) {
      prepareRig(ctx);
      ctx.sendCommand("gamemode survival");
    }

    /** Black wall, fixed camera and 40 max health at full health */
    protected void prepareRig(UiTestContext ctx) {
      previousMode = Objects.requireNonNull(ctx.mc().gameMode).getPlayerMode();
      // a fixed camera facing a black concrete wall the scenario builds itself, so nothing behind the HUD (clouds, light terrain) passes for hearts
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState();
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
      if (!Objects.requireNonNull(ctx.mc().gameMode).canHurtPlayer()) {
        throw new IllegalStateException("extra_hearts: the player is not in survival (" + ctx.mc().gameMode.getPlayerMode() + "), so no health row draws");
      }
    }

    @Override
    public void close(UiTestContext ctx) {
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      int left = guiWidth / 2 - 91;
      // the suite captured this same frame just before close() (RenderTargetCapture, no frame rendered in between)
      try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
        int orange = countGuiRegion(image, left, guiHeight - 39, left + 80, guiHeight - 30, guiWidth, guiHeight, "extra_hearts: orange hearts in the health row",
                                    hued(10, 45, 0.5f, 150));
        if (orange < 150) {
          throw new IllegalStateException("extra_hearts: only " + orange + " orange heart pixels in the health row, Mantle's extra hearts are not drawn");
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.sendCommand("gamemode " + previousMode.getName());
    }
  }

  /**
   * Mantle's extra hearts must not draw in creative mode, where vanilla draws no health row: from the 1.21.1 port until this fix they did
   * (NeoForge posts {@code RenderGuiLayerEvent.Pre} before the vanilla health layer checks {@code canHurtPlayer}; upstream checked
   * {@code shouldDrawSurvivalElements}). Same rig as {@code extra_hearts} (40 max health, black wall), in creative: no orange (Mantle) or red (vanilla)
   * heart pixels and nothing bright at all in the health row. Positive control in the same frame: the HUD is shown and the hotbar right below the
   * health row is drawn; {@code extra_hearts} is the positive control for the hearts themselves.
   */
  private static class ExtraHeartsCreativeScenario extends ExtraHeartsScenario {
    @Override
    public ResourceLocation id() {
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
      if (ctx.mc().options.hideGui) {
        throw new IllegalStateException("extra_hearts_creative: control, the HUD is hidden, an empty health row proves nothing");
      }
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      int left = guiWidth / 2 - 91;
      IntPredicate bright = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 80;
      try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
        // control: the hotbar (182 x 22 at the bottom center) draws in the same frame, so the HUD is on it
        int hotbar = countGuiRegion(image, left, guiHeight - 22, left + 182, guiHeight, guiWidth, guiHeight, "extra_hearts_creative: control, the hotbar", bright);
        if (hotbar < 3000) {
          throw new IllegalStateException("extra_hearts_creative: control, the hotbar is not drawn (" + hotbar + " bright pixels), an empty health row proves nothing");
        }
        int x0 = left, y0 = guiHeight - 39, x1 = left + 80, y1 = guiHeight - 30;
        int orange = countGuiRegion(image, x0, y0, x1, y1, guiWidth, guiHeight, "extra_hearts_creative: orange (Mantle) hearts in the health row", hued(10, 45, 0.5f, 150));
        int red = countGuiRegion(image, x0, y0, x1, y1, guiWidth, guiHeight, "extra_hearts_creative: red (vanilla) hearts in the health row",
                                 hued(0, 10, 0.5f, 120).or(hued(345, 360, 0.5f, 120)));
        int brightHearts = countGuiRegion(image, x0, y0, x1, y1, guiWidth, guiHeight, "extra_hearts_creative: anything drawn over the black wall in the health row", bright);
        if (orange >= 10 || red >= 10 || brightHearts >= 30) {
          throw new IllegalStateException("extra_hearts_creative: a health row draws in creative (" + orange + " orange, " + red + " red, " + brightHearts
                                          + " bright pixels); Mantle's extra hearts must skip creative like the vanilla health layer");
        }
      }
    }
  }

  /**
   * Counts the pixels of a GUI rectangle that pass the test, logging the count and the average color to recalibrate. Fails on a degenerate region,
   * which would pass a "none match" check trivially.
   */
  private static int countGuiRegion(NativeImage image, int gx0, int gy0, int gx1, int gy1, int guiWidth, int guiHeight, String description, IntPredicate test) {
    int x0 = Math.max(0, Math.round(gx0 * image.getWidth() / (float) guiWidth)), x1 = Math.min(image.getWidth(), Math.round(gx1 * image.getWidth() / (float) guiWidth));
    int y0 = Math.max(0, Math.round(gy0 * image.getHeight() / (float) guiHeight)), y1 = Math.min(image.getHeight(), Math.round(gy1 * image.getHeight() / (float) guiHeight));
    if (x1 <= x0 || y1 <= y0) {
      throw new IllegalStateException(description + ": empty region [" + x0 + "," + y0 + ".." + x1 + "," + y1 + "] in a " + image.getWidth() + "x" + image.getHeight() + " frame");
    }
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

  /**
   * Pixels of a hue range that are bright and saturated enough, so grey and dark (shadow) pixels fail.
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

/* Worn Tinkers armor and trims */

  /**
   * Opens a survival inventory with trimmed plate armor, worn (player preview) and as items: vanilla trim materials (iron, gold, resin) and a
   * Tinkers one (cobalt). Asserts the trim data is on the client stacks and every sprite the item and worn models look up exists (item icons on the
   * blocks atlas, including an armor specific {@code iron_darker} palette; worn textures on the armor trims atlas under
   * {@code trims/entity/humanoid(_leggings)/}, where vanilla moved them in 1.21.4).
   * <p>
   * Worn armor: Tinkers armor draws through {@code TinkerArmorLayer}, not vanilla's equipment layer, which drew it as iron armor since 1.21.4.
   * Asserts each worn piece has Tinkers' equipment asset (a transparent layer vanilla skips) and an armor renderer whose layers give a material
   * texture and a trim, then after the capture samples the player preview: the copper helmet must be orange and the gold leggings yellow, not grey.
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
    /** Vanilla palettes beyond the base ones, which vanilla stitches on the blocks atlas */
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
    public ResourceLocation id() {
      return TConstruct.getResource("trimmed_armor");
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs, without main inventory or player preview
      ctx.sendCommand("gamemode survival");
      ctx.runOnServer(() -> {
        ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
        // a block menu an earlier scenario left open on the server would keep the armor slots from syncing (only the inventory menu has them)
        player.closeContainer();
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
      TextureAtlas blocks = ctx.mc().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
      TextureAtlas armorTrims = ctx.mc().getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET);
      ModifierId trimModifier = TinkerModifiers.trim.getId();
      for (Trim trim : WORN) {
        // the data synced to the client
        ItemStack worn = player.getItemBySlot(trim.type.getSlot());
        ToolStack tool = ToolStack.from(worn);
        String material = tool.getPersistentData().getString(TrimModule.materialKey(trimModifier));
        if (!worn.is(TinkerTools.plateArmor.get(trim.type)) || tool.getModifierLevel(trimModifier) != 1 || !trim.trimMaterial.equals(material)) {
          throw new IllegalStateException("trimmed_armor: worn " + trim.type + " lacks its trim, found " + worn + " with material '" + material + "'");
        }
        TrimMaterial trimMaterial = materials.getValue(ResourceLocation.parse(trim.trimMaterial));
        TrimPattern pattern = patterns.getValue(ResourceLocation.parse(trim.pattern));
        if (trimMaterial == null || pattern == null) {
          throw new IllegalStateException("trimmed_armor: client registries lack trim material " + trim.trimMaterial + " or pattern " + trim.pattern);
        }
        String suffix = trimMaterial.assets().base().suffix();
        // item icon, as TrimModifierModel looks it up: vanilla and Tinkers materials on the blocks atlas
        ResourceLocation icon = ResourceLocation.withDefaultNamespace("trims/items/" + trim.type.getName() + "_trim_" + suffix);
        assertSprite(blocks, icon);
        // the worn texture, as TrimArmorTextureSupplier looks it up
        ResourceLocation patternAsset = pattern.assetId();
        String armorPath = "trims/entity/" + (trim.type == ArmorType.LEGGINGS ? "humanoid_leggings/" : "humanoid/") + patternAsset.getPath();
        assertSprite(armorTrims, patternAsset.withPath(armorPath + "_" + suffix));
        assertWornRenderer(worn, trim, player.registryAccess());
      }
      for (String palette : EXTRA_PALETTES) {
        assertSprite(blocks, ResourceLocation.withDefaultNamespace("trims/items/helmet_trim_" + palette));
      }
      InventoryScreen screen = new InventoryScreen(player);
      ctx.mc().setScreen(screen);
      // mouse on the center of the player preview, so the player faces the camera
      moveGuiMouse(ctx, screen.leftPos + 50.5, screen.topPos + 43);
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
      ResourceLocation untinted = info.texture();
      if (textures.isEmpty() || !(textures.getFirst() instanceof TintedArmorTexture plating)
          || !(plating.color() == info.vertexColor() || plating.color() == -1 && untinted != null && plating.texture().getPath().endsWith('_' + untinted.getNamespace() + '_' + untinted.getPath() + ".png"))) {
        String found = textures.isEmpty() ? "nothing" : textures.getFirst() instanceof TintedArmorTexture tinted ? tinted.texture() + " #" + Integer.toHexString(tinted.color()) : textures.getFirst().toString();
        throw new IllegalStateException("trimmed_armor: worn " + trim.type + " plating is not the " + trim.material + " texture (color #" + Integer.toHexString(info.vertexColor()) + "), found " + found);
      }
      if (textures.stream().noneMatch(texture -> texture instanceof TrimArmorTexture)) {
        throw new IllegalStateException("trimmed_armor: worn " + trim.type + " lacks a trim texture, layers give " + textures);
      }
    }

    /** Fails if the atlas has no sprite with that name */
    private static void assertSprite(TextureAtlas atlas, ResourceLocation name) {
      if (MissingTextureAtlasSprite.getLocation().equals(atlas.getSprite(name).contents().name())) {
        throw new IllegalStateException("trimmed_armor: atlas " + atlas.location() + " has no sprite " + name);
      }
    }

    @Override
    public void close(UiTestContext ctx) {
      // the frame just captured is still in the main target (RenderTargetCapture, no frame rendered in between)
      if (ctx.mc().screen instanceof InventoryScreen screen) {
        try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
          double scale = (double) image.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
          // the copper plating beside a neutral stripe: grey (vanilla iron) armor fails the first, skin or hair fails at least one of them
          assertGuiRegion(image, scale, screen, HELMET_REGION, "trimmed_armor: worn copper helmet", COPPER);
          assertGuiRegion(image, scale, screen, HELMET_TRIM_REGION, "trimmed_armor: iron trim on the worn helmet", NEUTRAL);
          assertGuiRegion(image, scale, screen, LEGGINGS_REGION, "trimmed_armor: worn gold leggings", GOLD);
        }
      } else {
        throw new IllegalStateException("trimmed_armor: the inventory closed before the capture, found " + ctx.mc().screen);
      }
      ctx.mc().setScreen(null);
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
      ctx.mc().setScreen(null);
      // the server is resolved here, not in the task: after the last scenario of a run the suite leaves the world before the server runs the task;
      // through runOnServer rather than a clear command, which can land after the next scenario equipped its own items
      MinecraftServer server = Objects.requireNonNull(ctx.mc().getSingleplayerServer(), "uitest: no integrated server");
      ctx.runOnServer(() -> server.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
      ctx.sendCommand("gamemode creative");
    }
  }

  /**
   * Moves the game's mouse to the given GUI coordinates, so a screen draws as if hovered there. The handler's position is set directly, like
   * Mantle's {@code UiTestContext#parkMouse}: OS input is isolated during the suite.
   */
  private static void moveGuiMouse(UiTestContext ctx, double guiX, double guiY) {
    Window window = ctx.mc().getWindow();
    try {
      Field x = MouseHandler.class.getDeclaredField("xpos");
      Field y = MouseHandler.class.getDeclaredField("ypos");
      x.setAccessible(true);
      y.setAccessible(true);
      x.setDouble(ctx.mc().mouseHandler, guiX * window.getScreenWidth() / window.getGuiScaledWidth());
      y.setDouble(ctx.mc().mouseHandler, guiY * window.getScreenHeight() / window.getGuiScaledHeight());
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("uitest: failed to move the mouse", e);
    }
  }

  /**
   * No menu: Tinkers armor worn by entities other than the player, drawn by {@code TinkerArmorLayer} on their renderers: an armor
   * stand with the slimeskull (bone skull on skyslime) and slime suit, an armor stand with travelers gear, a zombie with plate armor and an armor
   * stand turned away from the player wearing only the slime wings, a chestplate with the wings modifier. Asserts the renderer of each spawned entity
   * has the Tinkers armor layer, then samples the frame: the slime suit must be teal, the slimeskull's bone skull on the stand's head, tinted with
   * the skyslime render info color, teal too, the travelers cuirass must be leather brown, the zombie's plate gold and the enderslime wings purple over the
   * back of the last stand, which the bare stands, zombie and background are not.
   */
  private static class WornArmorScenario implements UiTestScenario {
    private final BlockPos origin = SITE.offset(100, 0, 0);
    /** Entities spawned by this scenario (on the server thread), removed on cleanup */
    private final List<LivingEntity> spawned = new CopyOnWriteArrayList<>();

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource("worn_armor");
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
        // persistent: when worn_armor runs first the player can still be over 128 blocks away when this runs (the /tp lands later),
        // and the server despawns a non-persistent zombie that far from every player
        zombie.setPersistenceRequired();
        EnumObject<ArmorType, ModifiableArmorItem> plate = TinkerTools.plateArmor;
        spawn(level, zombie, 2,
              armor(plate.get(ArmorType.HELMET), MaterialIds.gold, MaterialIds.gold), armor(plate.get(ArmorType.CHESTPLATE), MaterialIds.gold, MaterialIds.gold),
              armor(plate.get(ArmorType.LEGGINGS), MaterialIds.gold, MaterialIds.gold), armor(plate.get(ArmorType.BOOTS), MaterialIds.gold, MaterialIds.gold));
        // the slime wings alone, on a stand turned away from the player so the wings hang over its back in view
        ArmorStand wingsStand = new ArmorStand(level, 0, 0, 0);
        spawn(level, wingsStand, -4, ItemStack.EMPTY, armor(TinkerTools.slimeWings.get(), MaterialIds.enderslime), ItemStack.EMPTY, ItemStack.EMPTY);
        wingsStand.setYRot(-90);
        wingsStand.setYHeadRot(-90);
        wingsStand.setYBodyRot(-90);
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20; // entity tracking sync
    }

    @Override
    public void open(UiTestContext ctx) {
      ClientLevel level = Objects.requireNonNull(ctx.mc().level);
      if (spawned.size() != 4) {
        throw new IllegalStateException("worn_armor: expected 4 spawned entities, found " + spawned);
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
    /** Leather cuirass of the travelers stand: hue 10-25, saturation from 0.48; the bare stand's oak is about hue 38 */
    private static final float[] TRAVELERS_REGION = {615 / 1280f, 440 / 720f, 645 / 1280f, 500 / 720f};
    private static final IntPredicate LEATHER = hued(0, 25, 0.4f, 30);
    /** Gold chestplate of the zombie: hue 44-58, saturation from 0.61; the bare zombie is green and blue */
    private static final float[] ZOMBIE_REGION = {865 / 1280f, 420 / 720f, 925 / 1280f, 510 / 720f};
    private static final IntPredicate GOLD = hued(40, 60, 0.5f, 60);
    /**
     * Forehead of the bone skull on the slimeskull stand's head, posed with the head, between the slime helmet's rim and the eye sockets: the skull is
     * tinted with the skyslime render info color, teal like the suit, hue 178-180 and saturation 0.38-0.40 as captured (522 of 522 pixels). With that color
     * byte-swapped (red and blue, 3.14.0 to 3.14.4) it was olive, average #555634, and 0 of 522 pixels matched. This checks the tint, not that the skull
     * is drawn: without the skull the far side of the teal slime helmet would show here.
     */
    private static final float[] SKULL_REGION = {332 / 1280f, 320 / 720f, 390 / 1280f, 329 / 720f};
    /**
     * Lower half of the enderslime wings hanging beside the turned stand, below its purple chestplate layer: hue 277-287 and saturation 0.24-0.83 as
     * captured; without the wings the grass behind (hue 86)
     */
    private static final float[] WINGS_REGION = {20 / 1280f, 460 / 720f, 80 / 1280f, 530 / 720f};
    private static final IntPredicate WINGS = hued(260, 300, 0.2f, 80);

    @Override
    public void close(UiTestContext ctx) {
      // the frame just captured is still in the main target (RenderTargetCapture, no frame rendered in between)
      try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
        assertFrameRegion(image, SLIME_REGION, "worn_armor: skyslime suit on the armor stand", SKYSLIME);
        assertFrameRegion(image, SKULL_REGION, "worn_armor: skyslime-tinted skull of the slimeskull", SKYSLIME);
        assertFrameRegion(image, TRAVELERS_REGION, "worn_armor: travelers cuirass on the armor stand", LEATHER);
        assertFrameRegion(image, ZOMBIE_REGION, "worn_armor: gold plate on the zombie", GOLD);
        assertFrameRegion(image, WINGS_REGION, "worn_armor: slime wings on the turned armor stand", WINGS);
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

  /** Bright neutral (grey to white) pixels, such as an iron trim */
  private static final IntPredicate NEUTRAL = color -> {
    int max = Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color)));
    int min = Math.min(ARGB.red(color), Math.min(ARGB.green(color), ARGB.blue(color)));
    return max >= 120 && max - min < 0.2f * max;
  };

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

  /* Tool use states and use state item models */

  /** Builds a Tinkers tool from the given materials */
  private static ItemStack tool(IModifiable item, MaterialId... materials) {
    return ToolStack.createTool(item.asItem(), item.getToolDefinition(), MaterialNBT.of(Arrays.stream(materials).map(material -> MaterialVariant.of(material, "")).toArray(MaterialVariant[]::new))).createStack();
  }

  /**
   * Base of the tool use scenarios: in front of a black wall the player holds a Tinkers tool built on the server in the first hotbar slot and keeps
   * the use key down, so the game uses it for the whole capture.
   */
  private abstract static class ToolUseScenario implements UiTestScenario {
    protected final String name;
    private final BlockPos pos;

    ToolUseScenario(String name, BlockPos pos) {
      this.name = name;
      this.pos = pos;
    }

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(name);
    }

    /** Builds the held item, on the server thread */
    protected abstract ItemStack createStack();

    /** Adds anything else the player needs, on the server thread */
    protected void addItems(Inventory inventory) {}

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState();
        // a black wall north of the player and a black floor, so the measured regions only see the tool and the HUD
        for (BlockPos block : BlockPos.betweenClosed(pos.offset(-4, -1, -3), pos.offset(4, 4, 2))) {
          level.setBlockAndUpdate(block, block.getZ() - pos.getZ() == -3 || block.getY() < pos.getY() ? black : air);
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
        player.removeAllEffects();
        Inventory inventory = player.getInventory();
        inventory.clearContent();
        inventory.setItem(0, createStack());
        addItems(inventory);
        inventory.setSelectedSlot(0);
        player.connection.teleport(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
      });
      ctx.player().getInventory().setSelectedSlot(0);
    }

    @Override
    public int prepareSettleTicks() {
      // the selected item's name above the hotbar fades out after about 2 seconds
      return 60;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      ctx.parkMouse();
      // hold the use key: the game starts using the item and keeps using it while the key is down
      ctx.mc().options.keyUse.setDown(true);
    }

    @Override
    public int settleTicks() {
      return 15;
    }

    /**
     * Problems with the use of the held item: not using it with the animation, or no use ticks left. The use states and the use state models only
     * apply while {@code getUseItemRemainingTicks() > 0}; the use duration of an interaction tool comes from the active modifier, which the client
     * writes into the tool data.
     */
    protected List<String> useProblems(UiTestContext ctx, Item item, ItemUseAnimation animation) {
      LocalPlayer player = ctx.player();
      List<String> problems = new ArrayList<>();
      if (!player.isUsingItem() || !player.getUseItem().is(item)) {
        problems.add("expected the player using " + BuiltInRegistries.ITEM.getKey(item) + ", using " + player.getUseItem() + " (" + player.isUsingItem() + ")");
        return problems;
      }
      ItemUseAnimation actual = player.getUseItem().getUseAnimation();
      if (actual != animation) {
        problems.add("use animation " + actual + ", expected " + animation);
      }
      if (player.getUseItemRemainingTicks() <= 0) {
        problems.add("the client uses the item with " + player.getUseItemRemainingTicks() + " ticks left (use duration " + player.getUseItem().getUseDuration(player)
                     + "), so no use state applies");
      }
      return problems;
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.mc().options.keyUse.setDown(false);
      if (ctx.player().isUsingItem()) {
        ctx.player().stopUsingItem();
      }
      ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
      // the server is resolved here, not in the task: after the last scenario of a run the suite leaves the world before the server runs the task
      MinecraftServer server = Objects.requireNonNull(ctx.mc().getSingleplayerServer(), "uitest: no integrated server");
      ctx.runOnServer(() -> server.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
    }
  }

  /**
   * In front of a black wall the player charges a javelin throw (use key held): the throwing module uses {@code ItemUseAnimation.SPEAR}, this line's
   * trident hold, and the {@code tconstruct:charging} item model property is 1.75, the throwing state, with use ticks left on the client. No pixels:
   * the first person throw pose (the {@code SPEAR} case of the item client extension) is not measured here.
   */
  private static class ThrowUsePoseScenario extends ToolUseScenario {
    ThrowUsePoseScenario() {
      super("throw_use_pose", SITE.offset(470, 0, 0));
    }

    @Override
    protected ItemStack createStack() {
      return tool(TinkerTools.javelin.get(), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood, MaterialIds.wood);
    }

    @Override
    public void close(UiTestContext ctx) {
      List<String> problems = useProblems(ctx, TinkerTools.javelin.get(), ItemUseAnimation.SPEAR);
      LocalPlayer player = ctx.player();
      float charging = new TinkerItemProperties.Charging().get(player.getUseItem(), ctx.mc().level, player, 0);
      if (charging != 1.75f) {
        problems.add("tconstruct:charging is " + charging + ", expected 1.75 (throwing)");
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }
  }

  /** Use state of a {@link UseStateModelScenario} */
  private enum UseState {
    /** Longbow drawn (use key held): the pulling models change the limb and bowstring textures, so the hotbar icon differs */
    BOW_PULLING("use_model_bow_pulling", 620, ItemDisplayContext.GUI, CameraType.FIRST_PERSON, ItemUseAnimation.BOW),
    /** Javelin charging a throw (use key held): the throwing model only changes the third person display transform */
    JAVELIN_THROWING("use_model_javelin_throwing", 660, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, CameraType.THIRD_PERSON_BACK, ItemUseAnimation.SPEAR);

    final String id;
    final int offset;
    /** Display context in which the state model differs from the idle one */
    final ItemDisplayContext context;
    final CameraType camera;
    final ItemUseAnimation animation;

    UseState(String id, int offset, ItemDisplayContext context, CameraType camera, ItemUseAnimation animation) {
      this.id = id;
      this.offset = offset;
      this.context = context;
      this.camera = camera;
      this.animation = animation;
    }
  }

  /**
   * Tool item models dispatch on use states (from 1.21.4 until the use state fix the generated item definitions only dispatched on {@code tconstruct:broken},
   * so the pulling and throwing models never showed). In front of a black wall the player holds the tool in hotbar slot 0 and uses it; slots 1 and 2
   * hold idle copies.
   * <ul>
   *   <li>Model: the render state the game's item model resolver builds for the used stack, in the state's display context, must differ from the one
   *   of the idle copy (model identity; for the javelin's display transform state also the transformed model bounds). Control: the two idle copies
   *   resolve alike.</li>
   *   <li>Pixels, bow: the hotbar draws each stack with the player as its owner, so the icon of slot 0 must differ from slot 1's, read from the
   *   frame the suite captured. Control: slots 1 and 2 are equal and slot 1 shows an icon (differs from the empty slot 8).</li>
   * </ul>
   */
  private static class UseStateModelScenario extends ToolUseScenario {
    /** Channel difference above which two pixels differ */
    private static final int PIXEL_DIFFERENCE = 40;
    /** Least differing pixels between the used icon and the idle one; least icon pixels of the idle slot against the empty slot (the control) */
    private static final int MIN_ICON_DIFFERENCE = 20, MIN_ICON_PIXELS = 60;
    private final UseState state;

    UseStateModelScenario(UseState state) {
      super(state.id, SITE.offset(state.offset, 0, 0));
      this.state = state;
    }

    @Override
    protected ItemStack createStack() {
      return switch (state) {
        case BOW_PULLING -> tool(TinkerTools.longbow.get(), MaterialIds.wood, MaterialIds.wood, MaterialIds.wood, MaterialIds.string);
        case JAVELIN_THROWING -> tool(TinkerTools.javelin.get(), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood, MaterialIds.wood);
      };
    }

    @Override
    protected void addItems(Inventory inventory) {
      ItemStack tool = inventory.getItem(0);
      inventory.setItem(1, tool.copy());
      inventory.setItem(2, tool.copy());
      if (state == UseState.BOW_PULLING) {
        inventory.setItem(3, new ItemStack(Items.ARROW, 64));
      }
    }

    @Override
    public void open(UiTestContext ctx) {
      // clears the particles (clearParticles is private on this line), keeping the current level
      ctx.mc().particleEngine.setLevel(ctx.mc().level);
      ctx.mc().options.setCameraType(state.camera);
      // a standing player never turns its body, it only clamps it to 50 degrees of the head: face the body forward so the frame does not depend on
      // what ran before
      LocalPlayer player = ctx.player();
      player.yBodyRot = player.yBodyRotO = player.yHeadRot = player.yHeadRotO = player.getYRot();
      super.open(ctx);
    }

    @Override
    public int settleTicks() {
      // the longbow reaches its second pulling stage
      return 20;
    }

    /** Render state the game's item model resolver builds for the stack held by the player */
    private TrackingItemStackRenderState resolve(UiTestContext ctx, LocalPlayer player, ItemStack stack) {
      TrackingItemStackRenderState renderState = new TrackingItemStackRenderState();
      ctx.mc().getItemModelResolver().updateForLiving(renderState, stack, state.context, player);
      return renderState;
    }

    /** Region of the icon of a hotbar slot in image pixels (x0, y0, x1, y1), one GUI pixel inside the 16 x 16 icon */
    private static int[] slotRegion(UiTestContext ctx, NativeImage image, int slot) {
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      float scale = image.getWidth() / (float) guiWidth;
      // Gui#renderItemHotbar: x = screen center - 90 + slot * 20 + 2, y = GUI height - 19
      int x = guiWidth / 2 - 90 + slot * 20 + 2, y = guiHeight - 19;
      return new int[] {Math.round((x + 1) * scale), Math.round((y + 1) * scale), Math.round((x + 15) * scale), Math.round((y + 15) * scale)};
    }

    /** Pixels differing between the icons of two hotbar slots */
    private static int iconDifference(UiTestContext ctx, NativeImage image, int slotA, int slotB) {
      int[] a = slotRegion(ctx, image, slotA), b = slotRegion(ctx, image, slotB);
      int count = 0;
      for (int dy = 0; dy < a[3] - a[1]; dy++) {
        for (int dx = 0; dx < a[2] - a[0]; dx++) {
          int colorA = image.getPixel(a[0] + dx, a[1] + dy), colorB = image.getPixel(b[0] + dx, b[1] + dy);
          int difference = Math.max(Math.abs(ARGB.red(colorA) - ARGB.red(colorB)), Math.max(Math.abs(ARGB.green(colorA) - ARGB.green(colorB)), Math.abs(ARGB.blue(colorA) - ARGB.blue(colorB))));
          if (difference > PIXEL_DIFFERENCE) {
            count++;
          }
        }
      }
      return count;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      List<String> problems = useProblems(ctx, player.getInventory().getItem(0).getItem(), state.animation);
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
      Inventory inventory = player.getInventory();
      ItemStack used = inventory.getItem(0), idle = inventory.getItem(1), idleCopy = inventory.getItem(2);
      // model: the used stack resolves to another model than the idle copy, the two idle copies alike
      TrackingItemStackRenderState usedState = resolve(ctx, player, used), idleState = resolve(ctx, player, idle), copyState = resolve(ctx, player, idleCopy);
      if (!idleState.getModelIdentity().equals(copyState.getModelIdentity())) {
        problems.add("control, the two idle copies resolve to different item models in " + state.context);
      } else if (usedState.getModelIdentity().equals(idleState.getModelIdentity())) {
        problems.add("the " + state.name().toLowerCase(Locale.ROOT) + " stack resolves to the idle item model in " + state.context
                     + ": the item definition does not dispatch on the use state");
      }
      if (state.context != ItemDisplayContext.GUI && usedState.getModelBoundingBox().equals(idleState.getModelBoundingBox())) {
        problems.add("the " + state.name().toLowerCase(Locale.ROOT) + " model has the idle display transform in " + state.context + " (bounds "
                     + usedState.getModelBoundingBox() + ")");
      }
      if (state.context == ItemDisplayContext.GUI) {
        // the frame the suite captured just before close() (RenderTargetCapture, no frame rendered in between)
        try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
          int used0 = iconDifference(ctx, image, 0, 1), idle12 = iconDifference(ctx, image, 1, 2), icon = iconDifference(ctx, image, 1, 8);
          TConstruct.LOG.info("{}: hotbar icon differences: used vs idle {}, idle vs idle {}, idle vs empty {}", name, used0, idle12, icon);
          if (icon < MIN_ICON_PIXELS || idle12 > 2) {
            problems.add("control, hotbar slots 1 and 2 must show the same icon (" + idle12 + " pixels differ, at most 2) and slot 1 an icon (" + icon
                         + " pixels against the empty slot 8, at least " + MIN_ICON_PIXELS + ")");
          } else if (used0 < MIN_ICON_DIFFERENCE) {
            problems.add("the hotbar icon of the " + state.name().toLowerCase(Locale.ROOT) + " stack is the idle icon (" + used0 + " pixels differ from slot 1, at least "
                         + MIN_ICON_DIFFERENCE + " expected)");
          }
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }
  }

  /**
   * Item a {@link BlockPoseScenario} blocks with, and where its blocking model shows in a 1280 x 720 frame. Measured: plate shield 0.222 of the frame
   * from y = 0.43, sword 0.037 from y = 0.60 with the plain arm transform for the block; without it (vanilla's non-shield block pose) 0.024 from y = 0.80 and 0.0003
   * from y = 0.98.
   */
  private enum BlockingItem {
    /** Plate shield, blocking from its trait: the {@code shield_blocking} display variant, the shield over the lower right of the view */
    PLATE_SHIELD("shield_block_pose", 450, 0.12f, 0.55f),
    /** Sword with the blocking modifier: the {@code blocking} display variant of a tool, held low across the view */
    SWORD("sword_block_pose", 480, 0.015f, 0.70f);

    final String id;
    final int offset;
    /** Least share of the frame the item covers */
    final float minCoverage;
    /** Highest top edge of the item, as a share of the frame height from the top */
    final float maxTop;

    BlockingItem(String id, int offset, float minCoverage, float maxTop) {
      this.id = id;
      this.offset = offset;
      this.minCoverage = minCoverage;
      this.maxTop = maxTop;
    }
  }

  /**
   * First person block pose. In front of a black wall the player blocks (use key held, {@code BLOCK}) with a Tinkers item in the main hand, the off hand
   * empty, so the frame only shows the item and the HUD. The blocking item models ({@code tconstruct:charging} 2) only set first person display
   * transforms, made for the plain arm transform (upstream's block pose). Vanilla turns any blocking item that is not a {@code ShieldItem} sideways,
   * which pushed both items mostly out of the view, so the Tinkers item client extension keeps the plain arm transform for the block.
   * <ul>
   *   <li>Extension: the used item has the Tinkers item client extension, which applies the plain arm transform for the blocking hand and leaves the
   *   other (idle) hand to vanilla.</li>
   *   <li>Third person: the extension gives no arm pose, so vanilla's {@code BLOCK} applies ({@code PlayerRenderer#getArmPose} keeps any non-null
   *   pose of the extension).</li>
   *   <li>Pixels: the item covers enough of the frame (outside the hotbar and the crosshair) and reaches high enough, read from the frame the suite
   *   captured.</li>
   * </ul>
   */
  private static class BlockPoseScenario extends ToolUseScenario {
    /** Brightest channel from which a pixel belongs to the item rather than the black wall */
    private static final int ITEM_BRIGHTNESS = 48;
    private final BlockingItem item;

    BlockPoseScenario(BlockingItem item) {
      super(item.id, SITE.offset(item.offset, 0, 0));
      this.item = item;
    }

    @Override
    protected ItemStack createStack() {
      return switch (item) {
        case PLATE_SHIELD -> tool(TinkerTools.plateShield.get(), MaterialIds.wood, MaterialIds.iron);
        case SWORD -> {
          ToolStack sword = ToolStack.copyFrom(tool(TinkerTools.sword.get(), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood));
          sword.addModifier(ModifierIds.blocking, 1);
          yield sword.createStack();
        }
      };
    }

    @Override
    public void open(UiTestContext ctx) {
      // clears the particles (clearParticles is private on this line), keeping the current level
      ctx.mc().particleEngine.setLevel(ctx.mc().level);
      ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
      super.open(ctx);
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      List<String> problems = useProblems(ctx, player.getInventory().getItem(0).getItem(), ItemUseAnimation.BLOCK);
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
      ItemStack stack = player.getUseItem();
      float charging = new TinkerItemProperties.Charging().get(stack, ctx.mc().level, player, 0);
      if (charging != 2) {
        problems.add("tconstruct:charging is " + charging + ", expected 2 (blocking)");
      }
      IClientItemExtensions extensions = IClientItemExtensions.of(stack);
      if (!(extensions instanceof ModifiableItemClientExtension)) {
        problems.add("the item has no Tinkers item client extension (" + extensions + "), vanilla turns a non-ShieldItem sideways");
      } else {
        PoseStack pose = new PoseStack();
        boolean handled = extensions.applyForgeHandTransform(pose, player, player.getMainArm(), stack, 0, 0, 0);
        // ItemInHandRenderer#applyItemArmTransform with no equip progress
        Matrix4f expected = new Matrix4f().translate((player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1) * 0.56f, -0.52f, -0.72f);
        if (!handled) {
          problems.add("the extension leaves the block to vanilla's transform (applyForgeHandTransform returned false)");
        } else if (!pose.last().pose().equals(expected, 1e-5f)) {
          problems.add("the block arm transform is not the plain arm transform: " + pose.last().pose() + ", expected " + expected);
        }
        if (extensions.applyForgeHandTransform(new PoseStack(), player, player.getMainArm().getOpposite(), stack, 0, 0, 0)) {
          problems.add("the extension handles the hand that is not blocking, vanilla's transform must apply there");
        }
        ArmPose extensionPose = extensions.getArmPose(player, InteractionHand.MAIN_HAND, stack);
        if (extensionPose != null) {
          problems.add("the extension gives the third person arm pose " + extensionPose + ", expected none (vanilla's)");
        }
      }
      ArmPose thirdPerson = thirdPersonPose(player, stack, InteractionHand.MAIN_HAND);
      if (thirdPerson != ArmPose.BLOCK) {
        problems.add("third person pose while blocking " + thirdPerson + ", expected BLOCK");
      }
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      // the frame the suite captured just before close() (RenderTargetCapture, no frame rendered in between)
      try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
        float scale = image.getWidth() / (float) guiWidth;
        // Gui#renderItemHotbar: 182 x 22 at the bottom center (the selected slot frame 24 x 23); the crosshair: 15 x 15 at the center
        int hotbarX0 = Math.round((guiWidth / 2 - 92) * scale), hotbarX1 = Math.round((guiWidth / 2 + 92) * scale), hotbarY0 = Math.round((guiHeight - 23) * scale);
        int crossX0 = Math.round((guiWidth / 2 - 8) * scale), crossX1 = Math.round((guiWidth / 2 + 8) * scale);
        int crossY0 = Math.round((guiHeight / 2 - 8) * scale), crossY1 = Math.round((guiHeight / 2 + 8) * scale);
        int count = 0, minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -1, maxY = -1;
        long sumX = 0, sumY = 0;
        for (int y = 0; y < image.getHeight(); y++) {
          for (int x = 0; x < image.getWidth(); x++) {
            if (y >= hotbarY0 && x >= hotbarX0 && x < hotbarX1 || x >= crossX0 && x < crossX1 && y >= crossY0 && y < crossY1) {
              continue;
            }
            int color = image.getPixel(x, y);
            if (Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= ITEM_BRIGHTNESS) {
              count++;
              sumX += x;
              sumY += y;
              minX = Math.min(minX, x);
              minY = Math.min(minY, y);
              maxX = Math.max(maxX, x);
              maxY = Math.max(maxY, y);
            }
          }
        }
        float coverage = count / (float) (image.getWidth() * image.getHeight());
        TConstruct.LOG.info("{}: the item covers {} of {}x{} pixels ({}), bounds [{},{}..{},{}], centre ({},{})", name, count, image.getWidth(), image.getHeight(),
                            String.format(Locale.ROOT, "%.3f", coverage), minX, minY, maxX, maxY,
                            count == 0 ? -1 : sumX / count, count == 0 ? -1 : sumY / count);
        float top = count == 0 ? 1 : minY / (float) image.getHeight();
        if (coverage < item.minCoverage || top > item.maxTop) {
          problems.add(String.format(Locale.ROOT, "the blocking item covers %.4f of the frame from y = %.2f, expected at least %.3f from y <= %.2f: not upstream's block pose",
                                     coverage, top, item.minCoverage, item.maxTop));
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }
  }


  /* Client extensions (dead since 1.21.4: NeoForge 21.2+ removed initializeClient) */

  /**
   * Stands in for an addon's own extension of a Tinkers tool class item: same behaviour as Tinkers' ({@code ModifiableItemClientExtension}), another
   * instance. The dagger is held in no scenario.
   */
  private static final IClientItemExtensions ITEM_SENTINEL = new ModifiableItemClientExtension() {};
  /** Stands in for an addon's own extension of a Tinkers effect class: Venom is shown, so the default (visible) extension draws the same as Tinkers' */
  private static final IClientMobEffectExtensions EFFECT_SENTINEL = new IClientMobEffectExtensions() {};
  /** Whether {@link #registerSentinels} ran */
  private static boolean sentinelsRegistered = false;

  /**
   * uitest only, normal priority: registers extensions for the dagger and Venom the way an addon would for its own Tinkers class objects, before
   * Tinkers' lowest priority listeners. Those must skip them; registering again throws NeoForge's {@code Duplicate client extensions registration}, a
   * mod loading error. Each sentinel draws the same as Tinkers' own extension. {@link ClientExtensionsRegisteredScenario} checks they stayed
   * registered. No sentinel for helmet charging: one would satisfy the sweep in place of {@code ToolClientEvents}' own registration.
   */
  @SubscribeEvent
  static void registerSentinels(RegisterClientExtensionsEvent event) {
    if (!UiTestScenarios.isActive()) {
      return;
    }
    event.registerItem(ITEM_SENTINEL, TinkerTools.dagger.get());
    event.registerMobEffect(EFFECT_SENTINEL, TinkerEffects.venom.get());
    sentinelsRegistered = true;
  }

  /**
   * No menu: every class of the Tinkers mod file implementing a NeoForge client extension interface (directly or through a superclass, Mantle's
   * included), other than abstract ones, is the class of an extension registered for some block, item, mob effect or fluid type; and every Tinkers
   * block, item, mob effect and fluid type whose class (or a superclass) declares an {@code initializeClient(Consumer)} method, of any visibility, has
   * a registered extension. A class written for an extension that nothing registers is how the 1.21.4 removal of {@code initializeClient} went
   * unnoticed. Also checks that the two listeners registering every Tinkers item and effect class run at the lowest priority, after an addon's own
   * registrations, and that they skip what is registered already: the sentinels of {@link #registerSentinels} are still the registered ones.
   */
  private static class ClientExtensionsRegisteredScenario implements UiTestScenario {
    private static final String NAME = "client_extensions_registered";
    private static final List<Class<?>> EXTENSIONS = List.of(IClientItemExtensions.class, IClientMobEffectExtensions.class, IClientFluidTypeExtensions.class, IClientBlockExtensions.class);

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public int prepareSettleTicks() {
      return 1;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 2;
    }

    /** Checks if the object's class or a superclass declares an {@code initializeClient(Consumer)} method, of any visibility */
    private static boolean hasInitializeClient(Object object) {
      for (Class<?> type = object.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
        for (Method method : type.getDeclaredMethods()) {
          if (method.getName().equals("initializeClient") && method.getParameterCount() == 1 && method.getParameterTypes()[0] == Consumer.class) {
            return true;
          }
        }
      }
      return false;
    }

    /** Problem if the listener registering the extensions of every Tinkers item or effect class is not at the lowest priority */
    @Nullable
    private static String priorityProblem(Class<?> listener) {
      try {
        SubscribeEvent subscribe = listener.getDeclaredMethod("registerClientExtensions", RegisterClientExtensionsEvent.class).getAnnotation(SubscribeEvent.class);
        if (subscribe == null || subscribe.priority() != EventPriority.LOWEST) {
          return listener.getSimpleName() + "#registerClientExtensions is not a lowest priority listener (" + subscribe + "), an addon's own registration would be a duplicate";
        }
        return null;
      } catch (NoSuchMethodException e) {
        return listener.getSimpleName() + "#registerClientExtensions not found";
      }
    }

    /** Checks if the type implements a client extension interface, resolving Tinkers classes from the scan data and loading only outside ones */
    private static boolean isExtension(Type type, Map<String, ModFileScanData.ClassData> classes, Map<String, Boolean> memo) {
      String name = type.getClassName();
      Boolean known = memo.get(name);
      if (known != null) {
        return known;
      }
      memo.put(name, false);
      boolean result;
      ModFileScanData.ClassData data = classes.get(name);
      if (data == null) {
        result = false;
        if (!name.startsWith("java.")) {
          try {
            Class<?> outside = Class.forName(name, false, TinkerUiTestScenarios.class.getClassLoader());
            result = EXTENSIONS.stream().anyMatch(extension -> extension.isAssignableFrom(outside));
          } catch (Throwable e) {
            // optional dependency missing: cannot be an extension we register
          }
        }
      } else {
        result = (data.parent() != null && isExtension(data.parent(), classes, memo)) || data.interfaces().stream().anyMatch(i -> isExtension(i, classes, memo));
      }
      memo.put(name, result);
      return result;
    }

    @Override
    public void close(UiTestContext ctx) {
      List<String> problems = new ArrayList<>();
      Set<Class<?>> registered = new HashSet<>();
      for (Block block : BuiltInRegistries.BLOCK) {
        IClientBlockExtensions extensions = IClientBlockExtensions.of(block);
        registered.add(extensions.getClass());
        if (TConstruct.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace()) && hasInitializeClient(block) && extensions == IClientBlockExtensions.DEFAULT) {
          problems.add("block " + BuiltInRegistries.BLOCK.getKey(block) + " (" + block.getClass().getSimpleName() + ") has initializeClient but no registered extension");
        }
      }
      for (Item item : BuiltInRegistries.ITEM) {
        IClientItemExtensions extensions = IClientItemExtensions.of(item);
        registered.add(extensions.getClass());
        if (TConstruct.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace()) && hasInitializeClient(item) && extensions == IClientItemExtensions.DEFAULT) {
          problems.add("item " + BuiltInRegistries.ITEM.getKey(item) + " (" + item.getClass().getSimpleName() + ") has initializeClient but no registered extension");
        }
      }
      for (MobEffect effect : BuiltInRegistries.MOB_EFFECT) {
        IClientMobEffectExtensions extensions = IClientMobEffectExtensions.of(effect);
        registered.add(extensions.getClass());
        if (TConstruct.MOD_ID.equals(BuiltInRegistries.MOB_EFFECT.getKey(effect).getNamespace()) && hasInitializeClient(effect) && extensions == IClientMobEffectExtensions.DEFAULT) {
          problems.add("mob effect " + BuiltInRegistries.MOB_EFFECT.getKey(effect) + " (" + effect.getClass().getSimpleName() + ") has initializeClient but no registered extension");
        }
      }
      for (FluidType type : NeoForgeRegistries.FLUID_TYPES) {
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(type);
        registered.add(extensions.getClass());
        if (TConstruct.MOD_ID.equals(NeoForgeRegistries.FLUID_TYPES.getKey(type).getNamespace()) && hasInitializeClient(type) && extensions == IClientFluidTypeExtensions.DEFAULT) {
          problems.add("fluid type " + NeoForgeRegistries.FLUID_TYPES.getKey(type) + " (" + type.getClass().getSimpleName() + ") has initializeClient but no registered extension");
        }
      }
      ModFileScanData scan = ModList.get().getModFileById(TConstruct.MOD_ID).getFile().getScanResult();
      Map<String, ModFileScanData.ClassData> classes = new HashMap<>();
      for (ModFileScanData.ClassData data : scan.getClasses()) {
        classes.put(data.clazz().getClassName(), data);
      }
      Map<String, Boolean> memo = new HashMap<>();
      List<String> found = new ArrayList<>();
      for (ModFileScanData.ClassData data : classes.values()) {
        if (isExtension(data.clazz(), classes, memo)) {
          String name = data.clazz().getClassName();
          Class<?> extension;
          try {
            extension = Class.forName(name, false, TinkerUiTestScenarios.class.getClassLoader());
          } catch (ClassNotFoundException e) {
            problems.add("cannot load " + name);
            continue;
          }
          if (extension.isInterface() || java.lang.reflect.Modifier.isAbstract(extension.getModifiers()) || extension == ITEM_SENTINEL.getClass()) {
            continue;
          }
          found.add(name);
          if (!registered.contains(extension)) {
            problems.add(name + " implements a client extension but is registered for nothing");
          }
        }
      }
      found.sort(null);
      TConstruct.LOG.info("{}: {} client extension classes in the Tinkers mod file, all checked: {}", NAME, found.size(), found);
      if (found.isEmpty()) {
        problems.add("no client extension class found in the Tinkers mod file, the scan proves nothing");
      }
      for (Class<?> listener : List.of(ToolClientEvents.class, CommonsClientEvents.class)) {
        String problem = priorityProblem(listener);
        if (problem != null) {
          problems.add(problem);
        }
      }
      if (!sentinelsRegistered) {
        problems.add("the uitest sentinel listener did not run, the addon registration check proves nothing");
      } else {
        if (IClientItemExtensions.of(TinkerTools.dagger.get()) != ITEM_SENTINEL) {
          problems.add("the dagger lost the extension registered before ToolClientEvents (" + IClientItemExtensions.of(TinkerTools.dagger.get()) + ")");
        }
        if (IClientMobEffectExtensions.of(TinkerEffects.venom.get()) != EFFECT_SENTINEL) {
          problems.add("Venom lost the extension registered before CommonsClientEvents (" + IClientMobEffectExtensions.of(TinkerEffects.venom.get()) + ")");
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems));
      }
    }
  }

  /**
   * No menu, in front of a black wall: Repulsive ({@code show = false}) and Speed are active; the HUD effect row shows one icon (Speed) in the first
   * beneficial slot and nothing in the second. {@code TinkerEffect#initializeClient} returns its show flag from {@code isVisibleInGui}; unregistered,
   * the HUD shows both. Read from the frame the suite captured, in {@code close}.
   */
  private static class HiddenEffectsHudScenario implements UiTestScenario {
    private static final String NAME = "hidden_effects_hud";
    private static final IntPredicate BRIGHT = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 80;
    private final BlockPos pos = SITE.offset(420, 0, 0);
    private final List<Holder<MobEffect>> effects = List.of(TinkerModifiers.repulsiveEffect, MobEffects.SPEED);

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState();
        for (BlockPos block : BlockPos.betweenClosed(pos.offset(-3, -1, -2), pos.offset(3, 4, 1))) {
          level.setBlockAndUpdate(block, block.getZ() - pos.getZ() == -2 || block.getY() < pos.getY() ? black : air);
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
        player.connection.teleport(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
        player.removeAllEffects();
        // without particles: an effect particle drifting in front of the camera could cover the checked HUD slots
        for (Holder<MobEffect> effect : effects) {
          player.addEffect(new MobEffectInstance(effect, 6000, 0, false, false, true));
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      if (player.getActiveEffects().size() != effects.size() || !effects.stream().allMatch(player::hasEffect)) {
        throw new IllegalStateException(NAME + ": expected the effects " + effects.stream().map(Holder::getRegisteredName).toList() + " on the client, found " + player.getActiveEffects());
      }
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      // the frame the suite captured just before close() (RenderTargetCapture, no frame rendered in between)
      try (NativeImage image = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false)) {
        // Gui#renderEffects: beneficial icons right to left on the top row, 24x24 backgrounds every 25 pixels from x = width - 25, y = 1
        int first = countGuiRegion(image, guiWidth - 25, 1, guiWidth - 1, 25, guiWidth, guiHeight, NAME + ": first beneficial effect slot (Speed)", BRIGHT);
        int second = countGuiRegion(image, guiWidth - 50, 1, guiWidth - 26, 25, guiWidth, guiHeight, NAME + ": second beneficial effect slot (Repulsive, hidden)", BRIGHT);
        if (first < 100) {
          throw new IllegalStateException(NAME + ": control, the HUD shows no effect in the first slot (" + first + " bright pixels), the check proves nothing");
        }
        if (second >= 30) {
          throw new IllegalStateException(NAME + ": the HUD shows a second effect (" + second + " bright pixels): Repulsive must be hidden (TinkerEffect show/hide extension not registered?)");
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      // the server is resolved here, not in the task: after the last scenario of a run the suite leaves the world before the server runs the task
      MinecraftServer server = Objects.requireNonNull(ctx.mc().getSingleplayerServer(), "uitest: no integrated server");
      ctx.runOnServer(() -> server.getPlayerList().getPlayers().getFirst().removeAllEffects());
    }
  }

  /**
   * No menu: the potion fluid type has a registered client extension (Tinkers' potion tinted {@code ClientTextureFluidType}, not NeoForge's default),
   * with the fluid textures, and it tints a potion fluid stack by its {@code PotionContents}: a Swiftness stack gets the potion color, a water stack and
   * one with a custom color keep the texture tint or get the custom color. Unregistered (1.21.4 until the client extension fix) the type had the
   * default extension: no texture, no tint.
   */
  private static class PotionFluidTintScenario implements UiTestScenario {
    private static final String NAME = "potion_fluid_tint";

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public int prepareSettleTicks() {
      return 1;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 2;
    }

    @Override
    public void close(UiTestContext ctx) {
      List<String> problems = new ArrayList<>();
      IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(TinkerFluids.potion.getType());
      if (extensions == IClientFluidTypeExtensions.DEFAULT) {
        throw new IllegalStateException(NAME + ": the potion fluid type has NeoForge's default client extension (no texture, no tint): PotionFluidType#initializeClient is not registered");
      }
      if (extensions.getStillTexture() == null || extensions.getFlowingTexture() == null) {
        problems.add("no still or flowing texture (" + extensions.getStillTexture() + ", " + extensions.getFlowingTexture() + ")");
      }
      int texture = extensions.getTintColor();
      FluidStack swiftness = PotionFluidType.potionFluid(Potions.SWIFTNESS, 1000);
      int expected = new PotionContents(Potions.SWIFTNESS).getColor() | 0xFF000000;
      int swiftnessTint = extensions.getTintColor(swiftness);
      if (swiftnessTint != expected) {
        problems.add(String.format(Locale.ROOT, "a Swiftness stack is tinted #%08X, expected the potion color #%08X", swiftnessTint, expected));
      }
      int waterTint = extensions.getTintColor(PotionFluidType.potionFluid(Potions.WATER, 1000));
      if (waterTint != texture) {
        problems.add(String.format(Locale.ROOT, "a water stack is tinted #%08X, expected the texture tint #%08X", waterTint, texture));
      }
      FluidStack custom = new FluidStack(TinkerFluids.potion.get(), 1000);
      custom.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0x123456), List.of(), Optional.empty()));
      int customTint = extensions.getTintColor(custom);
      if (customTint != 0xFF123456) {
        problems.add(String.format(Locale.ROOT, "a custom colored stack is tinted #%08X, expected #FF123456", customTint));
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems));
      }
    }
  }

  /** Vanilla's third person arm pose for the stack in the hand ({@code PlayerRenderer#getArmPose(Player, ItemStack, InteractionHand)}, private) */
  private static ArmPose thirdPersonPose(Player player, ItemStack stack, InteractionHand hand) {
    try {
      Method method = PlayerRenderer.class.getDeclaredMethod("getArmPose", Player.class, ItemStack.class, InteractionHand.class);
      method.setAccessible(true);
      return (ArmPose) method.invoke(null, player, stack, hand);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("cannot call PlayerRenderer#getArmPose(Player, ItemStack, InteractionHand)", e);
    }
  }

  /**
   * Third person: NeoForge's {@code PlayerRenderer#getArmPose} asks the item extension before vanilla's use animation poses and keeps any non-null
   * pose, so the crossbow extension must return null unless loaded. In front of a black wall the player charges a Tinkers crossbow (use key held);
   * checks the arm poses vanilla resolves: {@code CROSSBOW_CHARGE} while charging, {@code CROSSBOW_HOLD} for a loaded crossbow (only the extension
   * gives it, a Tinkers crossbow is not vanilla's) and {@code ITEM} for an unloaded one in the hand not in use.
   */
  private static class CrossbowChargePoseScenario extends ToolUseScenario {
    CrossbowChargePoseScenario() {
      super("crossbow_charge_pose", SITE.offset(440, 0, 0));
    }

    @Override
    protected ItemStack createStack() {
      return tool(TinkerTools.crossbow.get(), MaterialIds.wood, MaterialIds.wood, MaterialIds.string);
    }

    @Override
    protected void addItems(Inventory inventory) {
      inventory.setItem(3, new ItemStack(Items.ARROW, 64));
    }

    @Override
    public void close(UiTestContext ctx) {
      List<String> problems = useProblems(ctx, TinkerTools.crossbow.get(), ItemUseAnimation.CROSSBOW);
      LocalPlayer player = ctx.player();
      ItemStack crossbow = player.getMainHandItem();
      ArmPose charging = thirdPersonPose(player, crossbow, InteractionHand.MAIN_HAND);
      if (charging != ArmPose.CROSSBOW_CHARGE) {
        problems.add("third person pose while charging " + charging + ", expected CROSSBOW_CHARGE");
      }
      // a loaded copy and an unloaded copy, not in use (the off hand is not the used hand)
      ToolStack loadedTool = ToolStack.copyFrom(crossbow);
      CompoundTag ammo = new CompoundTag();
      ammo.putString("id", "minecraft:arrow");
      ammo.putInt("count", 1);
      loadedTool.getPersistentData().put(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO, ammo);
      ArmPose loaded = thirdPersonPose(player, loadedTool.createStack(), InteractionHand.OFF_HAND);
      if (loaded != ArmPose.CROSSBOW_HOLD) {
        problems.add("third person pose of a loaded crossbow " + loaded + ", expected CROSSBOW_HOLD (crossbow client extension not registered?)");
      }
      ArmPose unloaded = thirdPersonPose(player, crossbow.copy(), InteractionHand.OFF_HAND);
      if (unloaded != ArmPose.ITEM) {
        problems.add("third person pose of an unloaded crossbow not in use " + unloaded + ", expected ITEM");
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }
  }

  /**
   * In front of a black wall the player zooms with a pickaxe with the zoom modifier (use key held: {@code SPYGLASS}). Tinkers' item client extension
   * handles the zoom with no arm transform at all, as upstream did: its {@code applyForgeHandTransform} returns true and leaves the pose untouched.
   * Vanilla's first person switch on this line has no {@code SPYGLASS} case either (no arm transform), so this guards the extension's upstream
   * parity, not a visible difference: returning false would draw the same.
   */
  private static class ZoomUsePoseScenario extends ToolUseScenario {
    ZoomUsePoseScenario() {
      super("zoom_use_pose", SITE.offset(460, 0, 0));
    }

    @Override
    protected ItemStack createStack() {
      ToolStack pickaxe = ToolStack.createTool(TinkerTools.pickaxe.get(), TinkerTools.pickaxe.get().getToolDefinition(),
                                               MaterialNBT.of(MaterialVariant.of(MaterialIds.iron, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.wood, "")));
      pickaxe.addModifier(ModifierIds.zoom, 1);
      return pickaxe.createStack();
    }

    @Override
    public void close(UiTestContext ctx) {
      List<String> problems = useProblems(ctx, TinkerTools.pickaxe.get(), ItemUseAnimation.SPYGLASS);
      LocalPlayer player = ctx.player();
      ItemStack stack = player.getMainHandItem();
      IClientItemExtensions extensions = IClientItemExtensions.of(stack);
      if (!(extensions instanceof ModifiableItemClientExtension)) {
        problems.add("the pickaxe has no Tinkers item client extension (" + extensions + ")");
      } else {
        PoseStack pose = new PoseStack();
        boolean handled = extensions.applyForgeHandTransform(pose, player, player.getMainArm(), stack, 0, 0, 0);
        if (!handled) {
          problems.add("the extension leaves the zoom to vanilla (applyForgeHandTransform returned false), upstream handled it with no arm transform");
        } else if (!pose.last().pose().equals(new Matrix4f())) {
          problems.add("the extension applied an arm transform while zooming: " + pose.last().pose());
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }
  }


  /* Effect icons */

  /** Tinkers mob effect icon sprites */
  private static final ResourceLocation CARRY_2 = TConstruct.getResource("textures/gui/sprites/mob_effect/carry_2.png");
  private static final ResourceLocation HELMET_CHARGING = TConstruct.getResource("textures/gui/sprites/mob_effect/helmet_charging.png");
  private static final ResourceLocation HELMET_CHARGING_BAR = TConstruct.getResource("textures/gui/sprites/mob_effect/helmet_charging_bar.png");
  /** Draw time stored on the helmet, and the charging effect duration: the bar covers (220 - duration) * 18 / 200 rows, 5 to 11 while this runs */
  private static final int DRAWTIME = 200, CHARGING_DURATION = 160;
  /** Allowed difference per channel between a sprite texel and the frame */
  private static final int TEXEL_TOLERANCE = 12;

  /**
   * Gives the player the carry effect at level 2 (amplifier 1, the {@code carry_2} icon) and the helmet charging effect, with a plate helmet whose draw
   * time makes the charging effect draw its bar. No particles: one drifting in front of the camera could cover a checked pixel.
   */
  private static void applyEffectIcons(UiTestContext ctx) {
    ctx.runOnServer(() -> {
      ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
      player.removeAllEffects();
      player.addEffect(new MobEffectInstance(TinkerGadgets.carryEffect, 6000, 1, false, false, true));
      ModifiableArmorItem item = TinkerTools.plateArmor.get(ArmorType.HELMET);
      ToolStack helmet = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(MaterialVariant.of(MaterialIds.iron, ""), MaterialVariant.of(MaterialIds.iron, "")));
      helmet.getPersistentData().putInt(GeneralInteractionModifierHook.KEY_DRAWTIME, DRAWTIME);
      player.setItemSlot(EquipmentSlot.HEAD, helmet.createStack());
      // as HelmetChargingEffect#startUsingHelmet adds it
      player.addEffect(new MobEffectInstance(TinkerModifiers.helmetCharging, CHARGING_DURATION, 0, true, false, true));
    });
  }

  /**
   * Removes the effects and the helmet. The server is resolved here, not in the task: after the last scenario of a run the suite leaves the world
   * before the server runs the task, and {@code Minecraft#getSingleplayerServer} is null by then.
   */
  private static void removeEffectIcons(UiTestContext ctx) {
    MinecraftServer server = Objects.requireNonNull(ctx.mc().getSingleplayerServer(), "uitest: no integrated server");
    ctx.runOnServer(() -> {
      for (ServerPlayer player : server.getPlayerList().getPlayers()) {
        player.removeAllEffects();
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
      }
    });
  }

  /** Checks the client has exactly the carry and helmet charging effects */
  private static MobEffectInstance assertEffectIcons(UiTestContext ctx, String name) {
    LocalPlayer player = ctx.player();
    MobEffectInstance carry = player.getEffect(TinkerGadgets.carryEffect), charging = player.getEffect(TinkerModifiers.helmetCharging);
    if (player.getActiveEffects().size() != 2 || carry == null || carry.getAmplifier() != 1 || charging == null) {
      throw new IllegalStateException(name + ": expected carry (amplifier 1) and helmet charging on the client, found " + player.getActiveEffects());
    }
    return charging;
  }

  /** Reads a sprite texture from the resource manager */
  private static NativeImage readSprite(UiTestContext ctx, ResourceLocation texture) {
    Resource resource = ctx.mc().getResourceManager().getResource(texture).orElseThrow(() -> new IllegalStateException("uitest: missing texture " + texture));
    try (InputStream stream = resource.open()) {
      return NativeImage.read(stream);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Compares the opaque texels of the sprite rows [{@code fromRow}, {@code toRow}) with the frame where an 18x18 icon at the GUI position draws them,
   * adding a problem when fewer than 90 % match. The icons draw untinted (white), so an opaque texel shows as itself.
   */
  private static void checkIcon(UiTestContext ctx, NativeImage frame, NativeImage sprite, int guiX, int guiY, int fromRow, int toRow, String description, List<String> problems) {
    double scale = (double) frame.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
    int texelSize = 18 / sprite.getWidth();
    int compared = 0, matching = 0;
    List<String> mismatches = new ArrayList<>();
    for (int y = fromRow; y < toRow; y++) {
      for (int x = 0; x < sprite.getWidth(); x++) {
        int texel = sprite.getPixel(x, y);
        if (ARGB.alpha(texel) != 255) {
          continue;
        }
        int pixel = frame.getPixel((int) ((guiX + (x + 0.5) * texelSize) * scale), (int) ((guiY + (y + 0.5) * texelSize) * scale));
        compared++;
        if (Math.abs(ARGB.red(pixel) - ARGB.red(texel)) <= TEXEL_TOLERANCE && Math.abs(ARGB.green(pixel) - ARGB.green(texel)) <= TEXEL_TOLERANCE
            && Math.abs(ARGB.blue(pixel) - ARGB.blue(texel)) <= TEXEL_TOLERANCE) {
          matching++;
        } else if (mismatches.size() < 4) {
          mismatches.add(String.format(Locale.ROOT, "(%d,%d) #%06X vs #%06X", x, y, texel & 0xFFFFFF, pixel & 0xFFFFFF));
        }
      }
    }
    String stats = String.format(Locale.ROOT, "%d of %d opaque texels of rows %d-%d match at GUI %d,%d (scale %.2f)%s", matching, compared, fromRow, toRow - 1, guiX, guiY, scale,
                                 mismatches.isEmpty() ? "" : ", e.g. texel vs frame " + mismatches);
    TConstruct.LOG.info("{}: {}", description, stats);
    if (compared == 0 || matching * 10 < compared * 9) {
      problems.add(description + " is not drawn: " + stats);
    }
  }

  /**
   * No menu: the HUD effect icons, drawn by Tinkers' {@code IClientMobEffectExtensions#renderGuiIcon} (the HUD passes the slot position, the icon
   * goes 3 pixels in, as vanilla's own icon): the carry effect picks its icon by level ({@code carry_2}, vanilla's fallback would draw
   * {@code carry}), the helmet charging effect draws its icon and, while the helmet charges, the bar over its lower rows. Each icon is compared texel
   * by texel with its sprite where the HUD lays it out (same order and positions as {@code Gui#renderEffects}), in the frame the suite captured.
   */
  private static class EffectIconsHudScenario implements UiTestScenario {
    private static final String NAME = "effect_icons_hud";

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      applyEffectIcons(ctx);
    }

    @Override
    public int prepareSettleTicks() {
      return 10;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      MobEffectInstance charging = assertEffectIcons(ctx, NAME);
      // Gui#renderEffects: right to left in reverse natural order, beneficial effects on the top row, the others (both of these are neutral) below
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth();
      int beneficial = 0, other = 0;
      int[] carryPos = null, chargingPos = null;
      for (MobEffectInstance instance : Ordering.natural().reverse().sortedCopy(ctx.player().getActiveEffects())) {
        Holder<MobEffect> effect = instance.getEffect();
        int x = guiWidth, y = 1;
        if (effect.value().isBeneficial()) {
          x -= 25 * ++beneficial;
        } else {
          x -= 25 * ++other;
          y += 26;
        }
        if (effect.is(TinkerGadgets.carryEffect.getKey())) {
          carryPos = new int[] {x + 3, y + 3};
        } else if (effect.is(TinkerModifiers.helmetCharging.getKey())) {
          chargingPos = new int[] {x + 3, y + 3};
        }
      }
      // the frame the suite captured just before close() (RenderTargetCapture, no frame rendered in between)
      try (NativeImage frame = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false);
           NativeImage carry = readSprite(ctx, CARRY_2);
           NativeImage chargingIcon = readSprite(ctx, HELMET_CHARGING);
           NativeImage bar = readSprite(ctx, HELMET_CHARGING_BAR)) {
        List<String> problems = new ArrayList<>();
        checkIcon(ctx, frame, carry, carryPos[0], carryPos[1], 0, 18, NAME + ": carry level 2 icon", problems);
        // the bar covers 5 to 11 of the 18 rows from the bottom while the effect runs down: top rows show the icon, bottom rows the bar
        checkIcon(ctx, frame, chargingIcon, chargingPos[0], chargingPos[1], 0, 6, NAME + ": helmet charging icon above the bar", problems);
        checkIcon(ctx, frame, bar, chargingPos[0], chargingPos[1], 14, 18, NAME + ": helmet charging bar (duration " + charging.getDuration() + ")", problems);
        if (!problems.isEmpty()) {
          throw new IllegalStateException(String.join("; ", problems));
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      removeEffectIcons(ctx);
    }
  }

  /**
   * The survival inventory in front of a black wall, with the carry (amplifier 1) and helmet charging effects: NeoForge filters the effect list with
   * {@code isVisibleInInventory}, false for helmet charging, so the list has one entry, carry, whose icon Tinkers'
   * {@code IClientMobEffectExtensions#renderInventoryIcon} draws ({@code carry_2}, compared texel by texel at {@code EffectsInInventory}'s first
   * entry), and no second entry (its left edge stays dark).
   */
  private static class EffectIconsInventoryScenario implements UiTestScenario {
    private static final String NAME = "effect_icons_inventory";
    private static final IntPredicate BRIGHT = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 80;
    private final BlockPos pos = SITE.offset(430, 0, 0);
    /** Game mode before the scenario, restored in cleanup */
    @Nullable
    private GameType previousMode;

    @Override
    public ResourceLocation id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      previousMode = Objects.requireNonNull(ctx.mc().gameMode, "uitest: no game mode").getPlayerMode();
      // survival: in creative the inventory screen is replaced by the creative tabs
      ctx.sendCommand("gamemode survival");
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState();
        for (BlockPos block : BlockPos.betweenClosed(pos.offset(-3, -1, -2), pos.offset(3, 4, 1))) {
          level.setBlockAndUpdate(block, block.getZ() - pos.getZ() == -2 || block.getY() < pos.getY() ? black : air);
        }
        level.getServer().getPlayerList().getPlayers().getFirst().connection.teleport(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
      });
      applyEffectIcons(ctx);
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.mc().setScreen(new InventoryScreen(ctx.player()));
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.mc().screen instanceof InventoryScreen screen)) {
        throw new IllegalStateException(NAME + ": the inventory closed before the capture, found " + ctx.mc().screen);
      }
      assertEffectIcons(ctx, NAME);
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      // EffectsInInventory: entries 32 pixels high every 33 pixels from the top of the inventory, starting right of it; the icon 7 pixels into the
      // entry (small entries: the screen leaves too little room right of the inventory for the large ones)
      int x0 = screen.leftPos + screen.imageWidth + 2;
      // the frame the suite captured just before close() (RenderTargetCapture, no frame rendered in between)
      try (NativeImage frame = RenderTargetCapture.capture(ctx.mc().getMainRenderTarget(), false); NativeImage carry = readSprite(ctx, CARRY_2)) {
        List<String> problems = new ArrayList<>();
        checkIcon(ctx, frame, carry, x0 + 7, screen.topPos + 7, 0, 18, NAME + ": carry level 2 icon in the first inventory entry", problems);
        // the left 10 pixels of an entry: its rim and background, left of the icon
        int first = countGuiRegion(frame, x0, screen.topPos, x0 + 10, screen.topPos + 32, guiWidth, guiHeight, NAME + ": left of the first effect entry (carry)", BRIGHT);
        int second = countGuiRegion(frame, x0, screen.topPos + 33, x0 + 10, screen.topPos + 65, guiWidth, guiHeight, NAME + ": left of the second effect entry (helmet charging, hidden)", BRIGHT);
        if (first < 100) {
          problems.add(NAME + ": control, the inventory lists no effect (" + first + " bright pixels left of the first entry)");
        } else if (second >= 30) {
          problems.add(NAME + ": the inventory lists a second effect (" + second + " bright pixels): helmet charging must be hidden (isVisibleInInventory of its extension, not registered?)");
        }
        if (!problems.isEmpty()) {
          throw new IllegalStateException(String.join("; ", problems));
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.mc().setScreen(null);
      removeEffectIcons(ctx);
      ctx.sendCommand("gamemode " + (previousMode == null ? GameType.CREATIVE : previousMode).getName());
    }
  }
}
