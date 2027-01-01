package slimeknights.tconstruct.library.tools.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.core.component.BlockTransformer.BlockTransformData;
import net.minecraft.core.component.BlockTransformer.TransformParticle;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.DataMapHooks;
import net.neoforged.neoforge.common.ItemAbility;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/**
 * Block transforms of the tool actions Tinkers modifiers perform (stripping, scraping, unwaxing, flattening, tilling).
 * <p>
 * 26.3: axes, shovels and hoes transform blocks through the {@code minecraft:block_transformer} item component and its registry
 * ({@link BlockTransformers}, extended by NeoForge's {@code neoforge:transformables} block data map); {@code ItemAbilities.AXE_STRIP} and the
 * other transform abilities are gone and blocks no longer answer them in {@code getToolModifiedState}. Tinkers keeps the ability names for its
 * modifier data and resolves them here: a block that still overrides {@code getToolModifiedState} wins, otherwise the matching vanilla
 * transformer entries are evaluated at the clicked position, without the item damage, sound and particles the vanilla transform adds (the
 * modules play their own); the entry's loot still drops when not simulating, as 26.2 did for rooted dirt.
 */
public final class ToolActionTransforms {
  private ToolActionTransforms() {}

  /** Strips logs and wood */
  public static final ItemAbility AXE_STRIP = ItemAbility.get("axe_strip");
  /** Removes a copper weathering stage */
  public static final ItemAbility AXE_SCRAPE = ItemAbility.get("axe_scrape");
  /** Removes wax from copper */
  public static final ItemAbility AXE_WAX_OFF = ItemAbility.get("axe_wax_off");
  /** Turns dirt into paths */
  public static final ItemAbility SHOVEL_FLATTEN = ItemAbility.get("shovel_flatten");
  /** Turns dirt into farmland; named {@code till} like NeoForge 26.2's {@code ItemAbilities.HOE_TILL} */
  public static final ItemAbility HOE_TILL = ItemAbility.get("till");

  /**
   * Transformer and particle (null for any) of the transformer entries performing an action
   * @param anyFace  If true, the entries' {@code disallowed_faces} are ignored: 26.2 {@code getToolModifiedState} had no face rule for
   *                 flattening and tilling (the vanilla items checked the face themselves), so Tinkers paths and tills from any face
   */
  private record Target(ResourceKey<BlockTransformer> transformer, @Nullable TransformParticle particle, boolean anyFace) {}

  private static final Map<ItemAbility, Target> TARGETS = Map.of(
    AXE_STRIP, new Target(BlockTransformers.AXE, TransformParticle.NONE, false),
    AXE_SCRAPE, new Target(BlockTransformers.AXE, TransformParticle.SCRAPE, false),
    AXE_WAX_OFF, new Target(BlockTransformers.AXE, TransformParticle.WAX_OFF, false),
    SHOVEL_FLATTEN, new Target(BlockTransformers.SHOVEL, null, true),
    HOE_TILL, new Target(BlockTransformers.HOE, null, true));

  /**
   * Gets the state the block at the context position turns into for the given action
   * @param state     State at the context position
   * @param context   Use context, its position is the block to transform
   * @param action    Tool action
   * @param simulate  If true, only checks whether the action applies (passed to {@code getToolModifiedState}); if false, on the server the
   *                  transformer entry's loot drops (tilling rooted dirt drops hanging roots, as 26.2 did)
   * @return  Transformed state, or null if the action does not apply
   */
  @Nullable
  public static BlockState getTransformedState(BlockState state, UseOnContext context, ItemAbility action, boolean simulate) {
    BlockState modified = state.getToolModifiedState(context, action, simulate);
    if (modified != null) {
      return modified;
    }
    Target target = TARGETS.get(action);
    if (target == null) {
      return null;
    }
    Level level = context.getLevel();
    BlockPos pos = context.getClickedPos();
    Direction face = context.getClickedFace();
    Optional<Holder.Reference<BlockTransformer>> transformer = level.registryAccess().lookupOrThrow(Registries.BLOCK_TRANSFORMER).get(target.transformer);
    if (transformer.isPresent()) {
      for (BlockTransformData data : DataMapHooks.getAllTransformers(transformer.get())) {
        if ((target.particle == null || data.particle() == target.particle) && (target.anyFace || !data.disallowedFaces().contains(face))) {
          BlockState result = data.blockStateProvider().value().getOptionalState(level, level.getRandom(), pos);
          if (result != null) {
            if (!simulate && level instanceof ServerLevel serverLevel) {
              // same drop as BlockTransformer#transformBlock
              data.loot().ifPresent(loot -> Block.dropFromBlockInteractLootTable(
                serverLevel, loot, pos, state, level.getBlockEntity(pos), context.getItemInHand(), context.getPlayer(),
                (dropLevel, stack) -> data.dropStrategy().pop(dropLevel, pos, face, stack)));
            }
            return data.updateFromNeighbors() ? Block.updateFromNeighbourShapes(result, level, pos) : result;
          }
        }
      }
    }
    // 26.2 parity: the shovel made a path below a replaceable plant (26.2 getToolModifiedState had no air check, the modules check for a
    // replaceable block above), but the vanilla 26.3 shovel entry requires #air above
    if (action == SHOVEL_FLATTEN && state.is(BlockTags.TURNS_INTO_DIRT_PATH) && level.getBlockState(pos.above()).canBeReplaced()) {
      return Blocks.DIRT_PATH.defaultBlockState();
    }
    return null;
  }
}
