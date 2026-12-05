package slimeknights.tconstruct.common.data.loot;

import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.List;
import java.util.Set;

/** 26.3: loot tables are reloadable registry entries, this provider is the loot table registry bootstrap */
public class TConstructLootTableProvider extends LootTableProvider {
  private static final Set<ResourceKey<LootTable>> REQUIRED_TABLES = Set.of();

  public TConstructLootTableProvider() {
    super(REQUIRED_TABLES, List.of(
      new LootTableProvider.SubProviderEntry(BlockLootTableProvider::new, LootContextParamSets.BLOCK),
      new LootTableProvider.SubProviderEntry(AdvancementLootTableProvider::new, LootContextParamSets.ADVANCEMENT_REWARD),
      new LootTableProvider.SubProviderEntry(EntityLootTableProvider::new, LootContextParamSets.ENTITY)));
  }
}
