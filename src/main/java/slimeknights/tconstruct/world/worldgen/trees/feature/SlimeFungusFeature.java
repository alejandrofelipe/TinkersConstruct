package slimeknights.tconstruct.world.worldgen.trees.feature;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.HugeFungusFeature;
import slimeknights.tconstruct.world.worldgen.trees.config.SlimeFungusConfig;

/**
 * Huge fungus that grows on a ground tag instead of a single ground block. 26.3: {@link HugeFungusFeature} is a record holding its settings,
 * so this feature holds a {@link SlimeFungusConfig} and places the stem and hat through a {@link HugeFungusFeature} built from it
 * (stem and hat placement opened by access transformer).
 */
public record SlimeFungusFeature(SlimeFungusConfig config) implements Feature {
  public static final MapCodec<SlimeFungusFeature> CODEC = SlimeFungusConfig.CODEC.xmap(SlimeFungusFeature::new, SlimeFungusFeature::config);

  @Override
  public MapCodec<SlimeFungusFeature> codec() {
    return CODEC;
  }

  @Override
  public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos pos) {
    // must be on the right ground
    if (!level.getBlockState(pos.below()).is(config.groundTag())) {
      return false;
    }
    // ensure not too tall
    int height = Mth.nextInt(random, 4, 13);
    if (random.nextInt(12) == 0) {
      height *= 2;
    }
    if (!config.planted() && pos.getY() + height + 1 >= chunkGenerator.getGenDepth()) {
      return false;
    }
    // actual generation
    boolean flag = !config.planted() && random.nextFloat() < 0.06F;
    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 4);
    HugeFungusFeature fungus = new HugeFungusFeature(Blocks.AIR.defaultBlockState(), config.stemState(), config.hatState(), config.decorState(), config.replaceableBlocks(), config.planted());
    fungus.placeStem(level, random, pos, height, flag);
    fungus.placeHat(level, random, pos, height, flag);
    return true;
  }
}