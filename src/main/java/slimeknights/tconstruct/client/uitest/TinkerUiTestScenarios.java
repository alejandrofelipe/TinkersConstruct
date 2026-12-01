package slimeknights.tconstruct.client.uitest;

import com.mojang.blaze3d.platform.NativeImage;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.FastColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.lwjgl.glfw.GLFW;
import slimeknights.mantle.client.screen.MultiModuleScreen;
import slimeknights.mantle.client.screen.book.BookScreen;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.mantle.client.uitest.UiTestScenarios;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.gametest.SmelteryRigs;
import slimeknights.tconstruct.library.recipe.FluidValues;
import slimeknights.tconstruct.plugin.jei.JEIPlugin;
import slimeknights.tconstruct.plugin.jei.TConstructJEIConstants;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.client.screen.HeatingStructureScreen;
import slimeknights.tconstruct.smeltery.client.screen.IScreenWithFluidTank;
import slimeknights.tconstruct.smeltery.client.screen.MelterScreen;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.CraftingStationBlockEntity;
import slimeknights.tconstruct.tables.client.inventory.TinkerStationScreen;
import slimeknights.tconstruct.tables.client.inventory.ToolTableScreen;
import slimeknights.tconstruct.tables.menu.CraftingStationContainerMenu;
import slimeknights.tconstruct.tools.TinkerModifiers;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Registers TConstruct's automated GUI screenshot scenarios (active only with -Dmantle.uitest=true). */
// EventBusSubscriber.bus() is deprecated-for-removal in NeoForge; bus = Bus.MOD is explicit and correct here
// (clientSetup handles the mod-bus FMLClientSetupEvent). Suppressed rather than dropped, since inference behavior
// in 21.1.234 is unconfirmed and a wrong bus would silently stop the uitest scenarios from registering.
@SuppressWarnings("removal")
@EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT, bus = Bus.MOD)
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
    UiTestScenarios.register(new JeiCategoryScenario());
    UiTestScenarios.register(new JeiItemListCleanupScenario());
    UiTestScenarios.register(new BookInteriorScenario());
    UiTestScenarios.register(new StationReflowScenario());
    UiTestScenarios.register(new StationCollapsedScenario());
    UiTestScenarios.register(new StationCollapsedOverlayScenario());
    UiTestScenarios.register(new ExtraHeartsScenario());
    UiTestScenarios.register(new ExtraHeartsCreativeScenario());
    UiTestScenarios.register(new BookEscapeLayerScenario());
    UiTestScenarios.register(new JeiTankClickableScenario());
    UiTestScenarios.register(new JeiSmelteryTankScenario());
    UiTestScenarios.register(new JeiSmelterySlotScenario());
    UiTestScenarios.register(new JeiCraftingStationSlotScenario());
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
      InteractionResultHolder<ItemStack> result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND)
        .getItem().use(ctx.mc().level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result.getResult() == InteractionResult.PASS) {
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
      InteractionResultHolder<ItemStack> result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND)
        .getItem().use(ctx.mc().level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result.getResult() == InteractionResult.PASS) {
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

  /** Opens the JEI recipes GUI on the Tinkers melting category and captures it. */
  private static class JeiCategoryScenario implements UiTestScenario {
    @Override
    public ResourceLocation id() {
      return TConstruct.getResource("jei_melting_category");
    }

    @Override
    public void prepare(UiTestContext ctx) { /* nothing to build; JEI's async indexing captures the runtime long before this 7th scenario */ }

    @Override
    public void open(UiTestContext ctx) {
      IJeiRuntime runtime = JEIPlugin.runtime;
      if (runtime == null) {
        throw new IllegalStateException("JEI runtime not captured - onRuntimeAvailable never fired");
      }
      runtime.getRecipesGui().showTypes(List.of(TConstructJEIConstants.MELTING));
    }

    @Override
    public int settleTicks() {
      return 40; // recipe layouts/item renders settle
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
    /** Retained so the poller can remove itself once it fires (and as a close() safety net). */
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
      NeoForge.EVENT_BUS.unregister(this.overlayPoller); // safety net if the screen never resolved and it never fired
      if (!(ctx.mc().screen instanceof TinkerStationScreen station)) {
        throw new IllegalStateException("station_collapsed_overlay expected TinkerStationScreen at capture, found " + ctx.mc().screen);
      }
      // fail loudly if the overlay never opened - otherwise a collapsed-but-no-overlay PNG would still pass the run
      if (station.getOpenOverlay() != ToolTableScreen.OverlayPanel.TOOL_INFO) {
        throw new IllegalStateException("station_collapsed_overlay expected TOOL_INFO overlay open at capture, found " + station.getOpenOverlay());
      }
      ctx.mc().setScreen(null);
      ctx.mc().execute(() -> ctx.mc().getWindow().setWindowed(restoreW, restoreH));
    }
  }

  /**
   * No menu: boosts the player past 20 HP and captures the in-world HUD to verify Mantle's custom extra-heart renderer. In survival, as the
   * health row only draws there; asserts the orange extra hearts in the health row, the positive control for {@code extra_hearts_creative}.
   */
  private static class ExtraHeartsScenario implements UiTestScenario {
    private final BlockPos pos = SITE.offset(60, 0, 0);
    /** Game mode before the scenario, restored on close */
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
      try {
        int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
        int left = guiWidth / 2 - 91;
        try (NativeImage image = Screenshot.takeScreenshot(ctx.mc().getMainRenderTarget())) {
          int orange = countGuiRegion(image, left, guiHeight - 39, left + 80, guiHeight - 30, guiWidth, guiHeight, "extra_hearts: orange hearts in the health row",
                                      hued(10, 45, 0.5f, 150));
          if (orange < 150) {
            throw new IllegalStateException("extra_hearts: only " + orange + " orange heart pixels in the health row, Mantle's extra hearts are not drawn");
          }
        }
      } finally {
        restoreMode(ctx);
      }
    }

    /** Restores the game mode the player had before the scenario */
    protected void restoreMode(UiTestContext ctx) {
      ctx.sendCommand("gamemode " + previousMode.getName());
    }
  }

  /**
   * Mantle's extra hearts must not draw in creative mode, where vanilla draws no health row: from the 1.21.1 port to the post-M8 patch they did
   * (NeoForge posts {@code RenderGuiLayerEvent.Pre} before the flattened health layer checks {@code canHurtPlayer}; upstream checked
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
      try {
        if (ctx.mc().options.hideGui) {
          throw new IllegalStateException("extra_hearts_creative: control, the HUD is hidden, an empty health row proves nothing");
        }
        int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
        int left = guiWidth / 2 - 91;
        IntPredicate bright = color -> Math.max(FastColor.ABGR32.red(color), Math.max(FastColor.ABGR32.green(color), FastColor.ABGR32.blue(color))) >= 80;
        try (NativeImage image = Screenshot.takeScreenshot(ctx.mc().getMainRenderTarget())) {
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
      } finally {
        restoreMode(ctx);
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
      InteractionResultHolder<ItemStack> result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND).getItem().use(mc.level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result.getResult() == InteractionResult.PASS || !(mc.screen instanceof BookScreen book)) {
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

  /** The melter fuel gauge on a lava fuel tank: {@code GuiContainerTankHandler} over a plain container screen (GUI left/top offset) */
  private static class JeiTankClickableScenario extends JeiClickableScenario {
    private final BlockPos pos = SITE.offset(80, 1, 0);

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
      super("jei_smeltery_tank_clickable", SITE.offset(86, 0, 0));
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
      super("jei_smeltery_slot", SITE.offset(92, 0, 0));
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
    private final BlockPos pos = SITE.offset(98, 0, 0);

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

  /* Pixel asserts on a captured frame (pixels from NativeImage#getPixelRGBA are ABGR) */

  /**
   * Pixels of a hue range that are bright and saturated enough, so grey and dark pixels fail.
   * @param minHue         Minimum hue in degrees
   * @param maxHue         Maximum hue in degrees
   * @param minSaturation  Minimum saturation, {@code (max - min) / max}
   * @param minBrightness  Minimum value of the brightest channel
   */
  private static IntPredicate hued(float minHue, float maxHue, float minSaturation, int minBrightness) {
    return color -> {
      int r = FastColor.ABGR32.red(color), g = FastColor.ABGR32.green(color), b = FastColor.ABGR32.blue(color);
      int max = Math.max(r, Math.max(g, b));
      int min = Math.min(r, Math.min(g, b));
      if (max < minBrightness || max - min < minSaturation * max) {
        return false;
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
      if (hue < 0) {
        hue += 360;
      }
      return hue >= minHue && hue <= maxHue;
    };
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
        int color = image.getPixelRGBA(x, y);
        red += FastColor.ABGR32.red(color);
        green += FastColor.ABGR32.green(color);
        blue += FastColor.ABGR32.blue(color);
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
}
