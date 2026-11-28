package slimeknights.tconstruct.shared.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;

public class SlimesteelBlock extends Block {
  public SlimesteelBlock(Properties properties) {
    super(properties);
  }

  @Override
  public boolean isSlimeBlock(BlockState state) {
    return true;
  }

  @Override
  public boolean canStickTo(BlockState state, BlockState other) {
    return other.isSlimeBlock();
  }

  @Override
  public void fallOn(Level worldIn, BlockState state, BlockPos pos, Entity entityIn, double fallDistance) {
    if (entityIn.isSuppressingBounce()) {
      super.fallOn(worldIn, state, pos, entityIn, fallDistance);
    } else {
      entityIn.causeFallDamage(fallDistance, 0.0F, worldIn.damageSources().fall());
    }
  }

  /**
   * 26.2: {@code Block#updateEntityMovementAfterFallOn} is gone, {@code Entity#move} bounces off the block's restitution instead. Living
   * entities 0.75, others 0.6 as before (the entity scales non-living ones by 0.8 itself).
   */
  @Override
  public float getBounceRestitution(Level level, BlockPos pos, BlockState state, Entity entity) {
    return 0.75f;
  }

  @Override
  public boolean isPathfindable(BlockState state, PathComputationType type) {
    return false;
  }
}
