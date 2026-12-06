package slimeknights.tconstruct.common.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WeatheringCopper.WeatherState;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import net.neoforged.neoforge.registries.datamaps.builtin.Transformable;
import slimeknights.mantle.registration.object.WoodBlockObject;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.world.TinkerWorld;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Writes the {@code neoforge:transformables} block data map. 26.3: vanilla axes strip, scrape and unwax through block transformers, so the
 * Tinkers logs, wood and copper platforms need data map entries to keep transforming with vanilla tools (before 26.3 the blocks answered
 * {@code getToolModifiedState}).
 */
public class TransformableDataMapProvider extends DataMapProvider {
  public TransformableDataMapProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
    super(output, lookupProvider);
  }

  @Override
  protected void gather(HolderLookup.Provider provider) {
    var builder = builder(NeoForgeDataMaps.TRANSFORMABLES);
    // logs and wood strip into their stripped variants
    for (WoodBlockObject wood : List.of(TinkerWorld.greenheart, TinkerWorld.skyroot, TinkerWorld.bloodshroom, TinkerWorld.enderbark)) {
      builder.add(holder(wood.getLog()), Transformable.stripping(wood.getLog(), wood.getStrippedLog()), false);
      builder.add(holder(wood.getWood()), Transformable.stripping(wood.getWood(), wood.getStrippedWood()), false);
    }
    // copper platforms scrape into the previous weathering stage and unwax
    WeatherState[] stages = WeatherState.values();
    for (int i = 1; i < stages.length; i++) {
      Block platform = TinkerCommons.copperPlatform.get(stages[i]);
      builder.add(holder(platform), Transformable.scraping(platform, TinkerCommons.copperPlatform.get(stages[i - 1])), false);
    }
    for (WeatherState stage : stages) {
      Block waxed = TinkerCommons.waxedCopperPlatform.get(stage);
      builder.add(holder(waxed), Transformable.waxOff(waxed, TinkerCommons.copperPlatform.get(stage)), false);
    }
  }

  @SuppressWarnings("deprecation")
  private static net.minecraft.core.Holder<Block> holder(Block block) {
    return block.builtInRegistryHolder();
  }

  @Override
  public String getName() {
    return "Tinkers' Construct Transformable Data Map";
  }
}
