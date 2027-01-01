package slimeknights.tconstruct.client.uitest;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import slimeknights.mantle.client.screen.book.BookScreen;
import slimeknights.mantle.client.screen.book.element.SelectionElement;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.gametest.SmelteryRigs;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.MelterBlockEntity;
import slimeknights.tconstruct.smeltery.client.screen.HeatingStructureScreen;
import slimeknights.tconstruct.smeltery.client.screen.IScreenWithFluidTank;
import slimeknights.tconstruct.smeltery.client.screen.MelterScreen;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.client.inventory.CraftingStationScreen;
import slimeknights.tconstruct.tables.client.inventory.TinkerStationScreen;
import slimeknights.tconstruct.tables.client.inventory.widget.SlotButtonItem;
import slimeknights.tconstruct.tables.client.inventory.widget.TinkerTabsWidget;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static slimeknights.mantle.client.uitest.UiTestTags.BOOK;
import static slimeknights.mantle.client.uitest.UiTestTags.FLUID;
import static slimeknights.mantle.client.uitest.UiTestTags.GUI;

/**
 * Left and right clicks on everything our screens handle themselves. The button numbers are the window library's ({@link InputConstants}'
 * {@code MOUSE_BUTTON_} constants: 1, 2, 3 in SDL, they were 0, 2, 1 in GLFW), so a literal in a screen compiles and ignores the click or takes
 * left for right. Each scenario is a list of clicks, each one waiting for the effect of the one before.
 */
final class MouseClickScenarios {
  private MouseClickScenarios() {}

  /** Same build site as {@link TinkerUiTestScenarios} */
  private static final BlockPos SITE = new BlockPos(100, -60, 100);
  /** Inventory slot of the item the scenarios pick up */
  private static final int ITEM_SLOT = 9;

  static void register(Consumer<UiTestScenario> register) {
    register.accept(new SmelteryClicks());
    register.accept(new MelterClicks());
    register.accept(new StationClicks());
    register.accept(new BookClicks());
  }

  /** Runs {@link #step} once per client tick until it finished every step */
  private static abstract class ClickScenario implements UiTestScenario {
    protected final String name;
    private final Set<String> tags;
    private final int steps;
    private final Consumer<ClientTickEvent.Post> poller = this::onTick;
    private int step = 0;

    ClickScenario(String name, int steps, Set<String> tags) {
      this.name = name;
      this.steps = steps;
      this.tags = tags;
    }

    /** Does the click of the step if the effect of the step before is there. The last step is only that check. Returns true when done */
    protected abstract boolean step(int step, Screen screen);

    /** Opens the screen */
    protected abstract void openScreen(UiTestContext ctx);

    private void onTick(ClientTickEvent.Post event) {
      Screen screen = UiTestContext.current().screen();
      if (screen != null && step < steps && step(step, screen)) {
        step++;
      }
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource(name);
    }

    @Override
    public Set<String> tags() {
      return tags;
    }

    @Override
    public void open(UiTestContext ctx) {
      step = 0;
      openScreen(ctx);
      NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, poller);
    }

    @Override
    public int settleTicks() {
      return 40; // a round trip per step
    }

    @Override
    public void close(UiTestContext ctx) {
      if (step != steps) {
        throw new IllegalStateException(name + " stopped at step " + step + " of " + steps + ": no effect of the click before it, screen " + ctx.screen());
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(poller);
      ctx.parkMouse();
      ctx.setScreen(null);
      ctx.clearInventory();
    }
  }

  private static void press(Screen screen, double x, double y, int button) {
    screen.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)), false);
  }

  private static void click(Screen screen, double x, double y, int button) {
    press(screen, x, y, button);
    screen.mouseReleased(new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)));
  }

  /** Picks up the item of {@link #ITEM_SLOT} with a left click, once it is synced */
  private static boolean pickUp(AbstractContainerScreen<?> screen, Item item) {
    for (Slot slot : screen.getMenu().slots) {
      if (slot.container instanceof Inventory && slot.getContainerSlot() == ITEM_SLOT && slot.getItem().is(item)) {
        click(screen, screen.getLeftPos() + slot.x + 8, screen.getTopPos() + slot.y + 8, InputConstants.MOUSE_BUTTON_LEFT);
        return true;
      }
    }
    return false;
  }

  private static void setItem(ServerLevel level, Item item) {
    Inventory inventory = level.getServer().getPlayerList().getPlayers().getFirst().getInventory();
    inventory.clearContent();
    inventory.setItem(ITEM_SLOT, new ItemStack(item));
  }

  private static boolean isCarrying(AbstractContainerMenu menu, Item item) {
    return menu.getCarried().is(item);
  }

  /** Clicks the fluid in the tank of the screen, false if it is not shown yet */
  private static boolean clickFluid(AbstractContainerScreen<?> screen, Fluid fluid, int button) {
    IScreenWithFluidTank tanks = (IScreenWithFluidTank) screen;
    for (int y = screen.getTopPos(); y < screen.getTopPos() + screen.getImageHeight(); y++) {
      for (int x = screen.getLeftPos(); x < screen.getLeftPos() + screen.getImageWidth(); x++) {
        IScreenWithFluidTank.FluidLocation location = tanks.getFluidUnderMouse(x, y);
        if (location != null && location.fluid().is(fluid)) {
          click(screen, x + 0.5, y + 0.5, button);
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Smeltery: a left click on the bucket button changes its mode, a left click on the upper fluid with an empty cursor moves it to the bottom,
   * a right click on a fluid with a filled bucket on the cursor pours it in.
   */
  private static class SmelteryClicks extends ClickScenario {
    private final BlockPos origin = SITE.offset(760, 0, 0);
    /** volatile: written on the server thread in prepare, read on the client thread in open */
    private volatile BlockPos controller;

    SmelteryClicks() {
      super("smeltery_clicks", 5, Set.of(GUI, FLUID));
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (origin.getX() + 1) + " " + origin.getY() + " " + (origin.getZ() + 5));
      ctx.runOnServer(() -> {
        controller = SmelteryRigs.buildSmeltery(ctx.serverLevel(), origin);
        setItem(ctx.serverLevel(), TinkerFluids.moltenIron.asItem());
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // structure formation
    }

    @Override
    protected void openScreen(UiTestContext ctx) {
      ctx.runOnServer(() -> {
        if (!(ctx.serverLevel().getBlockEntity(controller) instanceof HeatingStructureBlockEntity smeltery)) {
          throw new IllegalStateException("Expected smeltery controller at " + controller + ", found " + ctx.serverLevel().getBlockEntity(controller));
        }
        try (Transaction tx = Transaction.openRoot()) {
          for (Fluid fluid : List.of(TinkerFluids.moltenIron.get(), TinkerFluids.moltenCopper.get())) {
            int filled = smeltery.getFluidCapability().insert(FluidResource.of(new FluidStack(fluid, 250)), 250, tx);
            if (filled != 250) {
              throw new IllegalStateException(name + ": smeltery accepted only " + filled + "mb of " + fluid);
            }
          }
          tx.commit();
        }
      });
      ctx.useBlock(controller);
    }

    private static List<FluidStack> fluids(HeatingStructureScreen screen) {
      HeatingStructureBlockEntity smeltery = screen.getMenu().getTile();
      return smeltery == null ? List.of() : smeltery.getTank().getFluids();
    }

    @Override
    protected boolean step(int step, Screen current) {
      if (!(current instanceof HeatingStructureScreen screen)) {
        return false;
      }
      Fluid iron = TinkerFluids.moltenIron.get();
      Fluid copper = TinkerFluids.moltenCopper.get();
      List<FluidStack> fluids = fluids(screen);
      return switch (step) {
        case 0 -> {
          if (fluids.size() != 2 || !fluids.getFirst().is(iron)) {
            yield false;
          }
          var before = screen.getMenu().getTransferDirection();
          click(screen, screen.getLeftPos() + 133, screen.getTopPos() + 78, InputConstants.MOUSE_BUTTON_LEFT);
          yield screen.getMenu().getTransferDirection() != before;
        }
        case 1 -> clickFluid(screen, copper, InputConstants.MOUSE_BUTTON_LEFT);
        // the order only changes with an empty cursor, so pick up the bucket after it
        case 2 -> fluids.getFirst().is(copper) && pickUp(screen, TinkerFluids.moltenIron.asItem());
        case 3 -> isCarrying(screen.getMenu(), TinkerFluids.moltenIron.asItem()) && clickFluid(screen, copper, InputConstants.MOUSE_BUTTON_RIGHT);
        default -> isCarrying(screen.getMenu(), Items.BUCKET) && fluids.stream().anyMatch(fluid -> fluid.is(iron) && fluid.getAmount() == 1250);
      };
    }
  }

  /** Melter: a left click on the tank fills the bucket on the cursor, a right click pours it back */
  private static class MelterClicks extends ClickScenario {
    private final BlockPos pos = SITE.offset(780, 1, 0);

    MelterClicks() {
      super("melter_clicks", 4, Set.of(GUI, FLUID));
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
        if (!(level.getBlockEntity(pos) instanceof MelterBlockEntity melter)) {
          throw new IllegalStateException("Expected melter at " + pos + ", found " + level.getBlockEntity(pos));
        }
        melter.getTank().setFluid(new FluidStack(TinkerFluids.moltenIron.get(), 1500));
        setItem(level, Items.BUCKET);
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    protected void openScreen(UiTestContext ctx) {
      ctx.useBlock(pos);
    }

    @Override
    protected boolean step(int step, Screen current) {
      if (!(current instanceof MelterScreen screen)) {
        return false;
      }
      Fluid iron = TinkerFluids.moltenIron.get();
      return switch (step) {
        case 0 -> pickUp(screen, Items.BUCKET);
        case 1 -> isCarrying(screen.getMenu(), Items.BUCKET) && clickFluid(screen, iron, InputConstants.MOUSE_BUTTON_LEFT);
        case 2 -> isCarrying(screen.getMenu(), TinkerFluids.moltenIron.asItem()) && clickFluid(screen, iron, InputConstants.MOUSE_BUTTON_RIGHT);
        default -> isCarrying(screen.getMenu(), Items.BUCKET);
      };
    }
  }

  /** Tinker station: a left click on a tool button selects its layout, a left click on the tab of the crafting station next to it opens that one */
  private static class StationClicks extends ClickScenario {
    private final BlockPos pos = SITE.offset(790, 0, 0);
    StationClicks() {
      super("station_clicks", 3, Set.of(GUI, TinkerUiTestScenarios.STATION));
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("tp @s " + (pos.getX() - 2) + " " + pos.getY() + " " + pos.getZ());
      ctx.runOnServer(() -> {
        ctx.serverLevel().setBlockAndUpdate(pos, TinkerTables.tinkerStation.get().defaultBlockState());
        ctx.serverLevel().setBlockAndUpdate(pos.south(), TinkerTables.craftingStation.get().defaultBlockState());
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    protected void openScreen(UiTestContext ctx) {
      ctx.useBlock(pos);
    }

    @Override
    protected boolean step(int step, Screen screen) {
      if (step == 2) {
        return screen instanceof CraftingStationScreen;
      }
      if (!(screen instanceof TinkerStationScreen station)) {
        return false;
      }
      if (step == 0) {
        Rect2i area = station.getModuleAreas().getLast(); // the tool buttons, the second one is the first tool
        click(screen, area.getX() + SlotButtonItem.WIDTH * 1.5 + 4, area.getY() + SlotButtonItem.HEIGHT / 2.0, InputConstants.MOUSE_BUTTON_LEFT);
        return true;
      }
      if (station.getCurrentLayout() == station.getDefaultLayout()) {
        return false;
      }
      TinkerTabsWidget tabs = station.children().stream().filter(TinkerTabsWidget.class::isInstance).map(TinkerTabsWidget.class::cast)
        .findFirst().orElseThrow(() -> new IllegalStateException(name + ": the station has no tabs widget"));
      Rect2i area = tabs.getArea();
      // two tabs, this station's is the selected one. The widget reads the press and the mouse when it draws, so it is not released here
      BlockPos first = station.getMenu().stationBlocks.getFirst().getLeft();
      double x = area.getX() + area.getWidth() * (first.equals(pos) ? 0.75 : 0.25);
      double y = area.getY() + area.getHeight() / 2.0;
      UiTestContext.current().moveMouse(x, y);
      press(screen, x, y, InputConstants.MOUSE_BUTTON_LEFT);
      return true;
    }
  }

  /** Book: a left click on a section of the index opens its first page */
  private static class BookClicks extends ClickScenario {
    private int index = -1;

    BookClicks() {
      super("book_clicks", 2, Set.of(GUI, BOOK));
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.sendCommand("item replace entity @s hotbar.0 with tconstruct:materials_and_you");
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    protected void openScreen(UiTestContext ctx) {
      InteractionResult result = ctx.player().getItemInHand(InteractionHand.MAIN_HAND).getItem().use(ctx.mc().level, ctx.player(), InteractionHand.MAIN_HAND);
      if (result == InteractionResult.PASS || !(ctx.screen() instanceof BookScreen book)) {
        throw new IllegalStateException(name + ": the book screen did not open, found " + ctx.screen());
      }
      book.nextPage(); // cover to index
      index = book.getPage_();
    }

    @Override
    protected boolean step(int step, Screen screen) {
      if (!(screen instanceof BookScreen book)) {
        return false;
      }
      if (step == 1) {
        return book.getPage_() > index + 1; // further than the next page arrow goes
      }
      // the last section, so the page differs from the one after the index
      int side = Stream.of(1, 0).filter(i -> !sections(book, i).isEmpty()).findFirst().orElse(-1);
      if (side < 0) {
        return false;
      }
      SelectionElement section = sections(book, side).getLast();
      float left = book.width / 2 + BookScreen.PAGE_MARGIN + (side == 1 ? BookScreen.PAGE_PADDING_RIGHT : BookScreen.PAGE_PADDING_LEFT - BookScreen.PAGE_WIDTH_UNSCALED);
      float top = book.height / 2 - BookScreen.PAGE_HEIGHT_UNSCALED / 2 + BookScreen.PAGE_PADDING_TOP + BookScreen.PAGE_MARGIN;
      double x = left + (section.x + section.width / 2f) * BookScreen.PAGE_SCALE;
      double y = top + (section.y + section.height / 2f) * BookScreen.PAGE_SCALE;
      UiTestContext.current().moveMouse(x, y); // the book reads the mouse handler
      click(book, x, y, InputConstants.MOUSE_BUTTON_LEFT);
      return true;
    }

    private static List<SelectionElement> sections(BookScreen book, int side) {
      return book.getElements(side).stream().filter(SelectionElement.class::isInstance).map(SelectionElement.class::cast).toList();
    }
  }
}
