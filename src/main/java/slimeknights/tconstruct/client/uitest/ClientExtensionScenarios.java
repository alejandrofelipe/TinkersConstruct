package slimeknights.tconstruct.client.uitest;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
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
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Type;
import slimeknights.mantle.client.render.FluidRenderInfo;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerEffect;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.fluids.fluids.PotionFluidType;
import slimeknights.tconstruct.library.client.item.ModifiableItemClientExtension;
import slimeknights.tconstruct.library.client.model.TinkerItemProperties;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.data.FloatMultiplier;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;
import slimeknights.tconstruct.library.tools.capability.TinkerDataKeys;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolDataOwnership;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.shared.CommonsClientEvents;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.ToolClientEvents;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.logic.InteractionHandler;
import slimeknights.tconstruct.tools.modules.ZoomModule;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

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
    register.accept(new ShieldBlockPoseScenario());
    // zoom modifier: both hands hidden while it zooms spyglass style as the action itself (a right click it handles, or the helmet keybind), drawn
    // otherwise; upstream hid a zooming tool by geometry only (the sword's and the cleaver's handle showed). Lambdas: the unit tests construct the
    // scenarios without loading TinkerTools
    register.accept(new ZoomHandsScenario("zoom_hides_hands", 460, ZoomInput.USE, ItemUseAnimation.SPYGLASS, ZoomAtCapture.SPYGLASS, () -> pickaxe(true),
                                          ClientExtensionScenarios::torch, null));
    register.accept(new ZoomHandsScenario("zoom_hides_hands_sword", 480, ZoomInput.USE, ItemUseAnimation.SPYGLASS, ZoomAtCapture.SPYGLASS,
                                          () -> tool(TinkerTools.sword.get(), true, MaterialIds.iron, MaterialIds.wood, MaterialIds.wood), () -> pickaxe(false), null));
    register.accept(new ZoomHandsScenario("zoom_hides_hands_cleaver", 490, ZoomInput.USE, ItemUseAnimation.SPYGLASS, ZoomAtCapture.SPYGLASS,
                                          () -> tool(TinkerTools.cleaver.get(), true, MaterialIds.iron, MaterialIds.wood, MaterialIds.wood, MaterialIds.iron),
                                          ClientExtensionScenarios::torch, null));
    register.accept(new ZoomHandsScenario("zoom_hides_hands_helmet", 530, ZoomInput.HELMET, null, ZoomAtCapture.SPYGLASS, () -> pickaxe(false),
                                          ClientExtensionScenarios::torch, ClientExtensionScenarios::zoomHelmet));
    // parrying in the main hand passes the right click (it handles only the off hand), so zoom starts the use as the action; parrying makes the tool
    // block while it zooms (BLOCK animation and pose), and the hands are hidden all the same
    register.accept(new ZoomHandsScenario("zoom_hides_hands_parrying", 600, ZoomInput.USE, ItemUseAnimation.BLOCK, ZoomAtCapture.SPYGLASS,
                                          ClientExtensionScenarios::zoomParryingSword, ClientExtensionScenarios::torch, null));
    // the 10x zoom riding along another use (the blocking modifier, priority 50, handles the right click before zoom, 10; a bow draw; a javelin
    // throw): the FOV narrows the same, the hands stay drawn
    register.accept(new ZoomHandsScenario("zoom_hands_blocking", 500, ZoomInput.USE, ItemUseAnimation.BLOCK, ZoomAtCapture.ALONG,
                                          ClientExtensionScenarios::zoomBlockingPickaxe, ClientExtensionScenarios::torch, null));
    register.accept(new ZoomHandsScenario("zoom_hands_bow", 560, ZoomInput.USE, ItemUseAnimation.BOW, ZoomAtCapture.ALONG, ClientExtensionScenarios::zoomLongbow,
                                          () -> ItemStack.EMPTY, null));
    register.accept(new ZoomHandsScenario("zoom_hands_throw", 570, ZoomInput.USE, ItemUseAnimation.TRIDENT, ZoomAtCapture.ALONG, ClientExtensionScenarios::zoomJavelin,
                                          () -> ItemStack.EMPTY, null));
    // controls: the same setup without zoom, after the zoom stopped, and the bow's scope (a gradual zoom the rule leaves alone)
    register.accept(new ZoomHandsScenario("zoom_hands_control", 510, ZoomInput.NONE, null, ZoomAtCapture.NONE, () -> pickaxe(true),
                                          ClientExtensionScenarios::torch, null));
    register.accept(new ZoomHandsScenario("zoom_hands_after_stop", 520, ZoomInput.USE_STOPPED, null, ZoomAtCapture.NONE, () -> pickaxe(true),
                                          ClientExtensionScenarios::torch, null));
    register.accept(new ZoomHandsScenario("zoom_hands_helmet_after_stop", 540, ZoomInput.HELMET_STOPPED, null, ZoomAtCapture.NONE, () -> pickaxe(false),
                                          ClientExtensionScenarios::torch, ClientExtensionScenarios::zoomHelmet));
    register.accept(new ZoomHandsScenario("scope_bow_hands", 550, ZoomInput.USE, ItemUseAnimation.BOW, ZoomAtCapture.SCOPE, ClientExtensionScenarios::scopeLongbow,
                                          () -> ItemStack.EMPTY, null));
    // the zoom state cleared when the zooming item goes away with the key still held: the main hand tool removed on the server (the client stops
    // using it), the helmet removed on the server (the client's equipment watcher unequips it). The off hand stays empty in the first, or the held use
    // key would place the torch
    register.accept(new ZoomHandsScenario("zoom_hands_after_drop", 580, ZoomInput.USE_REMOVED, null, ZoomAtCapture.NONE, () -> pickaxe(true),
                                          () -> ItemStack.EMPTY, null));
    register.accept(new ZoomHandsScenario("zoom_hands_helmet_removed", 590, ZoomInput.HELMET_REMOVED, null, ZoomAtCapture.NONE, () -> pickaxe(false),
                                          ClientExtensionScenarios::torch, ClientExtensionScenarios::zoomHelmet));
    // the zooming pickaxe replaced on the server by the same pickaxe without zoom, the use key held: the use goes on with the new stack (same item,
    // NeoForge's canContinueUsing), so no stop hook runs; the client's equipment watcher unequips the old stack and its replacement has no zoom
    register.accept(new ZoomHandsScenario("zoom_hands_after_replace", 610, ZoomInput.USE_REPLACED, null, ZoomAtCapture.NONE, () -> pickaxe(true),
                                          () -> ItemStack.EMPTY, null));
    register.accept(new ThrowUsePoseScenario());
    register.accept(new EatUsePoseScenario());
    register.accept(new EmptyOffhandArmScenario());
    register.accept(new ToolDataClientThreadScenario());
    // tool item models dispatching on use states (3.18.2): the used stack resolves to its use state model, an idle copy to the idle one
    for (UseState state : UseState.values()) {
      register.accept(new UseStateModelScenario(state));
    }
  }


  /* Addon registration sentinels */

  /**
   * Stands in for an addon's own extension of a Tinkers tool class item: same behaviour as Tinkers' ({@code ModifiableItemClientExtension}), another
   * instance. The dagger is held in no scenario.
   */
  private static final IClientItemExtensions ITEM_SENTINEL = new ModifiableItemClientExtension() {};
  /** Extension the sentinel listener registered for Venom (no scenario shows it): the effect's own, as a new instance */
  @Nullable
  private static IClientMobEffectExtensions effectSentinel;
  /** Whether {@link #registerSentinels} ran */
  private static boolean sentinelsRegistered = false;

  /**
   * uitest only, from a normal priority {@code RegisterClientExtensionsEvent} listener ({@code TinkerUiTestScenarios}): registers extensions for the
   * dagger and Venom the way an addon would for its own Tinkers class objects, before Tinkers' lowest priority listeners. Those must skip them;
   * registering again throws NeoForge's {@code Duplicate client extensions registration}, a mod loading error that fails the suite setup. Each
   * sentinel draws the same as Tinkers' own extension, so no screenshot changes. {@link RegisteredScenario} checks they stayed registered.
   * <p>
   * No sentinel for helmet charging: one would satisfy the sweep and the {@code effect_icons_*} scenarios in place of {@code ToolClientEvents}' own
   * registration, so deleting that registration would leave the suite green.
   */
  static void registerSentinels(RegisterClientExtensionsEvent event) {
    event.registerItem(ITEM_SENTINEL, TinkerTools.dagger.get());
    TinkerEffect venom = TinkerEffects.venom.get();
    venom.initializeClient(extensions -> {
      effectSentinel = extensions;
      event.registerMobEffect(extensions, venom);
    });
    sentinelsRegistered = true;
  }


  /* Helpers */

  /** Pixels clearly brighter than the black concrete wall of {@link #buildWall} */
  private static final IntPredicate BRIGHT = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 80;
  /** Pixels not of the black concrete wall (at most about 20 per channel), dark wood included */
  private static final IntPredicate NOT_WALL = color -> Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))) >= 36;
  /** Iron grey pixels: every channel at least 50 and within 30 of each other (wood, skin and hair are more saturated, the wall darker) */
  private static final IntPredicate IRON_GREY = color -> {
    int max = Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))), min = Math.min(ARGB.red(color), Math.min(ARGB.green(color), ARGB.blue(color)));
    return min >= 50 && max - min <= 30;
  };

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
    return pixels(ctx, image, x0, y0, x1, y1, description, BRIGHT);
  }

  /** Pixels of a GUI rectangle passing the test */
  private static int pixels(UiTestContext ctx, NativeImage image, int x0, int y0, int x1, int y1, String description, IntPredicate test) {
    float guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
    return RenderPathScenarios.regionStats(image, new float[] {x0 / guiWidth, y0 / guiHeight, x1 / guiWidth, y1 / guiHeight}, description, test).matching();
  }


  /* Sweep */

  /**
   * No menu: every class of the Tinkers mod file implementing a NeoForge client extension interface (directly or through a superclass, Mantle's
   * included), other than abstract ones, is the class of an extension registered for some block, item, mob effect or fluid type; and every Tinkers
   * block, item, mob effect and fluid type whose class (or a superclass) declares an {@code initializeClient(Consumer)} method, of any visibility, has
   * a registered extension. A class written for an extension that nothing registers is how the 1.21.4 removal of {@code initializeClient} went
   * unnoticed for six releases. Also checks that the two listeners registering every Tinkers item and effect class run at the lowest priority, after
   * an addon's own registrations, and that they skip what is registered already: the extensions {@link #registerSentinels} registered for the
   * dagger and Venom at normal priority are still the registered ones.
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

    /**
     * Problem if the listener registering the extensions of every Tinkers item or effect class in the registry (addon and JSON Things objects included)
     * is not at the lowest priority: an addon registering its own extension for its object must come first, or its registration fails as a duplicate
     */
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
        IClientBlockExtensions extensions = IClientBlockExtensions.of(block);
        registered.add(extensions.getClass());
        // no Tinkers block declares one as of 26.2, checked so a new one cannot go unregistered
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
      for (Class<?> listener : List.of(ToolClientEvents.class, CommonsClientEvents.class)) {
        String problem = priorityProblem(listener);
        if (problem != null) {
          problems.add(problem);
        }
      }
      // the sentinels registered before Tinkers' listeners (registerSentinels) stayed: Tinkers skipped them (registering again would have thrown)
      if (!sentinelsRegistered) {
        problems.add("the uitest sentinel listener did not run, the addon registration check proves nothing");
      } else {
        if (IClientItemExtensions.of(TinkerTools.dagger.get()) != ITEM_SENTINEL) {
          problems.add("the dagger lost the extension registered before ToolClientEvents (" + IClientItemExtensions.of(TinkerTools.dagger.get()) + ")");
        }
        if (effectSentinel == null || IClientMobEffectExtensions.of(TinkerEffects.venom.get()) != effectSentinel) {
          problems.add("Venom lost the extension registered before CommonsClientEvents (" + IClientMobEffectExtensions.of(TinkerEffects.venom.get()) + ")");
        }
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

  /** Tint of the potion fluid texture ({@code mantle/fluid_texture/potion.json}), kept by an empty potion */
  private static final int POTION_TEXTURE_COLOR = 0xFFF800F8;
  /** Custom color of the custom color case, a green far from the fire resistance orange it overrides */
  private static final int CUSTOM_POTION_COLOR = 0xFF30D040;

  /** A potion fluid stack of {@link PotionFluidTintScenario} and the tint it must resolve to, worked out from vanilla's colors, not from the extension */
  private record PotionCase(String label, FluidStack stack, int tint) {}

  /**
   * Checks the average color of a square drawn with the grey potion texture follows the tint: each channel close to the tint's scaled by the square's
   * overall brightness ratio (about 0.89, the texture's grey), that ratio plausible, and the square plain (low red deviation). The missing model (the
   * magenta and black checker, #7C007C on average) fails all three: ratio 0.5 against the magenta texture color, red deviation about 124.
   */
  static boolean followsTint(RenderPathScenarios.RegionStats stats, int tint) {
    int average = stats.averageColor();
    int r = ARGB.red(average), g = ARGB.green(average), b = ARGB.blue(average);
    int tr = ARGB.red(tint), tg = ARGB.green(tint), tb = ARGB.blue(tint);
    double ratio = (r + g + b) / (double) Math.max(1, tr + tg + tb);
    if (ratio < 0.7 || ratio > 1.05 || stats.redDeviation() >= 60) {
      return false;
    }
    return Math.abs(r - ratio * tr) <= 24 && Math.abs(g - ratio * tg) <= 24 && Math.abs(b - ratio * tb) <= 24;
  }

  /**
   * The potion fluid's client extension tints its texture with the stored potion color (an empty potion keeps the texture color, magenta): a GUI
   * draws Swiftness (light blue), Fire Resistance (orange), an empty potion (no contents), explicit water contents (vanilla's base potion blue, as
   * upstream's {@code PotionUtils.getColor} gave a water tag) and Fire Resistance with a custom color (the custom color wins) as tinted squares.
   * Checks the tint each stack resolves to and the average color of each square ({@link #followsTint}). Without the extension (1.21.4 to the post-M8
   * patch) the potion fluids had no fluid model: a missing texture square, the same for every potion.
   */
  private static class PotionFluidTintScenario implements UiTestScenario {
    private static final String NAME = "potion_fluid_tint";
    private List<PotionCase> cases = List.of();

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
      FluidStack water = new FluidStack(TinkerFluids.potion.get(), 1000);
      water.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
      FluidStack custom = new FluidStack(TinkerFluids.potion.get(), 1000);
      custom.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.of(Potions.FIRE_RESISTANCE), Optional.of(CUSTOM_POTION_COLOR), List.of(), Optional.empty()));
      cases = List.of(
        new PotionCase("swiftness", PotionFluidType.potionFluid(Potions.SWIFTNESS, 1000), new PotionContents(Potions.SWIFTNESS).getColor() | 0xFF000000),
        new PotionCase("fire resistance", PotionFluidType.potionFluid(Potions.FIRE_RESISTANCE, 1000), new PotionContents(Potions.FIRE_RESISTANCE).getColor() | 0xFF000000),
        new PotionCase("empty potion", PotionFluidType.potionFluid(null, 1000), POTION_TEXTURE_COLOR),
        new PotionCase("explicit water", water, PotionContents.BASE_POTION_COLOR | 0xFF000000),
        new PotionCase("custom color", custom, CUSTOM_POTION_COLOR));
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(new FluidSquaresScreen(cases.stream().map(PotionCase::stack).toList()));
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 5;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof FluidSquaresScreen)) {
        throw new IllegalStateException(NAME + ": the fluid screen closed before the capture, found " + ctx.screen());
      }
      List<String> problems = new ArrayList<>();
      float guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      try (NativeImage image = ctx.captureFrame()) {
        for (int i = 0; i < cases.size(); i++) {
          PotionCase potion = cases.get(i);
          FluidRenderInfo info = FluidRenderInfo.of(potion.stack());
          if (info == null) {
            problems.add(potion.label() + " has no render info");
            continue;
          }
          if (info.color() != potion.tint()) {
            problems.add(String.format(Locale.ROOT, "%s tints #%08X, expected #%08X", potion.label(), info.color(), potion.tint()));
          }
          int x = FluidSquaresScreen.LEFT + i * (FluidSquaresScreen.SIZE + FluidSquaresScreen.GAP), y = FluidSquaresScreen.TOP;
          RenderPathScenarios.RegionStats stats = RenderPathScenarios.regionStats(image, new float[] {
            (x + 4) / guiWidth, (y + 4) / guiHeight, (x + FluidSquaresScreen.SIZE - 4) / guiWidth, (y + FluidSquaresScreen.SIZE - 4) / guiHeight}, NAME + ": " + potion.label() + " square", color -> true);
          if (!followsTint(stats, potion.tint())) {
            problems.add(String.format(Locale.ROOT, "%s square averages #%06X (red deviation %.1f), does not follow the tint #%06X", potion.label(), stats.averageColor() & 0xFFFFFF,
                                       stats.redDeviation(), potion.tint() & 0xFFFFFF));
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
   * Base of the first person use pose scenarios: in front of a black wall the player holds a Tinkers item built on the server in the first hotbar slot
   * and keeps the use key down, so the game uses it for the whole capture.
   */
  private abstract static class UsePoseScenario implements UiTestScenario {
    protected final String name;
    private final BlockPos pos;

    UsePoseScenario(String name, BlockPos pos) {
      this.name = name;
      this.pos = pos;
    }

    @Override
    public Identifier id() {
      return TConstruct.getResource(name);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    /** Builds the held item, on the server thread */
    protected abstract ItemStack createStack();

    /** Adds anything else the player needs, on the server thread */
    protected void addItems(Inventory inventory) {}

    @Override
    public void prepare(UiTestContext ctx) {
      buildWall(ctx, pos);
      ctx.runOnServer(() -> {
        Inventory inventory = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst().getInventory();
        inventory.clearContent();
        inventory.setItem(0, createStack());
        addItems(inventory);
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
      // hold the use key: the game starts using the item and keeps using it while the key is down
      ctx.mc().options.keyUse.setDown(true);
    }

    @Override
    public int settleTicks() {
      return 15;
    }

    /**
     * Checks the player is using the item with the animation, with use ticks left: the first person and third person use poses only apply while
     * {@code getUseItemRemainingTicks() > 0}. From M5 to the post-M8 review the client started using interaction tools with 0 ticks left (their use
     * duration comes from the active modifier, which the client wrote into a detached copy of the tool data, see {@code ToolDataOwnership}), so
     * the local player never showed a block, zoom or throw pose.
     */
    protected LocalPlayer assertUsing(UiTestContext ctx, Item item, ItemUseAnimation animation) {
      LocalPlayer player = ctx.player();
      if (!player.isUsingItem() || !player.getUseItem().is(item) || player.getUseItem().getUseAnimation() != animation) {
        throw new IllegalStateException(name + ": expected the player using " + BuiltInRegistries.ITEM.getKey(item) + " with the " + animation + " animation, using "
                                        + player.getUseItem() + " (" + player.isUsingItem() + ", " + player.getUseItem().getUseAnimation() + ")");
      }
      if (player.getUseItemRemainingTicks() <= 0) {
        throw new IllegalStateException(name + ": the client uses the item with " + player.getUseItemRemainingTicks() + " ticks left (use duration "
                                        + player.getUseItem().getUseDuration(player) + "), so no use pose applies: client-side tool data detached from the stack "
                                        + "(ToolDataOwnership client thread " + (ToolDataOwnership.canOwnOnThisThread() ? "ok" : "wrong") + ")?");
      }
      return player;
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

  /** Vanilla's third person arm pose for the arm ({@code AvatarRenderer#getArmPose(Avatar, HumanoidArm)}, private) */
  private static ArmPose thirdPersonPose(Avatar avatar, HumanoidArm arm) {
    try {
      Method method = AvatarRenderer.class.getDeclaredMethod("getArmPose", Avatar.class, HumanoidArm.class);
      method.setAccessible(true);
      return (ArmPose) method.invoke(null, avatar, arm);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("cannot call AvatarRenderer#getArmPose(Avatar, HumanoidArm)", e);
    }
  }

  /** Vanilla's third person arm pose for the stack in the hand ({@code AvatarRenderer#getArmPose(Avatar, ItemStack, InteractionHand)}, private) */
  private static ArmPose thirdPersonPose(Avatar avatar, ItemStack stack, InteractionHand hand) {
    try {
      Method method = AvatarRenderer.class.getDeclaredMethod("getArmPose", Avatar.class, ItemStack.class, InteractionHand.class);
      method.setAccessible(true);
      return (ArmPose) method.invoke(null, avatar, stack, hand);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("cannot call AvatarRenderer#getArmPose(Avatar, ItemStack, InteractionHand)", e);
    }
  }

  /** Logs the bright pixels of a 8 x 4 grid over the frame (left to right, top to bottom), to recalibrate the first person pose zones */
  private static void logGrid(NativeImage image, String description) {
    logGrid(image, description, BRIGHT);
  }

  /** Logs the pixels passing the test in a 8 x 4 grid over the frame (left to right, top to bottom), to recalibrate the first person pose zones */
  private static void logGrid(NativeImage image, String description, IntPredicate test) {
    int width = image.getWidth(), height = image.getHeight();
    StringBuilder grid = new StringBuilder();
    for (int row = 0; row < 4; row++) {
      grid.append(row == 0 ? "" : " / ");
      for (int column = 0; column < 8; column++) {
        int count = 0;
        for (int y = row * height / 4; y < (row + 1) * height / 4; y++) {
          for (int x = column * width / 8; x < (column + 1) * width / 8; x++) {
            if (test.test(image.getPixel(x, y))) {
              count++;
            }
          }
        }
        grid.append(column == 0 ? "" : " ").append(count);
      }
    }
    TConstruct.LOG.info("{}: {} pixels of an 8 x 4 grid: {}", description, test == BRIGHT ? "bright" : "matching", grid);
  }

  /**
   * First person, in front of a black wall: the player holds a Tinkers crossbow and keeps the use key down, so it charges. Tinkers' item extension
   * ({@code ModifiableItemClientExtension#applyForgeHandTransform}, the crossbow's {@code ModifiableCrossbowClientExtension}) turns a charging
   * crossbow toward the view like vanilla's crossbow: it lies low across the bottom, right of the hotbar. Without it the generic path draws a charging
   * Tinkers crossbow in its idle pose, held up diagonally at the right of the view. Checks the right of the view above the hotbar row is empty and the
   * crossbow shows right of the hotbar (the control that it is drawn at all).
   * <p>
   * Third person: NeoForge's {@code AvatarRenderer#getArmPose} asks the item extension before vanilla's use animation poses and keeps any non-null
   * pose, so the crossbow extension must return null unless loaded. Checks the arm poses vanilla resolves for the player: {@code CROSSBOW_CHARGE}
   * while charging (it returned {@code ITEM} until the post-M8 review), {@code BLOCK} for a crossbow that blocks while charging, {@code CROSSBOW_HOLD}
   * for a loaded crossbow and {@code ITEM} for an unloaded one in the hand not in use.
   */
  private static class CrossbowChargePoseScenario extends UsePoseScenario {
    private static final String NAME = "crossbow_charge_pose";
    /** Most crossbow pixels allowed where the idle pose holds it (right of the view, above the hotbar row), and the least right of the hotbar */
    private static final int MAX_IDLE_PIXELS = 300, MIN_LOW_PIXELS = 1500;

    CrossbowChargePoseScenario() {
      super(NAME, SITE.offset(440, 0, 0));
    }

    @Override
    protected ItemStack createStack() {
      return ToolStack.createTool(TinkerTools.crossbow.get(), TinkerTools.crossbow.get().getToolDefinition(), MaterialNBT.of(
        MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.string, ""))).createStack();
    }

    @Override
    protected void addItems(Inventory inventory) {
      inventory.setItem(1, new ItemStack(Items.ARROW, 64));
    }

    /** Problem if the third person pose differs from the expected one */
    @Nullable
    private static String poseProblem(String what, ArmPose pose, ArmPose expected) {
      return pose == expected ? null : what + ": third person arm pose " + pose + ", expected " + expected;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = assertUsing(ctx, TinkerTools.crossbow.get(), ItemUseAnimation.CROSSBOW);
      // third person poses
      List<String> problems = new ArrayList<>();
      ItemStack held = player.getMainHandItem();
      ToolStack blocking = ToolStack.copyFrom(held);
      blocking.addModifier(ModifierIds.blocking, 1);
      ToolStack loaded = ToolStack.copyFrom(held);
      CompoundTag ammo = new CompoundTag();
      ammo.putString("id", "minecraft:arrow");
      ammo.putInt("count", 1);
      loaded.getPersistentData().put(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO, ammo);
      for (String problem : new String[] {
        poseProblem("charging", thirdPersonPose(player, player.getMainArm()), ArmPose.CROSSBOW_CHARGE),
        poseProblem("charging with blocking", thirdPersonPose(player, blocking.createStack(), InteractionHand.MAIN_HAND), ArmPose.BLOCK),
        poseProblem("loaded, in the other hand", thirdPersonPose(player, loaded.createStack(), InteractionHand.OFF_HAND), ArmPose.CROSSBOW_HOLD),
        poseProblem("control: unloaded, in the other hand", thirdPersonPose(player, held, InteractionHand.OFF_HAND), ArmPose.ITEM)}) {
        if (problem != null) {
          problems.add(problem);
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems) + " (the crossbow client extension must return null unless loaded)");
      }
      // first person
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
  }

  /**
   * First person, in front of a black wall: the player blocks with a Tinkers plate shield (use key down, {@code BLOCK} animation). Tinkers' item
   * extension keeps upstream's block pose, the plain arm transform (the 1.20.1 vanilla block pose, still vanilla's pose for a {@code ShieldItem}); a
   * plate shield is no {@code ShieldItem}, so without the extension 26.2 vanilla turns it into its sword block pose.
   */
  private static class ShieldBlockPoseScenario extends UsePoseScenario {
    ShieldBlockPoseScenario() {
      super("shield_block_pose", SITE.offset(450, 0, 0));
    }

    @Override
    protected ItemStack createStack() {
      return ToolStack.createTool(TinkerTools.plateShield.get(), TinkerTools.plateShield.get().getToolDefinition(), MaterialNBT.of(
        MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.iron, ""))).createStack();
    }

    @Override
    public void close(UiTestContext ctx) {
      assertUsing(ctx, TinkerTools.plateShield.get(), ItemUseAnimation.BLOCK);
      try (NativeImage image = ctx.captureFrame()) {
        logGrid(image, name);
        // measured: upstream's pose holds the shield up at the right, about 7200 bright pixels in the upper zone; vanilla's sword block pose lays it
        // edge on along the bottom, 0 there and about 3100 right of the hotbar
        int up = RenderPathScenarios.regionStats(image, new float[] {5 / 8f, 1 / 2f, 1, 3 / 4f}, name + ": right of the view, below the center (shield held up)", BRIGHT).matching();
        int low = RenderPathScenarios.regionStats(image, new float[] {3 / 4f, 3 / 4f, 1, 1}, name + ": control, bottom right corner (shield drawn)", BRIGHT).matching();
        if (low < 1000) {
          throw new IllegalStateException(name + ": control, the shield does not show in the bottom right corner (" + low + " bright pixels)");
        }
        if (up < 2000) {
          throw new IllegalStateException(name + ": the blocking plate shield is not held up at the right (" + up + " bright pixels, expected at least 2000): "
                                          + "turned into vanilla's sword block pose? (Tinkers item client extension must keep upstream's block pose)");
        }
      }
    }
  }

  /** A Tinkers tool of the given materials, with the zoom modifier if asked */
  private static ItemStack tool(ModifiableItem item, boolean zoom, MaterialId... materials) {
    ToolStack tool = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(Arrays.stream(materials).map(material -> MaterialVariant.of(material, "")).toArray(MaterialVariant[]::new)));
    if (zoom) {
      tool.addModifier(ModifierIds.zoom, 1);
    }
    return tool.createStack();
  }

  /** An iron pickaxe, with the zoom modifier if asked */
  private static ItemStack pickaxe(boolean zoom) {
    return tool(TinkerTools.pickaxe.get(), zoom, MaterialIds.iron, MaterialIds.wood, MaterialIds.wood);
  }

  /** A Tinkers tool, launcher or armor piece of the given materials with the given modifiers, level 1 each */
  private static ItemStack modifiable(IModifiable item, List<ModifierId> modifiers, MaterialId... materials) {
    ToolStack tool = ToolStack.createTool(item.asItem(), item.getToolDefinition(), MaterialNBT.of(Arrays.stream(materials).map(material -> MaterialVariant.of(material, "")).toArray(MaterialVariant[]::new)));
    for (ModifierId modifier : modifiers) {
      tool.addModifier(modifier, 1);
    }
    return tool.createStack();
  }

  /**
   * An iron pickaxe with zoom and blocking: blocking (module priority 50) handles the right click before zoom (10), so the use is a block
   * ({@code BLOCK}) with the 10x zoom riding along, not a zoom
   */
  private static ItemStack zoomBlockingPickaxe() {
    return modifiable(TinkerTools.pickaxe.get(), List.of(ModifierIds.zoom, ModifierIds.blocking), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood);
  }

  /**
   * An iron sword with zoom and parrying: in the main hand parrying passes the right click, so zoom starts the use as the action, and parrying's
   * shield block ability turns its animation into {@code BLOCK} ({@code ModifierUtil#blockWhileCharging})
   */
  private static ItemStack zoomParryingSword() {
    return modifiable(TinkerTools.sword.get(), List.of(ModifierIds.zoom, TinkerModifiers.parrying.getId()), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood);
  }

  /** An iron plate helmet with zoom, zooming with the helmet interaction keybind */
  private static ItemStack zoomHelmet() {
    return modifiable(TinkerTools.plateArmor.get(ArmorType.HELMET), List.of(ModifierIds.zoom), MaterialIds.iron, MaterialIds.iron);
  }

  /** A wooden longbow with scope, the gradual zoom while drawing */
  private static ItemStack scopeLongbow() {
    return modifiable(TinkerTools.longbow.get(), List.of(ModifierIds.scope), MaterialIds.wood, MaterialIds.wood, MaterialIds.wood, MaterialIds.string);
  }

  /** A wooden longbow with zoom: drawing it starts the 10x zoom along (the bow ignores modifier right clicks, so no modifier is active) */
  private static ItemStack zoomLongbow() {
    return modifiable(TinkerTools.longbow.get(), List.of(ModifierIds.zoom), MaterialIds.wood, MaterialIds.wood, MaterialIds.wood, MaterialIds.string);
  }

  /** An iron javelin with zoom: charging the throw (the throwing modifier handles the right click first) starts the 10x zoom along */
  private static ItemStack zoomJavelin() {
    return modifiable(TinkerTools.javelin.get(), List.of(ModifierIds.zoom), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood, MaterialIds.wood);
  }

  /** A torch, the vanilla off hand item of the zoom scenarios */
  private static ItemStack torch() {
    return new ItemStack(Items.TORCH);
  }

  /** How a {@link ZoomHandsScenario} zooms */
  private enum ZoomInput {
    /** Nothing pressed: the control, both hands drawn */
    NONE,
    /** The use key held: the main hand tool zooms (or the bow draws) */
    USE,
    /** The use key held, released before the capture */
    USE_STOPPED,
    /** The helmet interaction keybind held: the helmet zooms, nothing is used */
    HELMET,
    /** The helmet interaction keybind held, released before the capture */
    HELMET_STOPPED,
    /** The use key held for the whole capture, the main hand tool removed on the server before it */
    USE_REMOVED,
    /** The helmet interaction keybind held for the whole capture, the helmet removed on the server before it */
    HELMET_REMOVED,
    /** The use key held for the whole capture, the main hand tool replaced on the server before it by the same tool without zoom */
    USE_REPLACED;

    /** Whether the zoom ends before the capture, at {@link ZoomHandsScenario#STOP_TICK} */
    boolean stops() {
      return this != NONE && this != USE && this != HELMET;
    }

    /** Whether the zoom ends by removing the zooming item, the key kept down */
    boolean removes() {
      return this == USE_REMOVED || this == HELMET_REMOVED;
    }

    boolean helmet() {
      return this == HELMET || this == HELMET_STOPPED || this == HELMET_REMOVED;
    }

    boolean use() {
      return this == USE || this == USE_STOPPED || this == USE_REMOVED || this == USE_REPLACED;
    }
  }

  /** Zoom a {@link ZoomHandsScenario} expects at the capture */
  private enum ZoomAtCapture {
    /** Not zooming: the hands are drawn */
    NONE,
    /** The zoom modifier's spyglass zoom as the action itself (its right click, or the helmet keybind): the hands are hidden */
    SPYGLASS,
    /** The zoom modifier's spyglass zoom riding along another use (blocking, a bow draw, a throw): the FOV narrows to 0.1, the hands are drawn */
    ALONG,
    /** The scope modifier's gradual zoom while drawing a bow: the hands are drawn */
    SCOPE
  }

  /**
   * First person, in front of a black wall: since 3.18.1 the zoom modifier hides both hands while it zooms spyglass style as the action itself (a
   * right click the zoom modifier handles, or the helmet keybind), as vanilla hides both hands while scoping with a spyglass ({@code Player#isScoping},
   * which a Tinkers tool or helmet is not). Upstream starts the zoom on the first use tick of any use of a tool with zoom; when it rides along another
   * use (blocking, drawing a bow, charging a throw, eating) the FOV narrows the same but the hands stay drawn (user decision). The rule is keyed on the
   * zoom state ({@code ZoomModule#isSpyglassZooming}) and cancels {@code RenderHandEvent} for both hands ({@code ModifierClientEvents#renderHand}).
   * Upstream drew a zooming tool with no arm transform, hiding it by geometry only: on 26.2 nothing of a pickaxe showed, but the handle of a sword
   * (about 75 000 pixels) or a cleaver (about 62 000) did, and the off hand item stayed.
   * <p>
   * Counts the pixels not of the wall ({@code NOT_WALL}) left and right of the crosshair above the hotbar row, where the off hand and the main hand
   * draw: none of either while zooming as the action (also with the {@code BLOCK} animation, when parrying makes the zooming tool block); at least
   * {@link #MIN_HAND_PIXELS} of each hand that holds something otherwise (the control without zoom, after the zoom stopped or its item was removed or
   * replaced by the same tool without zoom, the zoom riding along another use, and the bow drawn with {@code scope}, a gradual zoom the rule leaves
   * alone). The zoom state is checked with the frame (the zoom FOV multiplier and the hide state), so a frame without zoom cannot
   * pass as hidden nor a frame without the zoom along as drawn with it; the hotbar must show, so a frame with the HUD hidden (which skips the hands
   * too) cannot either.
   */
  private static class ZoomHandsScenario extends UsePoseScenario {
    /** Least pixels each hand holding something shows when the hands are drawn; least bright hotbar pixels (the frame control) */
    private static final int MIN_HAND_PIXELS = 1000, MIN_HOTBAR_PIXELS = 3000;
    /** Client ticks after {@link #open} at which the stopped variants release the key, and the ticks they settle after it */
    private static final int STOP_TICK = 15, AFTER_STOP_TICKS = 25;
    /** Name of the helmet interaction key mapping, {@code ToolClientEvents#HELMET_INTERACT} */
    private static final String HELMET_KEY = TConstruct.makeTranslationKey("key", "helmet_interact");

    private final Supplier<ItemStack> mainHand, offHand;
    @Nullable
    private final Supplier<ItemStack> helmet;
    private final ZoomInput input;
    /** Use animation expected while using the main hand item, null if nothing is used */
    @Nullable
    private final ItemUseAnimation animation;
    /**
     * Whether the capture expects the spyglass zoom as the action (hands hidden), the spyglass zoom riding along another use (FOV 0.1, hands drawn),
     * the scope zoom (FOV narrowed, hands drawn) or no zoom
     */
    private final ZoomAtCapture zoom;

    /** Ticks since {@link #open}, for the stopped variants */
    private int ticks = 0;
    /** Zoom state when the stopped variants released the key: whether the hands were hidden, and the FOV multiplier */
    private boolean hiddenAtStop = false;
    private float fovAtStop = 1;
    private final Consumer<ClientTickEvent.Post> stopper = event -> this.tick();

    ZoomHandsScenario(String name, int offset, ZoomInput input, @Nullable ItemUseAnimation animation, ZoomAtCapture zoom, Supplier<ItemStack> mainHand,
                      Supplier<ItemStack> offHand, @Nullable Supplier<ItemStack> helmet) {
      super(name, SITE.offset(offset, 0, 0));
      this.input = input;
      this.animation = animation;
      this.zoom = zoom;
      this.mainHand = mainHand;
      this.offHand = offHand;
      this.helmet = helmet;
    }

    @Override
    protected ItemStack createStack() {
      return mainHand.get();
    }

    @Override
    protected void addItems(Inventory inventory) {
      inventory.setItem(Inventory.SLOT_OFFHAND, offHand.get());
      if (helmet != null) {
        inventory.player.setItemSlot(EquipmentSlot.HEAD, helmet.get());
      }
      // a bow needs ammo to draw
      inventory.setItem(1, new ItemStack(Items.ARROW, 64));
    }

    /** The helmet interaction key mapping, registered by Tinkers into the options */
    private static KeyMapping helmetKey(UiTestContext ctx) {
      for (KeyMapping mapping : ctx.mc().options.keyMappings) {
        if (mapping.getName().equals(HELMET_KEY)) {
          return mapping;
        }
      }
      throw new IllegalStateException("uitest: no key mapping " + HELMET_KEY);
    }

    /** The key this scenario holds */
    @Nullable
    private KeyMapping key(UiTestContext ctx) {
      if (input.use()) {
        return ctx.mc().options.keyUse;
      }
      if (input.helmet()) {
        return helmetKey(ctx);
      }
      return null;
    }

    /** The zoom FOV multiplier of the player's tinker data (1 when not zooming) */
    private static float fov(LocalPlayer player) {
      TinkerDataCapability.Holder data = TinkerDataCapability.getData(player);
      FloatMultiplier multiplier = data == null ? null : data.get(TinkerDataKeys.FOV_MODIFIER);
      return multiplier == null ? 1 : multiplier.getValue();
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
      ticks = 0;
      KeyMapping key = key(ctx);
      if (key != null) {
        key.setDown(true);
      }
      if (input.stops()) {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, stopper);
      }
    }

    /**
     * Ends the zoom of the stopped variants at {@link #STOP_TICK}, after noting the zoom state: releases the key, or removes the zooming item (the main
     * hand tool or the helmet) on the server with the key kept down
     */
    private void tick() {
      ticks++;
      if (ticks == STOP_TICK) {
        UiTestContext ctx = UiTestContext.current();
        hiddenAtStop = ZoomModule.isSpyglassZooming(ctx.player());
        fovAtStop = fov(ctx.player());
        if (input.removes()) {
          EquipmentSlot slot = input.helmet() ? EquipmentSlot.HEAD : EquipmentSlot.MAINHAND;
          ctx.runOnServer(() -> ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst().setItemSlot(slot, ItemStack.EMPTY));
        } else if (input == ZoomInput.USE_REPLACED) {
          ctx.runOnServer(() -> ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.MAINHAND, pickaxe(false)));
        } else {
          KeyMapping key = key(ctx);
          if (key != null) {
            key.setDown(false);
          }
        }
        NeoForge.EVENT_BUS.unregister(stopper);
      }
    }

    @Override
    public int settleTicks() {
      return input.stops() ? STOP_TICK + AFTER_STOP_TICKS : 15;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      List<String> problems = new ArrayList<>();
      // what the player does at the capture
      if (input == ZoomInput.USE && animation != null) {
        assertUsing(ctx, player.getMainHandItem().getItem(), animation);
        // the third person pose follows the use animation (a tool blocking while it zooms holds the block pose)
        if (animation == ItemUseAnimation.BLOCK && thirdPersonPose(player, player.getMainArm()) != ArmPose.BLOCK) {
          problems.add("third person arm pose " + thirdPersonPose(player, player.getMainArm()) + ", expected BLOCK");
        }
      } else if (input == ZoomInput.USE_REPLACED) {
        ItemStack held = player.getMainHandItem();
        if (!held.is(TinkerTools.pickaxe.get()) || ToolStack.from(held).getModifierLevel(ModifierIds.zoom) != 0) {
          problems.add("control, the client holds " + held + " instead of the pickaxe without zoom, the frame proves nothing");
        }
        // measured: the use goes on with the replacement (no active modifier, so no animation, about 1160 ticks left), so no stop hook cleared the zoom
        if (!player.isUsingItem() || player.getUseItem() != held || player.getUseItem().getUseAnimation() != ItemUseAnimation.NONE) {
          problems.add("expected the use to go on with the replacement (no animation), using " + player.getUseItem() + " (" + player.isUsingItem() + ", "
                       + player.getUseItem().getUseAnimation() + "): the zoom state would then be cleared by a stop hook, not by the unequip");
        }
      } else if (player.isUsingItem()) {
        problems.add("the player uses " + player.getUseItem() + ", expected nothing in use");
      }
      if (input.stops() && (!hiddenAtStop || Math.abs(fovAtStop - 0.1f) > 1e-4)) {
        problems.add("the zoom never started before the key was released or the item removed (hands hidden " + hiddenAtStop + ", FOV multiplier " + fovAtStop
                     + "), the frame proves nothing");
      }
      if (input.removes() && !player.getItemBySlot(input.helmet() ? EquipmentSlot.HEAD : EquipmentSlot.MAINHAND).isEmpty()) {
        problems.add("control, the zooming item was not removed on the client, the frame proves nothing");
      }
      boolean hidden = ZoomModule.isSpyglassZooming(player);
      float fov = fov(player);
      switch (zoom) {
        case SPYGLASS -> {
          if (!hidden || Math.abs(fov - 0.1f) > 1e-4) {
            problems.add("expected the spyglass zoom at the capture, hands hidden " + hidden + ", FOV multiplier " + fov);
          }
        }
        case ALONG -> {
          if (hidden || Math.abs(fov - 0.1f) > 1e-4) {
            problems.add("expected the spyglass zoom along the use at the capture (FOV multiplier 0.1, hands drawn), hands hidden " + hidden + ", FOV multiplier " + fov);
          }
        }
        case SCOPE -> {
          if (hidden || fov >= 1 || fov < 0.4f) {
            problems.add("expected the scope zoom at the capture (FOV multiplier 0.4 to 1, hands drawn), hands hidden " + hidden + ", FOV multiplier " + fov);
          }
        }
        case NONE -> {
          if (hidden || fov != 1) {
            problems.add("expected no zoom at the capture, hands hidden " + hidden + ", FOV multiplier " + fov);
          }
        }
      }
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      int center = guiWidth / 2;
      try (NativeImage image = ctx.captureFrame()) {
        logGrid(image, name, NOT_WALL);
        // left and right of the crosshair (15 GUI pixels wide, centered) down to the hotbar row
        int left = pixels(ctx, image, 0, 0, center - 10, guiHeight - 24, name + ": left of the crosshair above the hotbar row", NOT_WALL);
        int right = pixels(ctx, image, center + 10, 0, guiWidth, guiHeight - 24, name + ": right of the crosshair above the hotbar row", NOT_WALL);
        int hotbar = brightPixels(ctx, image, center - 91, guiHeight - 22, center + 91, guiHeight, name + ": control, the hotbar");
        boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT;
        int main = rightHanded ? right : left, off = rightHanded ? left : right;
        TConstruct.LOG.info("{}: pixels not of the wall, main hand side {}, off hand side {}; hotbar {} bright; hands hidden {}, FOV multiplier {}", name, main, off, hotbar, hidden, fov);
        if (hotbar < MIN_HOTBAR_PIXELS) {
          problems.add("control, the hotbar is not drawn (" + hotbar + " bright pixels, expected at least " + MIN_HOTBAR_PIXELS + "), the frame proves nothing");
        } else if (zoom == ZoomAtCapture.SPYGLASS) {
          if (main > 0 || off > 0) {
            problems.add("the hands show while zooming: " + main + " pixels not of the wall at the main hand side, " + off + " at the off hand side, expected none "
                         + "(the zoom modifier must hide both hands while it zooms, keyed on the zoom state, as vanilla's spyglass)");
          }
        } else {
          if (main < MIN_HAND_PIXELS) {
            problems.add("the main hand does not show (" + main + " pixels not of the wall, expected at least " + MIN_HAND_PIXELS + ")"
                         + (zoom == ZoomAtCapture.ALONG ? ": a zoom riding along another use must leave the hands drawn" : ""));
          }
          if (!player.getOffhandItem().isEmpty() && off < MIN_HAND_PIXELS) {
            problems.add("the off hand does not show (" + off + " pixels not of the wall, expected at least " + MIN_HAND_PIXELS + ")");
          }
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      NeoForge.EVENT_BUS.unregister(stopper);
      if (input.helmet()) {
        helmetKey(ctx).setDown(false);
        // the keybind handler stops the helmet zoom on the next tick if the helmet is still worn; stop it now so it cannot leak into the next scenario
        if (ZoomModule.isSpyglassZooming(ctx.player())) {
          InteractionHandler.stopArmorInteract(ctx.player(), EquipmentSlot.HEAD);
        }
      }
      super.cleanup(ctx);
      // a zoom state still there (its item already gone, so neither the keybind nor the use stop above reached the zoom modifier, as when a removed
      // or replaced variant fails) would leak into every later scenario: stop it through the zoom modifier's own stop hook, which needs no item
      LocalPlayer player = ctx.player();
      if (ZoomModule.isSpyglassZooming(player) || fov(player) != 1) {
        ToolStack zoomTool = ToolStack.from(pickaxe(true));
        ZoomModule.SPYGLASS.stopInteract(zoomTool, zoomTool.getModifier(ModifierIds.zoom), player, EquipmentSlot.HEAD);
      }
    }
  }

  /**
   * The throwing modifier's use animation: since 1.21.11 {@code TRIDENT} (1.21.11 renamed the trident hold from {@code SPEAR} and gave {@code SPEAR}
   * to the kinetic spear jab; from the 1.21.11 port to the post-M8 patch throwing tools used the jab). In front of a black wall the player charges a
   * javelin (use key down).
   * <ul>
   *   <li>Third person: {@code AvatarRenderer#getArmPose} gives {@code THROW_TRIDENT} (the jab gave {@code SPEAR}).</li>
   *   <li>The {@code tconstruct:charging} item model property is 1.75, the throwing state. A property contract only: no item model consumes it yet
   *   (since the 1.21.4 item model rework the generated {@code assets/tconstruct/items/*.json} dispatch on {@code tconstruct:broken} alone), so the
   *   javelin shows no throwing model; checked so the value is right once the item model dispatch is restored.</li>
   *   <li>First person: Tinkers' item extension draws upstream's throw pose, the tool turned 90 degrees up instead of vanilla's 55 (for a diagonal
   *   tool), its charge scaled by the draw time; with the animation left to vanilla (the extension's case not following the rename) the javelin is
   *   drawn in vanilla's trident pose instead.</li>
   * </ul>
   */
  private static class ThrowUsePoseScenario extends UsePoseScenario {
    /** Least javelin pixels at the top right (the control), and most allowed at the right of the view below it, where vanilla's pose draws it */
    private static final int MIN_TOP_PIXELS = 3000, MAX_MIDDLE_PIXELS = 1000;

    ThrowUsePoseScenario() {
      super("throw_use_pose", SITE.offset(470, 0, 0));
    }

    @Override
    protected ItemStack createStack() {
      return ToolStack.createTool(TinkerTools.javelin.get(), TinkerTools.javelin.get().getToolDefinition(), MaterialNBT.of(
        MaterialVariant.of(MaterialIds.iron, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.wood, ""), MaterialVariant.of(MaterialIds.wood, ""))).createStack();
    }

    @Override
    public void close(UiTestContext ctx) {
      // the animation is checked with the rest below, so the old animation lists every problem it causes
      ItemUseAnimation animation = ctx.player().getUseItem().getUseAnimation();
      LocalPlayer player = assertUsing(ctx, TinkerTools.javelin.get(), animation);
      List<String> problems = new ArrayList<>();
      if (animation != ItemUseAnimation.TRIDENT) {
        problems.add("use animation " + animation + ", expected TRIDENT");
      }
      ArmPose pose = thirdPersonPose(player, player.getMainArm());
      if (pose != ArmPose.THROW_TRIDENT) {
        problems.add("third person arm pose " + pose + ", expected THROW_TRIDENT");
      }
      // property contract, consumed once the item model dispatch is restored (no item model reads tconstruct:charging since 1.21.4)
      float charging = new TinkerItemProperties.Charging().get(player.getUseItem(), ctx.mc().level, player, 0);
      if (charging != 1.75f) {
        problems.add("tconstruct:charging is " + charging + ", expected 1.75 (throwing)");
      }
      try (NativeImage image = ctx.captureFrame()) {
        logGrid(image, name, NOT_WALL);
        // measured: upstream's pose holds the javelin up across the top right corner (about 7800 pixels there, 0 below); vanilla's trident pose brings
        // its handle down the right of the view (about 6600 at the top right and 22 200 below)
        int top = RenderPathScenarios.regionStats(image, new float[] {9 / 16f, 0, 1, 5 / 16f}, name + ": control, top right (javelin drawn)", NOT_WALL).matching();
        int middle = RenderPathScenarios.regionStats(image, new float[] {9 / 16f, 5 / 16f, 1, 3 / 4f}, name + ": right of the view, middle (vanilla's trident pose)", NOT_WALL).matching();
        if (top < MIN_TOP_PIXELS) {
          problems.add("control, the javelin does not show at the top right (" + top + " pixels, expected at least " + MIN_TOP_PIXELS + ")");
        } else if (middle > MAX_MIDDLE_PIXELS) {
          problems.add("first person, the javelin is drawn in vanilla's trident pose (" + middle + " pixels at the right of the view, at most " + MAX_MIDDLE_PIXELS
                       + " allowed): the Tinkers item client extension must draw TRIDENT in upstream's throw pose");
        }
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }
  }

  /**
   * First person, in front of a black wall: the player eats a pickaxe with the tasty modifier. Tinkers' item extension draws the eating pose,
   * vanilla's as well, from the use ticks and the use duration of the hand in the extracted player state: the tool comes to the middle of the view.
   */
  private static class EatUsePoseScenario extends UsePoseScenario {
    /** Least pickaxe pixels in the middle of the view */
    private static final int MIN_MIDDLE_PIXELS = 3000;

    EatUsePoseScenario() {
      super("eat_use_pose", SITE.offset(740, 0, 0));
    }

    @Override
    protected ItemStack createStack() {
      return modifiable(TinkerTools.pickaxe.get(), List.of(ModifierIds.tasty), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood);
    }

    @Override
    public int settleTicks() {
      return 8; // half of the 16 ticks a bite takes
    }

    @Override
    public void close(UiTestContext ctx) {
      assertUsing(ctx, TinkerTools.pickaxe.get(), ItemUseAnimation.EAT);
      try (NativeImage image = ctx.captureFrame()) {
        logGrid(image, name, NOT_WALL);
        int middle = RenderPathScenarios.regionStats(image, new float[] {3 / 8f, 1 / 4f, 5 / 8f, 7 / 8f}, name + ": middle of the view (eating pose)", NOT_WALL).matching();
        if (middle < MIN_MIDDLE_PIXELS) {
          throw new IllegalStateException(name + ": the eaten pickaxe is not in the middle of the view (" + middle + " pixels, expected at least " + MIN_MIDDLE_PIXELS
                                          + "): the Tinkers item client extension must draw EAT from the use duration of the hand that eats");
        }
      }
    }
  }

  /**
   * First person, in front of a black wall: nothing held, and a chestplate with the shears modifier, which shows the empty off hand arm
   * ({@code ModifierClientEvents#renderHand}). The arm must show at the left of the view like the vanilla main arm at the right, the control.
   */
  private static class EmptyOffhandArmScenario implements UiTestScenario {
    private static final String NAME = "empty_offhand_arm";
    private final BlockPos pos = SITE.offset(750, 0, 0);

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
      ctx.clearInventory();
      ctx.runOnServer(() -> ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst()
        .setItemSlot(EquipmentSlot.CHEST, modifiable(TinkerTools.plateArmor.get(ArmorType.CHESTPLATE), List.of(ModifierIds.shears), MaterialIds.iron, MaterialIds.iron)));
    }

    @Override
    public int prepareSettleTicks() {
      return 40;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public void close(UiTestContext ctx) {
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth(), guiHeight = ctx.mc().getWindow().getGuiScaledHeight();
      try (NativeImage image = ctx.captureFrame()) {
        logGrid(image, NAME, NOT_WALL);
        int left = pixels(ctx, image, 0, 0, guiWidth / 2 - 10, guiHeight - 42, NAME + ": off hand side above the hotbar", NOT_WALL);
        int right = pixels(ctx, image, guiWidth / 2 + 10, 0, guiWidth, guiHeight - 42, NAME + ": control, main hand side above the hotbar", NOT_WALL);
        if (right < ZoomHandsScenario.MIN_HAND_PIXELS || left < ZoomHandsScenario.MIN_HAND_PIXELS) {
          throw new IllegalStateException(NAME + ": expected both empty arms, found " + left + " pixels at the off hand side and " + right + " at the main hand side (control), at least "
                                          + ZoomHandsScenario.MIN_HAND_PIXELS + " each");
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.clearInventory();
    }
  }

  /** Use state of a {@link UseStateModelScenario}: the tool, how the scenario reaches the state, and where the state model differs from the idle one */
  enum UseState {
    /** Longbow drawn (use key held): the pulling models change the limb and bowstring textures, so the hotbar icon differs */
    BOW_PULLING("use_model_bow_pulling", 620, ItemDisplayContext.GUI, CameraType.FIRST_PERSON, ItemUseAnimation.BOW),
    /** Crossbow loaded with an arrow (nothing used): the loaded model is the fully pulled one, so the hotbar icon differs */
    CROSSBOW_LOADED("use_model_crossbow_loaded", 630, ItemDisplayContext.GUI, CameraType.FIRST_PERSON, null),
    /** Fishing rod cast (one use click): the cast model changes the string and hook textures, so the hotbar icon differs */
    ROD_CAST("use_model_fishing_rod_cast", 640, ItemDisplayContext.GUI, CameraType.FIRST_PERSON, null),
    /** Plate shield blocking (use key held): the blocking model only changes the first person display transform */
    SHIELD_BLOCKING("use_model_shield_blocking", 650, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, CameraType.FIRST_PERSON, ItemUseAnimation.BLOCK),
    /** Javelin charging a throw (use key held): the throwing model only changes the third person display transform */
    JAVELIN_THROWING("use_model_javelin_throwing", 660, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, CameraType.THIRD_PERSON_BACK, ItemUseAnimation.TRIDENT);

    final String id;
    final int offset;
    /** Display context in which the state model differs from the idle one */
    final ItemDisplayContext context;
    final CameraType camera;
    /** Use animation while in the state, null when the state is not a use */
    @Nullable
    final ItemUseAnimation animation;

    UseState(String id, int offset, ItemDisplayContext context, CameraType camera, @Nullable ItemUseAnimation animation) {
      this.id = id;
      this.offset = offset;
      this.context = context;
      this.camera = camera;
      this.animation = animation;
    }

    /** Whether the state model differs in the hotbar icon (textures), else only in the hand (display transform) */
    boolean guiVisible() {
      return context == ItemDisplayContext.GUI;
    }
  }

  /**
   * Tool item models dispatch on use states (3.18.2; from 1.21.4 to 3.18.1 the generated item definitions only dispatched on {@code tconstruct:broken},
   * so the pulling, loaded, cast, blocking and throwing models never showed). In front of a black wall the player holds the tool in hotbar slot 0 and
   * puts it in the use state; slots 1 and 2 hold idle copies of it (not used, not the cast rod, not loaded).
   * <ul>
   *   <li>Model: the render state the game's item model resolver builds for the used stack, in the state's display context, must differ from the one
   *   of the idle copy (model identity; for display transform states also the transformed model bounds). Control: the two idle copies resolve
   *   alike.</li>
   *   <li>Pixels, texture states (bow, crossbow, rod): the hotbar draws each stack with the player as its owner, so the icon of slot 0 must differ
   *   from slot 1's. Control: slots 1 and 2 are equal and slot 1 shows an icon (differs from the empty slot 8).</li>
   *   <li>Pixels, display states (shield first person, javelin third person from behind): the calibrated region of the frame where the state model
   *   draws the item, with a control region where the item shows in both models.</li>
   * </ul>
   */
  private static class UseStateModelScenario extends UsePoseScenario {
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
        case BOW_PULLING -> modifiable(TinkerTools.longbow.get(), List.of(), MaterialIds.wood, MaterialIds.wood, MaterialIds.wood, MaterialIds.string);
        case CROSSBOW_LOADED -> modifiable(TinkerTools.crossbow.get(), List.of(), MaterialIds.wood, MaterialIds.wood, MaterialIds.string);
        // copper hook, not iron: iron's magnetic trait gives the player its effect on each tool use (the cast), whose particles drifted in front of
        // the camera and through the translucent hotbar slots (the idle copies' control failed by 9 pixels in some full runs)
        case ROD_CAST -> modifiable(TinkerTools.fishingRod.get(), List.of(), MaterialIds.wood, MaterialIds.string, MaterialIds.copper);
        case SHIELD_BLOCKING -> modifiable(TinkerTools.plateShield.get(), List.of(), MaterialIds.wood, MaterialIds.iron);
        case JAVELIN_THROWING -> modifiable(TinkerTools.javelin.get(), List.of(), MaterialIds.iron, MaterialIds.wood, MaterialIds.wood, MaterialIds.wood);
      };
    }

    @Override
    protected void addItems(Inventory inventory) {
      ItemStack tool = inventory.getItem(0);
      inventory.setItem(1, tool.copy());
      inventory.setItem(2, tool.copy());
      if (state == UseState.CROSSBOW_LOADED) {
        ToolStack loaded = ToolStack.copyFrom(tool);
        CompoundTag ammo = new CompoundTag();
        ammo.putString("id", "minecraft:arrow");
        ammo.putInt("count", 1);
        loaded.getPersistentData().put(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO, ammo);
        inventory.setItem(0, loaded.createStack());
      } else if (state == UseState.BOW_PULLING) {
        inventory.setItem(3, new ItemStack(Items.ARROW, 64));
      }
    }

    @Override
    public void prepare(UiTestContext ctx) {
      super.prepare(ctx);
      // the hotbar slot backgrounds are translucent: effect particles another scenario left around the player showed through slot 1 only
      clearEffects(ctx);
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
      ctx.mc().particleEngine.clearParticles();
      ctx.mc().options.setCameraType(state.camera);
      if (state == UseState.JAVELIN_THROWING) {
        // a standing player never turns its body (LivingEntity#tickHeadTurn), it only clamps it to 50 degrees of the head (15 while blocking,
        // Player#getMaxHeadRotationRelativeToBody), so the teleport kept whatever offset was left before: 50 degrees run alone, 8 after the shield
        // scenario. The frame then depended on the order (the javelin's head showed up to 184 pixels right of the hand): face the body forward
        LocalPlayer player = ctx.player();
        TConstruct.LOG.info("{}: body yaw {} degrees off the head before aligning", name, Mth.wrapDegrees(player.yBodyRot - player.getYRot()));
        player.yBodyRot = player.yBodyRotO = player.yHeadRot = player.yHeadRotO = player.getYRot();
      }
      if (state.animation != null) {
        // held: the game starts using the tool and keeps using it while the key is down
        ctx.mc().options.keyUse.setDown(true);
      } else if (state == UseState.ROD_CAST) {
        // one click: a held key would reel the bobber back in and cast again
        KeyMapping.click(ctx.mc().options.keyUse.getKey());
      }
    }

    @Override
    public int settleTicks() {
      // the longbow reaches its second pulling stage, the bobber flies out and settles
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
      // Hud#extractItemHotbar: x = screen center - 90 + slot * 20 + 2, y = GUI height - 19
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

    /**
     * Problem with a display state frame, else null: the control region must show the item (at least {@code minControl} pixels not of the wall),
     * the state region must have at least ({@code atLeast}) or at most {@code limit} pixels matching {@code test}
     */
    @Nullable
    private String displayProblem(NativeImage image, float[] region, String regionName, IntPredicate test, int limit, boolean atLeast, float[] control, String controlName, int minControl) {
      int controlPixels = RenderPathScenarios.regionStats(image, control, name + ": control, " + controlName, NOT_WALL).matching();
      if (controlPixels < minControl) {
        return "control, the item does not show " + controlName + " (" + controlPixels + " pixels, at least " + minControl + ")";
      }
      int pixels = RenderPathScenarios.regionStats(image, region, name + ": " + regionName, test).matching();
      if (atLeast ? pixels < limit : pixels > limit) {
        return "the " + state.name().toLowerCase(Locale.ROOT) + " frame has the idle model's display: " + pixels + " pixels " + regionName + ", "
               + (atLeast ? "at least " : "at most ") + limit + " expected";
      }
      return null;
    }

    /** Problem if the player is not in the use state, else null */
    @Nullable
    private String stateProblem(UiTestContext ctx, LocalPlayer player) {
      return switch (state) {
        case BOW_PULLING, SHIELD_BLOCKING, JAVELIN_THROWING -> {
          assertUsing(ctx, player.getInventory().getItem(0).getItem(), Objects.requireNonNull(state.animation));
          yield null;
        }
        case CROSSBOW_LOADED -> new TinkerItemProperties.Ammo().get(player.getMainHandItem(), ctx.mc().level, player, 0) == 1 ? null
          : "the crossbow in the main hand is not loaded with an arrow on the client (tconstruct:ammo is not 1)";
        case ROD_CAST -> player.fishing != null ? null : "the player is not fishing (no bobber on the client after the use click)";
      };
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      List<String> problems = new ArrayList<>();
      String stateProblem = stateProblem(ctx, player);
      if (stateProblem != null) {
        throw new IllegalStateException(name + ": " + stateProblem);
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
      if (!state.guiVisible() && usedState.getModelBoundingBox().equals(idleState.getModelBoundingBox())) {
        problems.add("the " + state.name().toLowerCase(Locale.ROOT) + " model has the idle display transform in " + state.context + " (bounds "
                     + usedState.getModelBoundingBox() + ")");
      }
      // pixels
      try (NativeImage image = ctx.captureFrame()) {
        if (state.guiVisible()) {
          int used0 = iconDifference(ctx, image, 0, 1), idle12 = iconDifference(ctx, image, 1, 2), icon = iconDifference(ctx, image, 1, 8);
          TConstruct.LOG.info("{}: hotbar icon differences: used vs idle {}, idle vs idle {}, idle vs empty {}", name, used0, idle12, icon);
          if (icon < MIN_ICON_PIXELS || idle12 > 2) {
            problems.add("control, hotbar slots 1 and 2 must show the same icon (" + idle12 + " pixels differ, at most 2) and slot 1 an icon (" + icon
                         + " pixels against the empty slot 8, at least " + MIN_ICON_PIXELS + ")");
          } else if (used0 < MIN_ICON_DIFFERENCE) {
            problems.add("the hotbar icon of the " + state.name().toLowerCase(Locale.ROOT) + " stack is the idle icon (" + used0 + " pixels differ from slot 1, at least "
                         + MIN_ICON_DIFFERENCE + " expected)");
          }
        } else {
          logGrid(image, name, NOT_WALL);
          String problem = state == UseState.SHIELD_BLOCKING
            // measured (pixels not of the wall): the blocking model raises the plate shield to the middle of the view (about 18 000 there, about 100
            // with the idle model); both draw it at the right of the lower half (about 77 000)
            ? displayProblem(image, new float[] {3 / 8f, 1 / 4f, 7 / 8f, 1 / 2f}, "middle of the view (blocking display)", NOT_WALL, 6000, true,
                             new float[] {3 / 4f, 1 / 2f, 1, 1}, "right of the lower half (shield drawn)", 30000)
            // measured from behind, body facing forward (see open), run alone and after the shield: the idle model points the javelin's iron head
            // up above the raised hand (209 to 263 grey pixels), the throwing model points it away from the camera, only the wooden handle shows
            // above the hand (0 grey pixels); the item shows above the hand in both (184 to 290 pixels not of the wall with the throwing model, 344
            // to 566 with the idle one; the edge of the hair takes about 40). Limits at about half the lowest measure
            : displayProblem(image, new float[] {0.51f, 0.34f, 0.57f, 0.465f}, "above the raised hand (iron javelin head pointing up)", IRON_GREY, 100, false,
                             new float[] {0.52f, 0.38f, 0.55f, 0.46f}, "above the raised hand (javelin drawn)", 100);
          if (problem != null) {
            problems.add(problem);
          }
        }
      }
      if (!problems.isEmpty()) {
        // what was around the player (particles, entities, effects behind the translucent hotbar slots) is in the suite's state dump, <id>.fail.txt
        throw new IllegalStateException(name + ": " + String.join("; ", problems));
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
      super.cleanup(ctx);
    }
  }

  /**
   * No menu: {@code ToolDataOwnership#canOwnOnThisThread} is true on the client thread (where the scenarios run) and false on a new thread. Its client
   * thread came from {@code FMLClientSetupEvent#enqueueWork} from M5 to the post-M8 review, which runs on FML's {@code modloading-sync-worker}, so every
   * client-side tool write went into a detached copy (the local player used interaction tools with 0 ticks left, see {@link UsePoseScenario}).
   */
  private static class ToolDataClientThreadScenario implements UiTestScenario {
    private static final String NAME = "tool_data_client_thread";

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD);
    }

    @Override
    public void prepare(UiTestContext ctx) {}

    @Override
    public int prepareSettleTicks() {
      return 1;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 2;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!ctx.mc().isSameThread()) {
        throw new IllegalStateException(NAME + ": the scenario does not run on the client thread (" + Thread.currentThread().getName() + "), the check proves nothing");
      }
      List<String> problems = new ArrayList<>();
      if (!ToolDataOwnership.canOwnOnThisThread()) {
        problems.add("tools may not give stacks their own data on the client thread " + Thread.currentThread().getName());
      }
      AtomicBoolean other = new AtomicBoolean(true);
      Thread thread = new Thread(() -> other.set(ToolDataOwnership.canOwnOnThisThread()), "uitest-tool-data-thread");
      thread.start();
      try {
        thread.join(5000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException(NAME + ": interrupted waiting for the other thread", e);
      }
      if (thread.isAlive()) {
        problems.add("the other thread did not finish");
      } else if (other.get()) {
        problems.add("tools may give stacks their own data on a new thread");
      }
      if (!problems.isEmpty()) {
        throw new IllegalStateException(NAME + ": " + String.join("; ", problems) + " (ToolDataOwnership client thread set from the wrong thread?)");
      }
    }
  }
}
