package slimeknights.tconstruct.common;

import net.minecraft.advancements.predicates.StatePropertiesPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootPredicates;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.minecraft.world.level.storage.loot.providers.number.DispatcherProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConditionalValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.NumberDispatcher;
import slimeknights.tconstruct.TConstruct;

import java.util.List;

/**
 * Number providers behind the Tinkers values of the gameplay hooks MC 26.3 turned into item components ({@code minecraft:compostable},
 * {@code minecraft:cooking_fuel}). Values matching a vanilla provider use the vanilla key; these are the ones vanilla does not have.
 * They are reloadable registry entries, generated into {@code data/tconstruct/context_int_provider} by {@link #bootstrap}: a missing entry
 * makes the component resolve to 0 without an error.
 */
public final class TinkerHookValues {
  private TinkerHookValues() {}

  /** 35% chance to add a compost layer, the Tinkers value for slime leaves, saplings, grass and seeds (vanilla low is 30%) */
  public static final ResourceKey<ContextIntProvider> COMPOSTABLE_SLIMY = key("compostable/slimy");
  /** 40% chance to add a compost layer, the Tinkers value for enderbark roots */
  public static final ResourceKey<ContextIntProvider> COMPOSTABLE_ROOTS = key("compostable/roots");
  /** Burn time of a blazing blood bucket, 150% of a lava bucket, halved in fast furnaces like the vanilla cooking times */
  public static final ResourceKey<ContextIntProvider> COOKING_TIME_BLAZING_BLOOD = key("cooking/time_blazing_blood");

  private static ResourceKey<ContextIntProvider> key(String name) {
    return ResourceKey.create(Registries.CONTEXT_INT_PROVIDER, TConstruct.getResource(name));
  }

  /** Registers the providers, built like the private vanilla helpers in {@link ContextIntProviders#bootstrap} */
  public static void bootstrap(BootstrapContext<ContextIntProvider> context) {
    HolderGetter<Block> blocks = context.lookup(Registries.BLOCK);
    HolderGetter<LootItemCondition> predicates = context.lookup(Registries.PREDICATE);
    HolderGetter<ContextIntProvider> providers = context.lookup(Registries.CONTEXT_INT_PROVIDER);
    context.register(COMPOSTABLE_SLIMY, compostable(blocks, 35));
    context.register(COMPOSTABLE_ROOTS, compostable(blocks, 40));
    context.register(COOKING_TIME_BLAZING_BLOOD, cooking(predicates, providers, 30000));
  }

  /** Copy of the private {@code ContextIntProviders#compostable}: an empty composter always gains a layer, else the given chance in 100 */
  private static ContextIntProvider compostable(HolderGetter<Block> blocks, int layerIncreaseChance) {
    DispatcherProvider.Case<ContextIntProvider> emptyCase = new DispatcherProvider.Case<>(
      Holder.direct(MatchBlock.blockMatches(blocks, Blocks.COMPOSTER, StatePropertiesPredicate.Builder.properties().hasProperty(ComposterBlock.LEVEL, 0)).build()),
      ContextIntProviders.exactly(1));
    WeightedList<Holder<ContextIntProvider>> cases = WeightedList.<Holder<ContextIntProvider>>builder()
      .add(ContextIntProviders.exactly(1), layerIncreaseChance)
      .add(ContextIntProviders.exactly(0), 100 - layerIncreaseChance)
      .build();
    return new NumberDispatcher(List.of(emptyCase), ContextIntProviders.weighted(cases));
  }

  /** Copy of the private {@code ContextIntProviders#cooking}: the time divided by the vanilla reduction factor of the furnace */
  private static ContextIntProvider cooking(HolderGetter<LootItemCondition> predicates, HolderGetter<ContextIntProvider> providers, int time) {
    ContextIntProvider divisor = new ConditionalValue(
      predicates.getOrThrow(LootPredicates.FAST_FURNACE),
      providers.getOrThrow(ContextIntProviders.COOKING_FAST_BURN_TIME_REDUCTION_FACTOR),
      providers.getOrThrow(ContextIntProviders.COOKING_NORMAL_BURN_TIME_REDUCTION_FACTOR));
    return ContextIntProviders.div(ContextIntProviders.exactly(time), Holder.direct(divisor)).value();
  }
}
