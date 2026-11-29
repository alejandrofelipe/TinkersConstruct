package slimeknights.tconstruct.client.uitest;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Type;
import slimeknights.mantle.client.render.FluidRenderInfo;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.fluids.fluids.PotionFluidType;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

import static slimeknights.mantle.client.uitest.UiTestTags.FLUID;
import static slimeknights.mantle.client.uitest.UiTestTags.GUI;
import static slimeknights.mantle.client.uitest.UiTestTags.RENDER;
import static slimeknights.mantle.client.uitest.UiTestTags.WORLD;

/**
 * uitest guards for the NeoForge client extensions of Tinkers objects. NeoForge 21.2+ (MC 1.21.4) removed {@code initializeClient} from items, mob
 * effects and fluid types; the extensions must be registered on {@code RegisterClientExtensionsEvent}, and from 1.21.4 to the post-M8 patch several
 * never were (the carry and helmet charging icons until the M8 review; the {@code TinkerEffect} show/hide, the potion fluid tint and the tool arm
 * transforms until the patch). One sweep checks that every extension class in the Tinkers mod file is registered for some object, one scenario per
 * extension checks what it draws.
 */
final class ClientExtensionScenarios {
  private ClientExtensionScenarios() {}

  /** Same build site as {@link TinkerUiTestScenarios}; these sites start after the last one used by {@link RenderPathScenarios} */
  private static final BlockPos SITE = new BlockPos(100, -60, 100);

  static void register(Consumer<UiTestScenario> register) {
    register.accept(new RegisteredScenario());
    register.accept(new HiddenEffectsHudScenario());
    register.accept(new HiddenEffectsInventoryScenario());
    register.accept(new PotionFluidTintScenario());
    register.accept(new CrossbowChargePoseScenario());
  }


  /* Helpers */

  /** Pixels clearly brighter than the black concrete wall of {@link #buildWall} */
  private static final IntPredicate BRIGHT = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 80;

  /** Builds a black concrete wall two blocks north of the position, clears the air in front of it, and faces the player onto it */
  private static void buildWall(UiTestContext ctx, BlockPos pos) {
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
  }

  /** Replaces the player's effects with the given ones, on the server */
  private static void setEffects(UiTestContext ctx, List<Holder<MobEffect>> effects) {
    ctx.runOnServer(() -> {
      ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
      player.removeAllEffects();
      for (Holder<MobEffect> effect : effects) {
        player.addEffect(new MobEffectInstance(effect, 6000, 0, false, true, true));
      }
    });
  }

  /** Removes every effect of the player */
  private static void clearEffects(UiTestContext ctx) {
    setEffects(ctx, List.of());
  }

  /** Checks the client has exactly the given effects */
  private static void assertEffects(UiTestContext ctx, String name, List<Holder<MobEffect>> effects) {
    LocalPlayer player = ctx.player();
    if (player.getActiveEffects().size() != effects.size() || !effects.stream().allMatch(player::hasEffect)) {
      throw new IllegalStateException(name + ": expected the effects " + effects.stream().map(Holder::getRegisteredName).toList() + " on the client, found " + player.getActiveEffects());
    }
  }

  /** Bright pixels of a GUI rectangle */
  private static int brightPixels(UiTestContext ctx, NativeImage image, int x0, int y0, int x1, int y1, String description) {
    float guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
    return RenderPathScenarios.regionStats(image, new float[] {x0 / guiWidth, y0 / guiHeight, x1 / guiWidth, y1 / guiHeight}, description, BRIGHT).matching();
  }


  /* Sweep */

  /**
   * No menu: every class of the Tinkers mod file implementing a NeoForge client extension interface (directly or through a superclass, Mantle's
   * included), other than abstract ones, is the class of an extension registered for some block, item, mob effect or fluid type; and every Tinkers
   * item, mob effect and fluid type whose class has an {@code initializeClient(Consumer)} method has a registered extension. A class written for an
   * extension that nothing registers is how the 1.21.4 removal of {@code initializeClient} went unnoticed for six releases.
   */
  private static class RegisteredScenario implements UiTestScenario {
    private static final String NAME = "client_extensions_registered";
    private static final List<Class<?>> EXTENSIONS = List.of(IClientItemExtensions.class, IClientMobEffectExtensions.class, IClientFluidTypeExtensions.class, IClientBlockExtensions.class);

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
    }

    /** Checks if the object's class has a public {@code initializeClient(Consumer)} method */
    private static boolean hasInitializeClient(Object object) {
      try {
        object.getClass().getMethod("initializeClient", Consumer.class);
        return true;
      } catch (NoSuchMethodException e) {
        return false;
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
            Class<?> outside = Class.forName(name, false, ClientExtensionScenarios.class.getClassLoader());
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
      // every registered extension
      Set<Class<?>> registered = new HashSet<>();
      for (Block block : BuiltInRegistries.BLOCK) {
        registered.add(IClientBlockExtensions.of(block).getClass());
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
      // every extension class in the Tinkers mod file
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
            extension = Class.forName(name, false, ClientExtensionScenarios.class.getClassLoader());
          } catch (ClassNotFoundException e) {
            problems.add("cannot load " + name);
            continue;
          }
          if (extension.isInterface() || Modifier.isAbstract(extension.getModifiers())) {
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
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems));
      }
    }
  }


  /* TinkerEffect show/hide */

  /**
   * No menu, in front of a black wall: Repulsive ({@code show = false}) and Speed are active; the HUD effect row shows one icon (Speed) in the first
   * beneficial slot and nothing in the second. {@code TinkerEffect#initializeClient} returns its show flag from {@code isVisibleInGui}; unregistered,
   * the HUD shows both.
   */
  private static class HiddenEffectsHudScenario implements UiTestScenario {
    private static final String NAME = "hidden_effects_hud";
    private final BlockPos pos = SITE.offset(420, 0, 0);
    private final List<Holder<MobEffect>> effects = List.of(TinkerModifiers.repulsiveEffect, MobEffects.SPEED);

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
      buildWall(ctx, pos);
      setEffects(ctx, effects);
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      assertEffects(ctx, NAME, effects);
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth();
      try (NativeImage image = ctx.captureFrame()) {
        // Hud#extractEffects: beneficial icons right to left on the top row, 24x24 backgrounds every 25 pixels from x = width - 25, y = 1
        int first = brightPixels(ctx, image, guiWidth - 25, 1, guiWidth - 1, 25, NAME + ": first beneficial effect slot (Speed)");
        int second = brightPixels(ctx, image, guiWidth - 50, 1, guiWidth - 26, 25, NAME + ": second beneficial effect slot (Repulsive, hidden)");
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
      clearEffects(ctx);
    }
  }

  /**
   * The survival inventory in front of a black wall with Magnetic ({@code show = false}) and Speed active: the effect list beside the inventory has one
   * entry (Speed) and no second one. {@code TinkerEffect#initializeClient} returns its show flag from {@code isVisibleInInventory} (NeoForge filters the
   * list with it); unregistered, the list has two entries.
   */
  private static class HiddenEffectsInventoryScenario implements UiTestScenario {
    private static final String NAME = "hidden_effects_inventory";
    private final BlockPos pos = SITE.offset(430, 0, 0);
    private final List<Holder<MobEffect>> effects = List.of(TinkerModifiers.magneticEffect, MobEffects.SPEED);

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs
      ctx.sendCommand("gamemode survival");
      buildWall(ctx, pos);
      setEffects(ctx, effects);
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(new InventoryScreen(ctx.player()));
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof InventoryScreen screen)) {
        throw new IllegalStateException(NAME + ": the inventory closed before the capture, found " + ctx.screen());
      }
      assertEffects(ctx, NAME, effects);
      // EffectsInInventory: entries right of the inventory, 32 pixels high, every 33 pixels from the top of the inventory. Only their left 10 pixels
      // (the grey #555555 rim of the entry background and the edge of the icon) are checked: JEI's ingredient list starts further right
      int x0 = screen.leftPos + screen.imageWidth + 2;
      try (NativeImage image = ctx.captureFrame()) {
        int first = brightPixels(ctx, image, x0, screen.topPos, x0 + 10, screen.topPos + 32, NAME + ": left of the first effect entry (Speed)");
        int second = brightPixels(ctx, image, x0, screen.topPos + 33, x0 + 10, screen.topPos + 65, NAME + ": left of the second effect entry (Magnetic, hidden)");
        if (first < 100) {
          throw new IllegalStateException(NAME + ": control, the inventory lists no effect (" + first + " bright pixels), the check proves nothing");
        }
        if (second >= 30) {
          throw new IllegalStateException(NAME + ": the inventory lists a second effect (" + second + " bright pixels): Magnetic must be hidden (TinkerEffect show/hide extension not registered?)");
        }
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
      clearEffects(ctx);
      ctx.sendCommand("gamemode creative");
    }
  }


  /* Potion fluid */

  /** Plain screen drawing the still sprite of fluid stacks with their tint, as the GUI fluid renderers do ({@link FluidRenderInfo}) */
  private static class FluidSquaresScreen extends Screen {
    static final int SIZE = 48, GAP = 24, LEFT = 40, TOP = 40;
    private final List<FluidStack> fluids;

    private FluidSquaresScreen(List<FluidStack> fluids) {
      super(Component.empty());
      this.fluids = fluids;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      for (int i = 0; i < fluids.size(); i++) {
        FluidRenderInfo info = FluidRenderInfo.of(fluids.get(i));
        if (info != null) {
          graphics.blitSprite(RenderPipelines.GUI_TEXTURED, info.still(), LEFT + i * (SIZE + GAP), TOP, SIZE, SIZE, info.color());
        }
      }
    }
  }

  /**
   * The potion fluid's client extension tints its texture with the stored potion color (an empty potion keeps the texture color, magenta): a GUI
   * draws Swiftness (light blue), Fire Resistance (orange) and an empty potion as tinted squares. Checks the tint each stack resolves to and the
   * average color of each square. Without the extension (1.21.4 to the post-M8 patch) the potion fluids had no fluid model: a missing texture
   * square, the same for every potion.
   */
  private static class PotionFluidTintScenario implements UiTestScenario {
    private static final String NAME = "potion_fluid_tint";
    private List<FluidStack> fluids = List.of();

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      fluids = List.of(PotionFluidType.potionFluid(Potions.SWIFTNESS, 1000), PotionFluidType.potionFluid(Potions.FIRE_RESISTANCE, 1000), PotionFluidType.potionFluid(null, 1000));
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(new FluidSquaresScreen(fluids));
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 5;
    }

    /** Expected tint of the stack: the potion color, or null for the empty potion */
    @Nullable
    private static Integer potionColor(FluidStack stack) {
      PotionContents contents = PotionFluidType.getContents(stack);
      return contents.potion().isEmpty() ? null : contents.getColor() | 0xFF000000;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof FluidSquaresScreen)) {
        throw new IllegalStateException(NAME + ": the fluid screen closed before the capture, found " + ctx.screen());
      }
      List<String> problems = new ArrayList<>();
      float guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      try (NativeImage image = ctx.captureFrame()) {
        for (int i = 0; i < fluids.size(); i++) {
          FluidStack stack = fluids.get(i);
          FluidRenderInfo info = FluidRenderInfo.of(stack);
          Integer expected = potionColor(stack);
          String label = expected == null ? "empty potion" : PotionFluidType.getContents(stack).potion().map(Holder::getRegisteredName).orElse("?");
          if (info == null) {
            problems.add(label + " has no render info");
            continue;
          }
          if (expected != null && info.color() != expected) {
            problems.add(String.format(Locale.ROOT, "%s tints #%08X, expected the potion color #%08X", label, info.color(), expected));
          }
          int x = FluidSquaresScreen.LEFT + i * (FluidSquaresScreen.SIZE + FluidSquaresScreen.GAP), y = FluidSquaresScreen.TOP;
          RenderPathScenarios.RegionStats stats = RenderPathScenarios.regionStats(image, new float[] {
            (x + 4) / guiWidth, (y + 4) / guiHeight, (x + FluidSquaresScreen.SIZE - 4) / guiWidth, (y + FluidSquaresScreen.SIZE - 4) / guiHeight}, NAME + ": " + label + " square", color -> true);
          int average = stats.averageColor(), r = ARGB.red(average), g = ARGB.green(average), b = ARGB.blue(average);
          int tint = expected != null ? expected : 0xFFF800F8;
          // the texture is grey, so the square follows the tint: compare which channels lead
          boolean matches = expected == null
            ? r - g >= 60 && b - g >= 60
            : Integer.signum(r - b) == Integer.signum(ARGB.red(tint) - ARGB.blue(tint)) && Math.abs(r - b) >= 30;
          if (!matches) {
            problems.add(String.format(Locale.ROOT, "%s square averages #%06X, does not follow the tint #%06X", label, average & 0xFFFFFF, tint & 0xFFFFFF));
          }
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems) + " (potion fluid client extension or fluid model missing?)");
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
    }
  }


  /* Tool arm transforms */

  /**
   * First person, in front of a black wall: the player holds a Tinkers crossbow and keeps the use key down, so it charges. Tinkers' item extension
   * ({@code ModifiableItemClientExtension#applyForgeHandTransform}, the crossbow's {@code ModifiableCrossbowClientExtension}) turns a charging
   * crossbow toward the view like vanilla's crossbow: it lies low across the bottom, right of the hotbar. Without it the generic path draws a charging
   * Tinkers crossbow in its idle pose, held up diagonally at the right of the view. Checks the right of the view above the hotbar row is empty and the
   * crossbow shows right of the hotbar (the control that it is drawn at all).
   */
  private static class CrossbowChargePoseScenario implements UiTestScenario {
    private static final String NAME = "crossbow_charge_pose";
    private final BlockPos pos = SITE.offset(440, 0, 0);
    /** Most crossbow pixels allowed where the idle pose holds it (right of the view, above the hotbar row), and the least right of the hotbar */
    private static final int MAX_IDLE_PIXELS = 300, MIN_LOW_PIXELS = 1500;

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
      buildWall(ctx, pos);
      ctx.runOnServer(() -> {
        ToolStack crossbow = ToolStack.createTool(TinkerTools.crossbow.get(), TinkerTools.crossbow.get().getToolDefinition(), MaterialNBT.of(
          MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.string, "")));
        Inventory inventory = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst().getInventory();
        inventory.clearContent();
        inventory.setItem(0, crossbow.createStack());
        inventory.setItem(1, new ItemStack(Items.ARROW, 64));
        inventory.setSelectedSlot(0);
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
      ctx.setScreen(null);
      ctx.parkMouse();
      // hold the use key: the game starts using the crossbow and keeps charging it while the key is down
      ctx.mc().options.keyUse.setDown(true);
    }

    @Override
    public int settleTicks() {
      return 15;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      if (!player.isUsingItem() || !player.getUseItem().is(TinkerTools.crossbow.get())) {
        throw new IllegalStateException(NAME + ": expected the player charging the Tinkers crossbow, using " + player.getUseItem() + " (" + player.isUsingItem() + ")");
      }
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      // right of the hotbar (182 GUI pixels wide, centered); the charging crossbow reaches up to about 86 % of the height, the idle one far higher
      int hotbarRight = guiWidth / 2 + 91 + 2, lowTop = guiHeight * 4 / 5;
      try (NativeImage image = ctx.captureFrame()) {
        int idle = brightPixels(ctx, image, hotbarRight, guiHeight * 2 / 5, guiWidth, lowTop, NAME + ": right of the view above the hotbar row (idle pose)");
        int low = brightPixels(ctx, image, hotbarRight, lowTop, guiWidth, guiHeight, NAME + ": right of the hotbar (charging pose)");
        if (low < MIN_LOW_PIXELS) {
          throw new IllegalStateException(NAME + ": control, the crossbow does not show right of the hotbar (" + low + " bright pixels, expected at least " + MIN_LOW_PIXELS + ")");
        }
        if (idle > MAX_IDLE_PIXELS) {
          throw new IllegalStateException(NAME + ": the charging crossbow is held up in its idle pose (" + idle + " bright pixels right of the view above the hotbar, at most "
                                          + MAX_IDLE_PIXELS + " allowed): Tinkers item client extension not registered?");
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.mc().options.keyUse.setDown(false);
      if (ctx.player().isUsingItem()) {
        ctx.player().stopUsingItem();
      }
      ctx.clearInventory();
    }
  }
}
