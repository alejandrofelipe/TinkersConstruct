package slimeknights.tconstruct.library.tools.item.armor;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import lombok.Getter;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbility;
import slimeknights.mantle.client.SafeClientAccess;
import slimeknights.mantle.client.TooltipKey;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.behavior.EnchantmentModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.display.DurabilityDisplayModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InventoryTickModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.SlotStackModifierHook;
import slimeknights.tconstruct.library.modifiers.modules.build.RarityModule;
import slimeknights.tconstruct.library.tools.IndestructibleItemEntity;
import slimeknights.tconstruct.library.tools.capability.inventory.ToolInventoryCapability;
import slimeknights.tconstruct.library.tools.definition.ModifiableArmorMaterial;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.definition.module.display.ToolNameHook;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.helper.TooltipUtil;
import slimeknights.tconstruct.library.tools.item.IModifiableDisplay;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.StatsNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.library.utils.Util;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class ModifiableArmorItem extends Item implements IModifiableDisplay {
  /** Volatile modifier tag to make piglins neutal when worn */
  public static final ResourceLocation PIGLIN_NEUTRAL = TConstruct.getResource("piglin_neutral");
  /** Volatile modifier tag to make this item an elytra */
  public static final ResourceLocation ELYTRA = TConstruct.getResource("elyta");
  /** Volatile flag for a boot item to walk on powdered snow. Cold immunity is handled through a tag */
  public static final ResourceLocation SNOW_BOOTS = TConstruct.getResource("snow_boots");
  /** Volatile flag for an item to act as an enderman mask, stopping them from getting angry. */
  public static final ResourceLocation ENDERMASK = TConstruct.getResource("endermask");

  /**
   * Equipment asset of armor drawn from an armor model ({@link MultilayerArmorItem}, slimeskull) by
   * {@link slimeknights.tconstruct.library.client.armor.TinkerArmorLayer}. Its humanoid layer is a transparent texture that the armor model
   * dispatcher also skips, so vanilla's equipment layer draws nothing for it, while vanilla still copies the worn stack into the render state
   * and the cape layer sees a chestplate.
   */
  public static final ResourceKey<EquipmentAsset> EQUIPMENT_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, TConstruct.getResource("tinker_armor"));
  /** Same as {@link #EQUIPMENT_ASSET} with a transparent wings layer as well, for chestplates that always have wings so the cape layer hides the cape */
  public static final ResourceKey<EquipmentAsset> WINGS_EQUIPMENT_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, TConstruct.getResource("tinker_wings"));
  /** Equipment asset of armor without an armor model, which vanilla draws as iron armor */
  public static final ResourceKey<EquipmentAsset> PLAIN_EQUIPMENT_ASSET = ArmorMaterials.IRON.assetId();

  @Getter
  private final ToolDefinition toolDefinition;
  /** Armor slot this item occupies. PORT 1.21.4: vanilla ArmorItem no longer exposes a {@code type} field, so we store it. 1.21.5: ArmorItem was removed entirely. */
  protected final ArmorType type;
  /** Cache of the tool built for rendering */
  private ItemStack toolForRendering = null;
  // PORT M3 (armor materials): vanilla ArmorMaterial is now a record behind Holder<ArmorMaterial> and Tinkers'
  // ModifiableArmorMaterial no longer extends it (see DummyArmorMaterial). We pass a placeholder material to the super ctor
  // so construction compiles, while Tinkers drives armor stats through ToolStats/attributes instead.
  // PORT 1.21.4: ArmorType became net.minecraft.world.item.equipment.ArmorType.
  /**
   * Creates an armor item.
   * @param equipmentAsset  Equipment asset vanilla draws when worn, {@link #EQUIPMENT_ASSET} for armor drawn from an armor model
   */
  public ModifiableArmorItem(DummyArmorMaterial materialIn, ArmorType type, Properties builderIn, ToolDefinition toolDefinition, ResourceKey<EquipmentAsset> equipmentAsset) {
    // 1.21.5: ArmorItem was removed; humanoidArmor applies the same components the old ArmorItem constructor did (with the placeholder material)
    super(builderIn.humanoidArmor(placeholderMaterial(equipmentAsset), type));
    this.type = type;
    this.toolDefinition = toolDefinition;
  }

  /** Creates armor without an armor model, drawn as iron armor ({@link #PLAIN_EQUIPMENT_ASSET}) */
  public ModifiableArmorItem(DummyArmorMaterial materialIn, ArmorType type, Properties builderIn, ToolDefinition toolDefinition) {
    this(materialIn, type, builderIn, toolDefinition, PLAIN_EQUIPMENT_ASSET);
  }

  public ModifiableArmorItem(ModifiableArmorMaterial material, ArmorType type, Properties properties, ResourceKey<EquipmentAsset> equipmentAsset) {
    this(material, type, properties, Objects.requireNonNull(material.getArmorDefinition(type), "Missing tool definition for " + type.getName()), equipmentAsset);
  }

  /** Creates armor without an armor model, drawn as iron armor ({@link #PLAIN_EQUIPMENT_ASSET}) */
  public ModifiableArmorItem(ModifiableArmorMaterial material, ArmorType type, Properties properties) {
    this(material, type, properties, PLAIN_EQUIPMENT_ASSET);
  }

  /** Iron's stats (durability, defense, toughness, equip sound, repair tag) on the given asset; Tinkers drives the real armor stats through tool stats */
  private static ArmorMaterial placeholderMaterial(ResourceKey<EquipmentAsset> equipmentAsset) {
    ArmorMaterial iron = ArmorMaterials.IRON;
    if (iron.assetId().equals(equipmentAsset)) {
      return iron;
    }
    return new ArmorMaterial(iron.durability(), iron.defense(), iron.enchantmentValue(), iron.equipSound(), iron.toughness(), iron.knockbackResistance(), iron.repairIngredient(), equipmentAsset);
  }

  /** Gets the equipment slot for this armor item. PORT 1.21.4: replaces the removed {@code ArmorItem#getEquipmentSlot()}. */
  public EquipmentSlot getEquipmentSlot() {
    return type.getSlot();
  }

  /** Gets the armor type for this armor item. PORT 1.21.4: replaces the removed {@code ArmorItem#getType()}. */
  public ArmorType getArmorType() {
    return type;
  }

  /* Basic properties */

  @Override
  public int getMaxStackSize(ItemStack stack) {
    return 1;
  }

  @Override
  public boolean makesPiglinsNeutral(ItemStack stack, LivingEntity wearer) {
    return ModifierUtil.checkVolatileFlag(stack, PIGLIN_NEUTRAL);
  }

  @Override
  public boolean canWalkOnPowderedSnow(ItemStack stack, LivingEntity wearer) {
    return type == ArmorType.BOOTS && ModifierUtil.checkVolatileFlag(stack, SNOW_BOOTS);
  }

  // PORT 1.21.4: IItemExtension#isEnderMask was removed; enderman aggro is now data-driven. Kept as a plain helper
  // until that is rewired.
  public boolean isEnderMask(ItemStack stack, Player player, EnderMan endermanEntity) {
    return type == ArmorType.HELMET && ModifierUtil.checkVolatileFlag(stack, ENDERMASK);
  }

  @Override
  public boolean canPerformAction(ItemStack stack, ItemAbility itemAbility) {
    return ModifierUtil.canPerformAction(ToolStack.from(stack), itemAbility);
  }

  @Override
  public boolean isNotReplaceableByPickAction(ItemStack stack, Player player, int inventorySlot) {
    return true;
  }


  /* Enchantments */

  // PORT 1.21.4: IItemExtension#isEnchantable(ItemStack) was removed (DataComponents.ENCHANTABLE). Kept as a plain helper.
  public boolean isEnchantable(ItemStack stack) {
    return false;
  }

  /** 1.21.5: replaces {@code isBookEnchantable}, NeoForge now routes enchanted books on the anvil through this method */
  @Override
  public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
    return false;
  }

  // PORT M3 (enchantments): IItemExtension#canApplyAtEnchantingTable was removed in 1.21; enchantability is now
  // data-driven (enchantable tags / EnchantmentHelper). Deferred to the enchantment subsystem port.
  // PORT M3: IItemExtension#getEnchantmentLevel now takes Holder<Enchantment> and getAllEnchantments takes a
  // RegistryLookup<Enchantment> returning ItemEnchantments; the EnchantmentModifierHook still works in
  // ResourceKey<Enchantment>/Map terms, so these are left un-overridden until that bridge is built.


  /* Loading */

  // PORT M3: item capabilities now registered centrally on RegisterCapabilitiesEvent via
  // ToolCapabilityProvider.getCapability(stack, cap); the initCapabilities/ICapabilityProvider override is removed.

  // copies the tag: tool stacks are edited in place (ToolStack.from), and this runs in the constructor used by copy(), so
  // without a fresh tag a copy shares it with the original (equipment snapshots then never see armor break)
  @Override
  public void verifyComponentsAfterLoad(ItemStack stack) {
    CustomData data = stack.get(DataComponents.CUSTOM_DATA);
    if (data != null) {
      CompoundTag nbt = data.copyTag();
      ToolStack.verifyTag(this, nbt, getToolDefinition());
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
      // 1.21.5: sync the components derived from the tool (shield blocking/disabling) for stacks saved before they existed
      ToolStack.from(stack).updateComponents(stack);
    }
  }

  @Override
  public void onCraftedBy(ItemStack stack, Player playerIn) {
    ToolStack.ensureInitialized(stack, getToolDefinition());
  }

  @Override
  public InteractionResult use(Level levelIn, Player playerIn, InteractionHand handIn) {
    if (playerIn.isCrouching()) {
      ItemStack stack = playerIn.getItemInHand(handIn);
      InteractionResult result = ToolInventoryCapability.tryOpenContainer(stack, null, getToolDefinition(), playerIn, Util.getSlotType(handIn));
      if (result.consumesAction()) {
        return result;
      }
    }
    return super.use(levelIn, playerIn, handIn);
  }


  /* Display */

  @Override
  public boolean isFoil(ItemStack stack) {
    // we use enchantments to handle some modifiers, so don't glow from them
    // however, if a modifier wants to glow let them
    return ModifierUtil.checkVolatileFlag(stack, SHINY);
  }

  // PORT M3: Item#getRarity(ItemStack) was removed in 1.21 (DataComponents.RARITY).
  public Rarity getRarity(ItemStack stack) {
    return RarityModule.getRarity(stack);
  }


  /* Indestructible items */

  @Override
  public boolean hasCustomEntity(ItemStack stack) {
    return IndestructibleItemEntity.hasCustomEntity(stack);
  }

  @Nullable
  @Override
  public Entity createEntity(Level level, Entity original, ItemStack stack) {
    return IndestructibleItemEntity.createFrom(level, original, stack);
  }


  /* Damage/Durability */

  // PORT 1.21.4: IItemExtension#isRepairable(ItemStack) was removed. Kept as a plain helper; repair is handled in the tinker station.
  public boolean isRepairable(ItemStack stack) {
    // handle in the tinker station
    return false;
  }

  // PORT M3: Item#canBeDepleted() was removed in 1.21 (durability is now DataComponents.MAX_DAMAGE).
  public boolean canBeDepleted() {
    return true;
  }

  @Override
  public int getMaxDamage(ItemStack stack) {
    return ToolDamageUtil.getFakeMaxDamage(stack);
  }

  @Override
  public int getDamage(ItemStack stack) {
    if (!canBeDepleted()) {
      return 0;
    }
    return ToolStack.from(stack).getDamage();
  }

  @Override
  public void setDamage(ItemStack stack, int damage) {
    if (canBeDepleted()) {
      ToolStack.from(stack).setDamage(damage);
    }
  }

  @Override
  public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T damager, Consumer<Item> onBroken) {
    // We basically emulate Itemstack.damageItem here. We always return 0 to skip the handling in ItemStack.
    // If we don't tools ignore our damage logic
    // 1.21: the vanilla broken callback now receives the broken Item, not the entity
    if (canBeDepleted() && ToolDamageUtil.damage(ToolStack.from(stack), amount, damager, stack)) {
      onBroken.accept(stack.getItem());
    }

    return 0;
  }


  /* Durability display */

  @Override
  public boolean isBarVisible(ItemStack pStack) {
    return DurabilityDisplayModifierHook.showDurabilityBar(pStack);
  }

  @Override
  public int getBarColor(ItemStack pStack) {
    return DurabilityDisplayModifierHook.getDurabilityRGB(pStack);
  }

  @Override
  public int getBarWidth(ItemStack pStack) {
    return DurabilityDisplayModifierHook.getDurabilityWidth(pStack);
  }


  /* Armor properties */

  // PORT 1.21.4: IItemExtension#isValidRepairItem was removed. Kept as a plain helper.
  public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
    return false;
  }


  @Override
  public Multimap<Attribute,AttributeModifier> getAttributeModifiers(IToolStackView tool, EquipmentSlot slot) {
    if (slot != getEquipmentSlot()) {
      return ImmutableMultimap.of();
    }

    ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
    if (!tool.isBroken()) {
      // base stats
      StatsNBT statsNBT = tool.getStats();
      // PORT M3 (attributes): vanilla's ARMOR_MODIFIER_UUID_PER_TYPE was removed; AttributeModifier ids are now
      // ResourceLocation. Using a per-slot resource id derived from the type until the attribute redesign lands.
      ResourceLocation id = TConstruct.getResource("armor." + type.getName());
      float armor = statsNBT.get(ToolStats.ARMOR);
      if (armor > 0) {
        builder.put(Attributes.ARMOR.value(), new AttributeModifier(id, armor, AttributeModifier.Operation.ADD_VALUE));
      }
      float toughness = statsNBT.get(ToolStats.ARMOR_TOUGHNESS);
      if (toughness > 0) {
        builder.put(Attributes.ARMOR_TOUGHNESS.value(), new AttributeModifier(id, toughness, AttributeModifier.Operation.ADD_VALUE));
      }
      double knockbackResistance = statsNBT.get(ToolStats.KNOCKBACK_RESISTANCE);
      if (knockbackResistance > 0) {
        builder.put(Attributes.KNOCKBACK_RESISTANCE.value(), new AttributeModifier(id, knockbackResistance, AttributeModifier.Operation.ADD_VALUE));
      }
      // grab attributes from modifiers
      BiConsumer<Attribute,AttributeModifier> attributeConsumer = builder::put;
      for (ModifierEntry entry : tool.getModifierList()) {
        entry.getHook(ModifierHooks.ATTRIBUTES).addAttributes(tool, entry, slot, attributeConsumer);
      }
    }

    return builder.build();
  }

  // PORT M3 (attributes): the getAttributeModifiers(EquipmentSlot, ItemStack) Forge override and the
  // Attribute/AttributeModifier multimap (built above with UUID-keyed modifiers and Operation.ADDITION) are replaced in
  // 1.21 by the ItemAttributeModifiers data component keyed by Holder<Attribute> with ResourceLocation ids and
  // Operation.ADD_VALUE. Part of the module-wide attribute redesign; left for that pass.
  public Multimap<Attribute,AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
    if (slot != getEquipmentSlot() || !ToolStack.isInitialized(stack)) {
      return ImmutableMultimap.of();
    }
    return getAttributeModifiers(ToolStack.from(stack), slot);
  }


  /* Elytra */

  // PORT 1.21.4: IItemExtension#canElytraFly/elytraFlightTick were removed; gliding is now the Equippable/glider
  // component (net-new). Kept as plain helpers until the glider port wires them up.
  public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
    return type == ArmorType.CHESTPLATE && !ToolDamageUtil.isBroken(stack) && ModifierUtil.checkVolatileFlag(stack, ELYTRA);
  }

  public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
    if (getEquipmentSlot() == EquipmentSlot.CHEST) {
      ToolStack tool = ToolStack.from(stack);
      if (!tool.isBroken()) {
        // if any modifier says stop flying, stop flying
        for (ModifierEntry entry : tool.getModifierList()) {
          if (entry.getHook(ModifierHooks.ELYTRA_FLIGHT).elytraFlightTick(tool, entry, entity, flightTicks)) {
            return false;
          }
        }
        // damage the tool and keep flying
        if (!entity.level().isClientSide && (flightTicks + 1) % 20 == 0) {
          ToolDamageUtil.damageAnimated(tool, 1, entity, EquipmentSlot.CHEST);
        }
        return true;
      }
    }
    return false;
  }


  /* Ticking */

  @Override
  public void inventoryTick(ItemStack stack, ServerLevel levelIn, Entity entityIn, @Nullable EquipmentSlot slot) {
    // don't care about non-living, they skip most tool context
    if (entityIn instanceof LivingEntity living) {
      ToolStack tool = ToolStack.from(stack);
      // 1.21.5: inventory ticks are server only now
      tool.ensureHasData();
      List<ModifierEntry> modifiers = tool.getModifierList();
      if (!modifiers.isEmpty()) {
        boolean isCorrectSlot = living.getItemBySlot(getEquipmentSlot()) == stack;
        // 1.21.5: slot index and selected flag are derived from the equipment slot
        int itemSlot = InventoryTickModifierHook.getItemSlot(living, stack, slot);
        boolean isSelected = slot == EquipmentSlot.MAINHAND;
        // we pass in the stack for most custom context, but for the sake of armor its easier to tell them that this is the correct slot for effects
        for (ModifierEntry entry : modifiers) {
          entry.getHook(ModifierHooks.INVENTORY_TICK).onInventoryTick(tool, entry, levelIn, living, itemSlot, isSelected, isCorrectSlot, stack);
        }
      }
    }
  }

  @Override
  public boolean overrideStackedOnOther(ItemStack held, Slot slot, ClickAction action, Player player) {
    return SlotStackModifierHook.overrideStackedOnOther(held, slot, action, player) || super.overrideStackedOnOther(held, slot, action, player);
  }

  @Override
  public boolean overrideOtherStackedOnMe(ItemStack slotStack, ItemStack held, Slot slot, ClickAction action, Player player, SlotAccess access) {
    return SlotStackModifierHook.overrideOtherStackedOnMe(slotStack, held, slot, action, player, access) || super.overrideOtherStackedOnMe(slotStack, held, slot, action, player, access);
  }


  /* Tooltips */

  @Override
  public Component getName(ItemStack stack) {
    return ToolNameHook.getName(getToolDefinition(), stack);
  }

  @Override
  public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
    TooltipUtil.addInformation(this, stack, context.level(), tooltip, SafeClientAccess.getTooltipKey(), flag);
  }

  @Override
  public List<Component> getStatInformation(IToolStackView tool, @Nullable Player player, List<Component> tooltips, TooltipKey key, TooltipFlag tooltipFlag) {
    tooltips = TooltipUtil.getArmorStats(tool, player, tooltips, key, tooltipFlag);
    TooltipUtil.addAttributes(this, tool, player, tooltips, TooltipUtil.SHOW_ARMOR_ATTRIBUTES, getEquipmentSlot());
    return tooltips;
  }

  // PORT M3: IItemExtension#getDefaultTooltipHideFlags was removed in 1.21 (DataComponents.TOOLTIP_DISPLAY).
  public int getDefaultTooltipHideFlags(ItemStack stack) {
    return TooltipUtil.getModifierHideFlags(getToolDefinition());
  }

  /* Display items */

  @Override
  public ItemStack getRenderTool() {
    if (toolForRendering == null) {
      toolForRendering = ToolBuildHandler.buildToolForRendering(this, this.getToolDefinition());
    }
    return toolForRendering;
  }
}
