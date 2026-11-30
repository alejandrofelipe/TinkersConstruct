package slimeknights.tconstruct.tools.modules;

import lombok.Getter;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemUseAnimation;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.loadable.mapping.SimpleRecordLoadable;
import slimeknights.mantle.data.loadable.primitive.EnumLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.armor.EquipmentChangeModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.hook.interaction.KeybindInteractModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.UsingToolModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.ModifierModule;
import slimeknights.tconstruct.library.module.ModuleHook;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability.ComputableDataKey;
import slimeknights.tconstruct.library.tools.capability.TinkerDataKeys;
import slimeknights.tconstruct.library.tools.context.EquipmentChangeContext;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared logic for {@link slimeknights.tconstruct.tools.data.ModifierIds#scope} and {@link slimeknights.tconstruct.tools.data.ModifierIds#zoom}.
 * TODO 1.21: move to {@link slimeknights.tconstruct.tools.modules.interaction}
 */
public enum ZoomModule implements ModifierModule, GeneralInteractionModifierHook, KeybindInteractModifierHook, UsingToolModifierHook, EquipmentChangeModifierHook {
  SPYGLASS(ModifierHooks.GENERAL_INTERACT, ModifierHooks.TOOL_USING, ModifierHooks.EQUIPMENT_CHANGE, ModifierHooks.ARMOR_INTERACT) {
    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity living, int useDuration, int timeLeft, ModifierEntry activeModifier) {
      // running on first usage tick means zoom will work if another modifier clicks as well
      if (timeLeft == useDuration) {
        living.playSound(SoundEvents.SPYGLASS_USE, 1.0F, 1.0F);
        if (living.level().isClientSide()) {
          // the hands hide only when zooming is the action (this modifier started the use), not when the zoom rides along another use
          // (drawing a bow, charging a throw, blocking, eating). Compared by modifier id, so it cannot tell modules of one modifier apart, see
          // startSpyglassZoom
          startSpyglassZoom(modifier, living, modifier.getId().equals(activeModifier.getId()));
        }
      }
    }
  },
  SCOPE(ModifierHooks.GENERAL_INTERACT, ModifierHooks.TOOL_USING, ModifierHooks.EQUIPMENT_CHANGE) {
    @Override
    public void onUsingTick(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int useDuration, int timeLeft, ModifierEntry activeModifier) {
      if (entity.level().isClientSide()) {
        int useTime = useDuration - timeLeft;
        if (useTime > 0) {
          float drawTime = tool.getPersistentData().getInt(GeneralInteractionModifierHook.KEY_DRAWTIME);
          if (drawTime <= 0) {
            drawTime = 20;
          }
          float fov = 1 - (0.6f * Math.min(useTime / drawTime, 1));
          setZoom(modifier, entity, fov);
        }
      }
    }
  };

  /** Loader instance */
  public static final RecordLoadable<ZoomModule> LOADER = new SimpleRecordLoadable<>(new EnumLoadable<>(ZoomModule.class), "style", null, false);

  @Getter
  private final List<ModuleHook<?>> defaultHooks;

  @SafeVarargs
  ZoomModule(ModuleHook<? super ZoomModule>... hooks) {
    defaultHooks = List.of(hooks);
  }

  @Override
  public Integer getPriority() {
    return 10; // just let everyone else go first
  }

  @Override
  public RecordLoadable<ZoomModule> getLoader() {
    return LOADER;
  }


  /* Helpers */

  /**
   * Modifiers zooming {@link #SPYGLASS} style on the entity as the action itself, client side: a tool use the zoom modifier started (right click), or
   * the helmet keybind; not a zoom riding along another use (drawing a bow, charging a throw, blocking, eating), which narrows the FOV the same but
   * leaves the hands drawn. Set together with the {@link TinkerDataKeys#FOV_MODIFIER} entry, cleared with it on every stop path. While any is, first
   * person rendering of both hands is skipped ({@code ModifierClientEvents#renderHand}), as vanilla does while scoping with a spyglass
   * ({@code Player#isScoping}). The tinker data lives on the entity, so a new local player (respawn, dimension change, relog) starts without it.
   */
  private static final ComputableDataKey<Set<Identifier>> SPYGLASS_ZOOM = TConstruct.createKey("spyglass_zoom", HashSet::new);

  /**
   * Whether the entity is zooming {@link #SPYGLASS} style as the action itself (a tool use the zoom modifier started, or the helmet keybind), client
   * side. Only meaningful for the local player, the only entity read ({@code Minecraft.player} in {@code ModifierClientEvents#renderHand}): a remote
   * player may carry stale entries, as its stop hooks need not run on this client.
   */
  public static boolean isSpyglassZooming(LivingEntity living) {
    TinkerDataCapability.Holder data = living.getCapability(TinkerDataCapability.CAPABILITY);
    if (data != null) {
      Set<Identifier> zooming = data.get(SPYGLASS_ZOOM);
      return zooming != null && !zooming.isEmpty();
    }
    return false;
  }

  /** Sets the zoom FOV multiplier */
  private static void setZoom(ModifierEntry modifier, LivingEntity living, float amount) {
    TinkerDataCapability.Holder data = living.getCapability(TinkerDataCapability.CAPABILITY);
    if (data != null) {
      data.computeIfAbsent(TinkerDataKeys.FOV_MODIFIER).set(modifier.getId().getLocation(), amount);
    }
  }

  /**
   * Starts spyglass style zooming: the 10x zoom, and if zooming is the action itself, the hands hidden while it lasts.
   * <p>
   * From a tool use, "the action itself" means the active modifier has the zoom modifier's id. That comparison does not distinguish two modules on
   * the same modifier id: a modifier (a datapack's) carrying {@link #SPYGLASS} next to another interaction module (throwing, blocking, a bow-like
   * draw) is its own active modifier whichever of its modules started the use, so its zoom always counts as the action and hides the hands, even
   * when the other module's use is the one under way. The Tinkers {@code zoom} modifier has only this module, so it is not affected.
   */
  private static void startSpyglassZoom(ModifierEntry modifier, LivingEntity living, boolean hideHands) {
    setZoom(modifier, living, 0.1f);
    if (hideHands) {
      TinkerDataCapability.Holder data = living.getCapability(TinkerDataCapability.CAPABILITY);
      if (data != null) {
        data.computeIfAbsent(SPYGLASS_ZOOM).add(modifier.getId().getLocation());
      }
    }
  }

  /** Stops zooming */
  private static void stopZoom(ModifierEntry modifier, TinkerDataCapability.@Nullable Holder tinkerData) {
    if (tinkerData != null) {
      Identifier id = modifier.getId().getLocation();
      tinkerData.computeIfAbsent(TinkerDataKeys.FOV_MODIFIER).remove(id);
      Set<Identifier> spyglass = tinkerData.get(SPYGLASS_ZOOM);
      if (spyglass != null) {
        spyglass.remove(id);
      }
    }
  }

  /** Stops zooming */
  private static void stopZoom(ModifierEntry modifier, LivingEntity entity) {
    stopZoom(modifier, entity.getCapability(TinkerDataCapability.CAPABILITY));
  }


  /* Start zooming */

  @Override
  public InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
    if (source == InteractionSource.RIGHT_CLICK) {
      GeneralInteractionModifierHook.startUsing(tool, modifier.getId(), player, hand);
      return InteractionResult.CONSUME;
    }
    return InteractionResult.PASS;
  }

  @Override
  public boolean startInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot, TooltipKey keyModifier) {
    player.playSound(SoundEvents.SPYGLASS_USE, 1.0F, 1.0F);
    if (player.level().isClientSide()) {
      // TODO: consider allowing scope on helmets, is that even useful?
      startSpyglassZoom(modifier, player, true);
    }
    return true;
  }


  /* Zoom properties, only used if zooming starting the interaction */

  @Override
  public ItemUseAnimation getUseAction(IToolStackView tool, ModifierEntry modifier) {
    return ModifierUtil.blockWhileCharging(tool, ItemUseAnimation.SPYGLASS);
  }

  @Override
  public int getUseDuration(IToolStackView tool, ModifierEntry modifier) {
    return 1200;
  }


  /* Stop zooming */

  @Override
  public void stopInteract(IToolStackView tool, ModifierEntry modifier, Player player, EquipmentSlot slot) {
    player.playSound(SoundEvents.SPYGLASS_STOP_USING, 1.0F, 1.0F);
    if (player.level().isClientSide()) {
      stopZoom(modifier, player);
    }
  }

  @Override
  public void afterStopUsing(IToolStackView tool, ModifierEntry modifier, LivingEntity entity, int useDuration, int timeLeft, ModifierEntry activeModifier) {
    entity.playSound(SoundEvents.SPYGLASS_STOP_USING, 1.0F, 1.0F);
    if (entity.level().isClientSide()) {
      stopZoom(modifier, entity);
    }
  }

  @Override
  public void onUnequip(IToolStackView tool, ModifierEntry modifier, EquipmentChangeContext context) {
    if (context.getEntity().level().isClientSide()) {
      IToolStackView replacement = context.getReplacementTool();
      if (replacement == null || replacement.getModifierLevel(modifier.getModifier()) == 0) {
        stopZoom(modifier, context.getTinkerData());
      }
    }
  }
}
