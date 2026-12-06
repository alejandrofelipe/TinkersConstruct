package slimeknights.tconstruct.world.worldgen.trees;

import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.grower.TreeGrower;
import slimeknights.tconstruct.world.TinkerStructures;
import slimeknights.tconstruct.world.block.FoliageType;

/**
 * Factory creating {@link TreeGrower} instances for the slime foliage types.
 * {@link TreeGrower} is final in 1.21.1, so this can no longer subclass it.
 */
public final class SlimeTree {
  private SlimeTree() {}

  /** Creates a tree grower for the given foliage type */
  public static TreeGrower create(FoliageType foliageType) {
    // 26.3: weighted tree lists plus the tree whose trunk height limits bonemeal near the build limit (was the primary tree)
    return switch (foliageType) {
      case EARTH -> new TreeGrower("tconstruct:earth_slime", WeightedList.of(TinkerStructures.earthSlimeTree), WeightedList.of(), WeightedList.of(), TinkerStructures.earthSlimeTree);
      case SKY -> new TreeGrower("tconstruct:sky_slime", WeightedList.of(TinkerStructures.skySlimeTree), WeightedList.of(), WeightedList.of(), TinkerStructures.skySlimeTree);
      // ender picks the tall tree 85% of the time, the short tree otherwise; the tall tree stays the height reference, as in 26.2
      case ENDER -> new TreeGrower("tconstruct:ender_slime",
        WeightedList.of(new Weighted<>(TinkerStructures.enderSlimeTree, 15), new Weighted<>(TinkerStructures.enderSlimeTreeTall, 85)),
        WeightedList.of(), WeightedList.of(), TinkerStructures.enderSlimeTreeTall);
      case BLOOD -> new TreeGrower("tconstruct:blood_slime", WeightedList.of(TinkerStructures.bloodSlimeFungus), WeightedList.of(), WeightedList.of(), TinkerStructures.bloodSlimeFungus);
      case ICHOR -> new TreeGrower("tconstruct:ichor_slime", WeightedList.of(TinkerStructures.ichorSlimeFungus), WeightedList.of(), WeightedList.of(), TinkerStructures.ichorSlimeFungus);
    };
  }
}