package slimeknights.tconstruct.client.uitest;

import com.mojang.blaze3d.platform.NativeImage;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import slimeknights.mantle.block.entity.IRetexturedBlockEntity;
import slimeknights.mantle.client.render.RenderTargetCapture;
import slimeknights.mantle.client.screen.book.BookScreen;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.mantle.client.uitest.UiTestScenarios;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.gametest.SmelteryRigs;
import slimeknights.tconstruct.plugin.jei.JEIPlugin;
import slimeknights.tconstruct.plugin.jei.TConstructJEIConstants;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.client.inventory.TinkerStationScreen;
import slimeknights.tconstruct.tables.client.inventory.ToolTableScreen;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.world.TinkerHeadType;
import slimeknights.tconstruct.world.TinkerWorld;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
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
    UiTestScenarios.register(new DynamicBlockModelsScenario());
    UiTestScenarios.register(new HeadItemsScenario());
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
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      LocalPlayer player = Objects.requireNonNull(ctx.mc().player);
      player.getInventory().setSelectedSlot(0); // hotbar.0 -> the blaze head is held
      ctx.mc().setScreen(new InventoryScreen(player));
    }

    @Override
    public void close(UiTestContext ctx) {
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
    /** Game mode before the scenario, restored in close */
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
      // this line's uitest API has no cleanup hook: the game mode is restored here, also when the check fails
      try {
        check(ctx);
      } finally {
        ctx.sendCommand("gamemode " + previousMode.getName());
      }
    }

    /** Checks the frame the suite just captured */
    protected void check(UiTestContext ctx) {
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
    protected void check(UiTestContext ctx) {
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
}
