package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jspecify.annotations.Nullable;

public class CongealedSlimeBlock extends Block {

  private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);
  public CongealedSlimeBlock(Properties properties) {
    super(properties);
  }

  @Deprecated
  @Override
  public VoxelShape getCollisionShape(BlockState state, BlockGetter worldIn, BlockPos pos, CollisionContext context) {
    return SHAPE;
  }

  @Override
  public boolean isPathfindable(BlockState state, PathComputationType type) {
    return false;
  }

  @Nullable
  @Override
  public PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
    return PathType.STICKY_HONEY;
  }

  /**
   * 26.2: {@code Block#updateEntityMovementAfterFallOn} is gone, {@code Entity#move} bounces off the block's restitution instead (non-living
   * entities × 0.8, nothing while {@link Entity#isSuppressingBounce()}). Same factors as before: living 1.0, items 1.0 here × 0.8 from
   * {@code IEntityExtension#getBlockBounciness} = 0.8, every other entity none (XP orbs bouncing breaks the game). Items also need
   * {@link #stepOn} to leave the ground after the bounce.
   */
  @Override
  public float getBounceRestitution(Level level, BlockPos pos, BlockState state, Entity entity) {
    return entity instanceof LivingEntity || entity instanceof ItemEntity ? 1.0f : 0.0f;
  }

  /**
   * {@code Entity#move} leaves a bounced item on the ground, and {@code ItemEntity#tick} then skips moving it 3 ticks out of 4 while gravity
   * drains the rebound (the item ends near vanilla slime's height). 26.1's {@code updateEntityMovementAfterFallOn} took the item off the ground,
   * so do that here: {@code Entity#applyEffectsFromBlocks} calls this right after the move while the entity is on the ground.
   */
  @Override
  public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
    super.stepOn(level, pos, state, entity);
    if (entity instanceof ItemEntity && entity.getDeltaMovement().y > 0 && !entity.isSuppressingBounce()) {
      entity.setOnGround(false);
    }
  }

  @Override
  public void fallOn(Level worldIn, BlockState state, BlockPos pos, Entity entityIn, double fallDistance) {
    // no fall damage on congealed slime
    entityIn.causeFallDamage(fallDistance, 0.0F, worldIn.damageSources().fall());
  }

  @Override
  public void entityInside(BlockState state, Level worldIn, BlockPos pos, Entity entityIn, InsideBlockEffectApplier effectApplier, boolean intersects) {
    if (!worldIn.isClientSide() && !entityIn.isSuppressingBounce()) {
      Vec3 entityPosition = entityIn.position();
      Vec3 direction = entityPosition.subtract(pos.getX() + 0.5f, pos.getY(), pos.getZ() + 0.5f);
      // only bounce if within the block height, prevents bouncing on top or from two blocks vertically
      if (direction.y() < 0.9365 && direction.y() >= -0.0625) {
        // bounce the current speed, slightly smaller to prevent infinite bounce
        double velocity = entityPosition.subtract(entityIn.xo, entityIn.yo, entityIn.zo).length() * 0.95;
        // determine whether we bounce in the X or the Z direction, we want whichever is bigger
        Vec3 motion = entityIn.getDeltaMovement();
        double absX = Math.abs(direction.x());
        double absZ = Math.abs(direction.z());
        if (absX > absZ) {
          // but don't bounce past the halfway point in the block, to avoid bouncing twice
          if (absZ < 0.495) {
            entityIn.setDeltaMovement(new Vec3(velocity * Math.signum(direction.x()), motion.y(), motion.z()));
            entityIn.syncVelocity = true;
            if (velocity > 0.1) {
              worldIn.playSound(null, pos, getSoundType(state, worldIn, pos, entityIn).getStepSound(), SoundSource.BLOCKS, 1.0f, 1.0f);
            }
          }
        } else {
          if (absX < 0.495) {
            entityIn.setDeltaMovement(new Vec3(motion.x(), motion.y(), velocity * Math.signum(direction.z())));
            entityIn.syncVelocity = true;
            if (velocity > 0.1) {
              worldIn.playSound(null, pos, getSoundType(state, worldIn, pos, entityIn).getStepSound(), SoundSource.BLOCKS, 1.0f, 1.0f);
            }
          }
        }
      }
    }
  }
}
