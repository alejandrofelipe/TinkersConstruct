package slimeknights.tconstruct.tools;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import slimeknights.mantle.client.ResourceColorManager;
import slimeknights.mantle.client.SafeClientAccess;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.mantle.data.listener.ISafeManagerReloadListener;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.ClientEventBase;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.common.network.TinkerNetwork;
import slimeknights.tconstruct.library.client.armor.ArmorModelManager;
import slimeknights.tconstruct.library.client.armor.TinkerArmorLayer;
import slimeknights.tconstruct.library.client.armor.texture.TrimArmorTextureSupplier;
import slimeknights.tconstruct.library.client.book.content.AbstractMaterialContent;
import slimeknights.tconstruct.library.client.materials.MaterialTooltipCache;
import slimeknights.tconstruct.library.client.model.DynamicTextureLoader;
import slimeknights.tconstruct.library.client.model.FluidContainerModel;
import slimeknights.tconstruct.library.client.model.TinkerItemProperties;
import slimeknights.tconstruct.library.client.model.tools.MaterialBlockModel;
import slimeknights.tconstruct.library.client.model.tools.MaterialModel;
import slimeknights.tconstruct.library.client.model.tools.ToolModel;
import slimeknights.tconstruct.library.client.modifiers.DyedModifierModel;
import slimeknights.tconstruct.library.client.modifiers.FluidModifierModel;
import slimeknights.tconstruct.library.client.modifiers.MaterialModifierModel;
import slimeknights.tconstruct.library.client.modifiers.ModifierModelManager;
import slimeknights.tconstruct.library.client.modifiers.ModifierModelManager.ModifierModelRegistrationEvent;
import slimeknights.tconstruct.library.client.modifiers.ModifierModelMapManager;
import slimeknights.tconstruct.library.client.modifiers.NormalModifierModel;
import slimeknights.tconstruct.library.client.modifiers.PotionModifierModel;
import slimeknights.tconstruct.library.client.modifiers.TankModifierModel;
import slimeknights.tconstruct.library.client.modifiers.TrimModifierModel;
import slimeknights.tconstruct.library.client.particle.AttackParticle;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.modules.technical.ArmorStatModule;
import slimeknights.tconstruct.library.tools.capability.TinkerDataKeys;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.item.armor.MultilayerArmorItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableLauncherItem;
import slimeknights.tconstruct.library.tools.nbt.ToolDataOwnership;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.library.utils.HarvestTiers;
import slimeknights.tconstruct.library.utils.Util;
import slimeknights.tconstruct.shared.TinkerAttributes;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.tools.client.CrystalshotRenderer;
import slimeknights.tconstruct.tools.client.FluidEffectProjectileRenderer;
import slimeknights.tconstruct.tools.client.OverslimeModifierModel;
import slimeknights.tconstruct.tools.client.ShieldBannerModifierSpriteSource;
import slimeknights.tconstruct.tools.client.SlimeskullArmorModel;
import slimeknights.tconstruct.tools.client.ToolContainerScreen;
import slimeknights.tconstruct.tools.client.material.CombatFishingHookRenderer;
import slimeknights.tconstruct.tools.client.material.ThrownShurikenRenderer;
import slimeknights.tconstruct.tools.client.material.ThrownToolRenderer;
import slimeknights.tconstruct.tools.item.ModifierCrystalItem;
import slimeknights.tconstruct.tools.item.SlimeskullItem;
import slimeknights.tconstruct.tools.logic.DoubleJumpHandler;
import slimeknights.tconstruct.tools.logic.InteractionHandler;
import slimeknights.tconstruct.tools.modules.ranged.ammo.SmashingModule;
import slimeknights.tconstruct.tools.network.TinkerControlPacket;

import java.util.function.Consumer;

import static slimeknights.tconstruct.TConstruct.getResource;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT)
public class ToolClientEvents extends ClientEventBase {
  /** 1.21.9: key mapping categories are records registered through {@link RegisterKeyMappingsEvent#registerCategory}; label key {@code key.category.tconstruct.main} */
  private static final KeyMapping.Category KEY_CATEGORY = new KeyMapping.Category(TConstruct.getResource("main"));
  /** Keybinding for interacting using a helmet */
  private static final KeyMapping HELMET_INTERACT = new KeyMapping(TConstruct.makeTranslationKey("key", "helmet_interact"), KeyConflictContext.IN_GAME, InputConstants.getKey("key.keyboard.z"), KEY_CATEGORY);
  /** Keybinding for interacting using leggings */
  private static final KeyMapping LEGGINGS_INTERACT = new KeyMapping(TConstruct.makeTranslationKey("key", "leggings_interact"), KeyConflictContext.IN_GAME, InputConstants.getKey("key.keyboard.i"), KEY_CATEGORY);

  /** Listener to clear modifier cache */
  private static final ISafeManagerReloadListener MODIFIER_RELOAD_LISTENER = manager -> {
    ModifierManager.INSTANCE.getAllValues().forEach(modifier -> modifier.clearCache(PackType.CLIENT_RESOURCES));
  };

  // PORT 1.21.4: RegisterClientReloadListenersEvent -> AddClientReloadListenersEvent; registerReloadListener(listener)
  // -> addListener(key, listener). MaterialTooltipCache/ArmorModelManager .init are ported in their own batches.
  @SubscribeEvent
  static void addResourceListener(AddClientReloadListenersEvent manager) {
    ModifierModelManager.init(manager);
    manager.addListener(getResource("modifier_model_map_manager"), ModifierModelMapManager.INSTANCE);
    MaterialTooltipCache.init(manager);
    DynamicTextureLoader.init(manager);
    manager.addListener(getResource("modifier_reload_listener"), MODIFIER_RELOAD_LISTENER);
    manager.addListener(getResource("slimeskull_armor_model"), SlimeskullArmorModel.RELOAD_LISTENER);
    manager.addListener(getResource("harvest_tiers"), HarvestTiers.RELOAD_LISTENER);
    ArmorModelManager.init(manager);
    manager.addListener(getResource("trim_armor_texture"), TrimArmorTextureSupplier.CACHE_INVALIDATOR);
  }

  @SubscribeEvent
  static void registerSpriteSources(RegisterSpriteSourcesEvent event) {
    ShieldBannerModifierSpriteSource.register(event);
  }

  // PORT 1.21.4: block models register on ModelEvent.RegisterLoaders (UnbakedModelLoader), item models on
  // RegisterItemModelsEvent (MapCodec). material/tool are now item-only; material_block is a block model with an item side.
  @SubscribeEvent
  static void registerBlockModelLoaders(ModelEvent.RegisterLoaders event) {
    event.register(getResource("material_block"), MaterialBlockModel.LOADER);
  }

  // 1.21.5: the block side of material_block (material from the block entity) is a block state model type
  @SubscribeEvent
  static void registerBlockStateModels(RegisterBlockStateModels event) {
    event.registerModel(getResource("material_block"), MaterialBlockModel.Unbaked.MAP_CODEC);
  }

  @SubscribeEvent
  static void registerItemModels(RegisterItemModelsEvent event) {
    event.register(getResource("material"), MaterialModel.Unbaked.MAP_CODEC);
    event.register(getResource("tool"), ToolModel.Unbaked.MAP_CODEC);
    event.register(getResource("material_block"), MaterialBlockModel.ItemUnbaked.MAP_CODEC);
  }

  @SubscribeEvent
  static void registerConditionalProperties(net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent event) {
    TinkerItemProperties.registerConditional(event);
  }

  @SubscribeEvent
  static void registerRangeProperties(net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent event) {
    TinkerItemProperties.registerRange(event);
  }

  @SubscribeEvent
  static void registerModifierModels(ModifierModelRegistrationEvent event) {
    event.registerModel(getResource("normal"), NormalModifierModel.UNBAKED_INSTANCE);
    event.registerModel(getResource("overslime"), OverslimeModifierModel.UNBAKED_INSTANCE);
    event.registerModel(getResource("fluid"), FluidModifierModel.UNBAKED_INSTANCE);
    event.registerModel(getResource("tank"), TankModifierModel.UNBAKED_INSTANCE);
    event.registerModel(getResource("material"), MaterialModifierModel.UNBAKED_INSTANCE);
    event.registerModel(getResource("dyed"), DyedModifierModel.UNBAKED_INSTANCE);
    // PORT 1.21.4: trim modifier model deferred to the armor/equipment batch (armor-trim API moved); re-add here then
    event.registerModel(getResource("potion"), PotionModifierModel.UNBAKED_INSTANCE);
    event.registerModel(getResource("smashing_fluid"), new FluidModifierModel.Unbaked(SmashingModule.TANK_HELPER));
  }

  @SubscribeEvent
  static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(TinkerTools.indestructibleItem.get(), ItemEntityRenderer::new);
    event.registerEntityRenderer(TinkerTools.crystalshotEntity.get(), CrystalshotRenderer::new);
    event.registerEntityRenderer(TinkerTools.fishingHook.get(), CombatFishingHookRenderer::new);
    // TODO: config option for vanilla style renderer?
    event.registerEntityRenderer(TinkerTools.materialArrow.get(), ThrownToolRenderer::new);
    event.registerEntityRenderer(TinkerTools.thrownShuriken.get(), ThrownShurikenRenderer::new);
    event.registerEntityRenderer(TinkerTools.thrownTool.get(), ThrownToolRenderer::new);
    event.registerEntityRenderer(TinkerModifiers.fluidSpitEntity.get(), FluidEffectProjectileRenderer::new);
    event.registerEntityRenderer(TinkerModifiers.fireball.get(), context -> new ThrownItemRenderer<>(context, 0.75f, true));
  }

  /** Adds the layer drawing worn Tinkers armor to every renderer with a vanilla armor layer */
  @SubscribeEvent
  static void addEntityLayers(EntityRenderersEvent.AddLayers event) {
    EntityModelSet models = event.getEntityModels();
    for (EntityType<?> type : event.getEntityTypes()) {
      EntityRenderer<?,?> renderer = event.getRenderer(type);
      TinkerArmorLayer.addTo(renderer, models);
    }
    for (PlayerModelType skin : event.getSkins()) {
      TinkerArmorLayer.addTo(event.getPlayerRenderer(skin), models);
      TinkerArmorLayer.addTo(event.getMannequinRenderer(skin), models);
    }
  }

  /**
   * 1.21.4: {@code IItemExtension#initializeClient} was removed, so register the client extensions of Tinkers items here: the worn armor renderers of
   * armor items, and the first person arm transforms of tools, launchers and the crossbow (its loaded arm pose too). The tool ones were never
   * registered from 1.21.4 to the post-M8 patch. Every Tinkers item class in the registry, whatever its namespace: JSON Things tools and armor
   * ({@code FlexItemTypes}) live in their pack's namespace and nothing else registers theirs. Lowest priority, after every mod's normal listeners
   * ({@code ModLoader#postEvent} runs each priority across all mods), so an addon registering its own extension for its item comes first and is
   * skipped here instead of failing as a duplicate.
   */
  @SubscribeEvent(priority = EventPriority.LOWEST)
  static void registerClientExtensions(RegisterClientExtensionsEvent event) {
    for (Item item : BuiltInRegistries.ITEM) {
      if (!event.isItemRegistered(item)) {
        if (item instanceof MultilayerArmorItem armor) {
          armor.initializeClient(extensions -> event.registerItem(extensions, item));
        } else if (item instanceof SlimeskullItem slimeskull) {
          slimeskull.initializeClient(extensions -> event.registerItem(extensions, item));
        } else if (item instanceof ModifiableItem tool) {
          tool.initializeClient(extensions -> event.registerItem(extensions, item));
        } else if (item instanceof ModifiableLauncherItem launcher) {
          launcher.initializeClient(extensions -> event.registerItem(extensions, item));
        }
      }
    }
    // MobEffect#initializeClient was removed too: the helmet charging icon with its charge bar, hidden in the inventory. Skipped if registered, like
    // the items above
    MobEffect helmetCharging = TinkerModifiers.helmetCharging.get();
    if (!event.isMobEffectRegistered(helmetCharging)) {
      TinkerModifiers.helmetCharging.get().initializeClient(extensions -> event.registerMobEffect(extensions, helmetCharging));
    }
  }

  @SubscribeEvent
  static void registerKeyBinding(RegisterKeyMappingsEvent event) {
    event.registerCategory(KEY_CATEGORY);
    event.register(HELMET_INTERACT);
    event.register(LEGGINGS_INTERACT);
  }

  @SubscribeEvent
  static void registerMenuScreens(final RegisterMenuScreensEvent event) {
    event.register(TinkerTools.toolContainer.get(), ToolContainerScreen::new);
  }

  @SubscribeEvent
  static void clientSetupEvent(FMLClientSetupEvent event) {
    NeoForge.EVENT_BUS.addListener(ToolClientEvents::handleKeyBindings);
    NeoForge.EVENT_BUS.addListener(ToolClientEvents::handleInput);
    // the render thread is the only client thread where tools may give stacks their own data, see ToolDataOwnership. Not from enqueueWork: that runs
    // on FML's modloading-sync-worker, so from M5 to the post-M8 review every client-side tool write (e.g. the active modifier when starting to use a
    // tool) went into a detached copy, and the local player started using interaction tools with 0 ticks left (no first person or F5 use pose)
    ToolDataOwnership.setClientThread(Minecraft.getInstance().getRunningThread());

    // keybinds
    event.enqueueWork(() -> {
      // fake ingot showing in the book is a little nicer than the repair kits
      AbstractMaterialContent.registerFallbackPart(TinkerToolParts.fakeIngot);
      AbstractMaterialContent.registerFallbackPart(TinkerToolParts.fakeStorageBlockItem);

      // properties
      // stone
      TinkerItemProperties.registerToolProperties(TinkerTools.pickaxe);
      TinkerItemProperties.registerToolProperties(TinkerTools.sledgeHammer);
      TinkerItemProperties.registerToolProperties(TinkerTools.veinHammer);
      // dirt
      TinkerItemProperties.registerToolProperties(TinkerTools.mattock);
      TinkerItemProperties.registerToolProperties(TinkerTools.pickadze);
      TinkerItemProperties.registerToolProperties(TinkerTools.excavator);
      // axe
      TinkerItemProperties.registerToolProperties(TinkerTools.handAxe);
      TinkerItemProperties.registerToolProperties(TinkerTools.broadAxe);
      // leaves
      TinkerItemProperties.registerToolProperties(TinkerTools.kama);
      TinkerItemProperties.registerToolProperties(TinkerTools.scythe);
      // sword
      TinkerItemProperties.registerToolProperties(TinkerTools.dagger);
      TinkerItemProperties.registerToolProperties(TinkerTools.sword);
      TinkerItemProperties.registerToolProperties(TinkerTools.cleaver);
      // bow
      TinkerItemProperties.registerCrossbowProperties(TinkerTools.crossbow);
      TinkerItemProperties.registerToolProperties(TinkerTools.longbow);
      TinkerItemProperties.registerToolProperties(TinkerTools.fishingRod);
      TinkerItemProperties.registerToolProperties(TinkerTools.javelin);
      // misc
      TinkerItemProperties.registerToolProperties(TinkerTools.flintAndBrick);
      TinkerItemProperties.registerToolProperties(TinkerTools.skyStaff);
      TinkerItemProperties.registerToolProperties(TinkerTools.earthStaff);
      TinkerItemProperties.registerToolProperties(TinkerTools.ichorStaff);
      TinkerItemProperties.registerToolProperties(TinkerTools.enderStaff);
      // ancient
      TinkerItemProperties.registerToolProperties(TinkerTools.meltingPan);
      TinkerItemProperties.registerCrossbowProperties(TinkerTools.warPick);
      TinkerItemProperties.registerToolProperties(TinkerTools.battlesign);
      TinkerItemProperties.registerToolProperties(TinkerTools.swasher);
      if (ModList.get().isLoaded("twilightforest")) {
        TinkerItemProperties.registerToolProperties(TinkerTools.minotaurAxe);
      }
      // armor
      TinkerItemProperties.registerToolProperties(TinkerTools.travelersShield);
      TinkerItemProperties.registerToolProperties(TinkerTools.plateShield);
      Consumer<Item> brokenConsumer = TinkerItemProperties::registerBrokenProperty;
      TinkerTools.travelersGear.forEach(brokenConsumer);
      TinkerTools.plateArmor.forEach(brokenConsumer);
      TinkerTools.slimesuit.forEach(brokenConsumer);
      TinkerItemProperties.registerToolProperties(TinkerTools.slimeWings);
    });
  }

  @SubscribeEvent
  static void registerParticleFactories(RegisterParticleProvidersEvent event) {
    ParticleResources.SpriteParticleRegistration<SimpleParticleType> factory = AttackParticle.Factory::new;
    event.registerSpriteSet(TinkerTools.hammerAttackParticle.get(), factory);
    event.registerSpriteSet(TinkerTools.axeAttackParticle.get(), factory);
    event.registerSpriteSet(TinkerTools.bonkAttackParticle.get(), factory);
  }

  // PORT 1.21.4: RegisterColorHandlersEvent.Item was removed; item tints now come from ItemTintSource entries in the
  // item JSON. Tool colors are baked into the quads (decision #2), so no tool color handlers are needed. The modifier
  // crystal's dynamic tint should move to a registered ItemTintSource referenced by its item model (deferred).

  // values to check if a key was being pressed last tick, safe as a static value as we only care about a single player client side
  /** If true, we were jumping last tick */
  private static boolean wasJumping = false;
  /** If true, we were interacting with helmet last tick */
  private static boolean wasHelmetInteracting = false;
  /** If true, we were interacting with leggings last tick */
  private static boolean wasLeggingsInteracting = false;

  /** Called on player tick to handle keybinding presses */
  private static void handleKeyBindings(PlayerTickEvent.Pre event) {
    Minecraft minecraft = Minecraft.getInstance();
    if (minecraft.player != null && minecraft.player == event.getEntity() && event.getEntity().level().isClientSide() && !minecraft.player.isSpectator()) {

      // jumping in mid air for double jump
      // ensure we pressed the key since the last tick, holding should not use all your jumps at once
      boolean isJumping = minecraft.options.keyJump.isDown();
      if (!wasJumping && isJumping) {
        if (TinkerEffects.antigravity.get().antigravityJump(event.getEntity())) {
          TinkerNetwork.getInstance().sendToServer(TinkerControlPacket.ANTIGRAVITY_JUMP);
        }
        else if (DoubleJumpHandler.extraJump(event.getEntity())) {
          TinkerNetwork.getInstance().sendToServer(TinkerControlPacket.DOUBLE_JUMP);
        }
      }
      wasJumping = isJumping;

      // helmet interaction
      boolean isHelmetInteracting = HELMET_INTERACT.isDown();
      if (!wasHelmetInteracting && isHelmetInteracting) {
        TooltipKey key = SafeClientAccess.getTooltipKey();
        if (InteractionHandler.startArmorInteract(event.getEntity(), EquipmentSlot.HEAD, key)) {
          TinkerNetwork.getInstance().sendToServer(TinkerControlPacket.getStartHelmetInteract(key));
        }
      }
      if (wasHelmetInteracting && !isHelmetInteracting) {
        if (InteractionHandler.stopArmorInteract(event.getEntity(), EquipmentSlot.HEAD)) {
          TinkerNetwork.getInstance().sendToServer(TinkerControlPacket.STOP_HELMET_INTERACT);
        }
      }

      // leggings interaction
      boolean isLeggingsInteract = LEGGINGS_INTERACT.isDown();
      if (!wasLeggingsInteracting && isLeggingsInteract) {
        TooltipKey key = SafeClientAccess.getTooltipKey();
        if (InteractionHandler.startArmorInteract(event.getEntity(), EquipmentSlot.LEGS, key)) {
          TinkerNetwork.getInstance().sendToServer(TinkerControlPacket.getStartLeggingsInteract(key));
        }
      }
      if (wasLeggingsInteracting && !isLeggingsInteract) {
        if (InteractionHandler.stopArmorInteract(event.getEntity(), EquipmentSlot.LEGS)) {
          TinkerNetwork.getInstance().sendToServer(TinkerControlPacket.STOP_LEGGINGS_INTERACT);
        }
      }

      wasHelmetInteracting = isHelmetInteracting;
      wasLeggingsInteracting = isLeggingsInteract;
    }
  }

  @SuppressWarnings("removal")
  private static void handleInput(MovementInputUpdateEvent event) {
    Player player = event.getEntity();
    if (player.isUsingItem() && !player.isPassenger()) {
      ItemStack using = player.getUseItem();
      // start with the attribute
      double speed = player.getAttributeValue(TinkerAttributes.USE_ITEM_SPEED);
      // start by calculating tool stat, not an attribute to ensure both hands get their say
      if (using.is(TinkerTags.Items.HELD)) {
        ToolStack tool = ToolStack.from(using);
        speed += tool.getStats().get(ToolStats.USE_ITEM_SPEED) - ToolStats.USE_ITEM_SPEED.getDefaultValue();
      }
      // next, add in deprecated key bonus
      speed = Mth.clamp(speed + ArmorStatModule.getStat(player, TinkerDataKeys.USE_ITEM_SPEED), 0, 1);
      // update speed, note if the armor stat is 0 and the held tool is not tinkers this is a no-op effectively
      // PORT 1.21.4: net.minecraft.client.player.Input was split; MovementInputUpdateEvent#getInput now returns ClientInput
      ClientInput input = event.getInput();
      // multiply by 5 to cancel out the vanilla 20%
      // 1.21.5: the impulses became a single move vector (protected, made public by our access transformer)
      input.moveVector = input.moveVector.scale((float) (speed * 5));
    }
  }
}
