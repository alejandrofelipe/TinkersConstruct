package slimeknights.tconstruct.tools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.definition.module.ToolHooks;
import slimeknights.tconstruct.library.tools.definition.module.aoe.AreaOfEffectIterator;
import slimeknights.tconstruct.library.tools.definition.module.aoe.AreaOfEffectIterator.AOEMatchType;
import slimeknights.tconstruct.library.tools.definition.module.mining.IsEffectiveToolHook;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.utils.BlockSideHitListener;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

@EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT)
public class ToolRenderEvents {
  /** Maximum number of blocks from the iterator to render */
  private static final int MAX_BLOCKS = 60;
  /** Outline color vanilla uses with the high contrast block outline option (light blue) */
  private static final int HIGH_CONTRAST_OUTLINE = -11010079;

  /**
   * Adds the outline on the extra blocks.
   * 1.21.9: {@code RenderHighlightEvent} is gone; the extra blocks and their shapes are found while the vanilla outline
   * state is extracted, and drawn by a custom outline renderer next to the vanilla outline.
   *
   * @param event the outline extraction event
   */
  @SubscribeEvent
  static void extractBlockHighlights(ExtractBlockOutlineRenderStateEvent event) {
    Level world = event.getLevel();
    Player player = Minecraft.getInstance().player;
    if (player == null) {
      return;
    }
    // must have the right tags
    ItemStack stack = player.getMainHandItem();
    if (stack.isEmpty() || !stack.is(TinkerTags.Items.MODIFIABLE)) {
      return;
    }
    // must not be broken, must be right interface
    ToolStack tool = ToolStack.from(stack);
    if (tool.isBroken()) {
      return;
    }
    BlockHitResult blockTrace = event.getHitResult();
    BlockPos origin = event.getBlockPos();
    BlockState state = event.getBlockState();
    AOEMatchType matchType = AOEMatchType.BREAKING;
    // if we have any modifier that has an AOE interaction, make our match type more liberal
    if (tool.getModifiers().has(TinkerTags.Modifiers.AOE_INTERACTION)) {
      matchType = AOEMatchType.DISPLAY;
    } else if (!IsEffectiveToolHook.isEffective(tool, state)) {
      return;
    }
    UseOnContext context = new UseOnContext(world, player, InteractionHand.MAIN_HAND, stack, blockTrace);
    Iterator<BlockPos> extraBlocks = tool.getHook(ToolHooks.AOE_ITERATOR).getBlocks(tool, context, state, matchType).iterator();
    if (!extraBlocks.hasNext()) {
      return;
    }

    // collect the shapes now, the renderer runs later in the frame; iterators may reuse a mutable position
    CollisionContext collisionContext = event.getCollisionContext();
    List<ExtraOutline> outlines = new ArrayList<>();
    int rendered = 0;
    do {
      BlockPos pos = extraBlocks.next();
      if (world.getWorldBorder().isWithinBounds(pos)) {
        rendered++;
        outlines.add(new ExtraOutline(pos.immutable(), world.getBlockState(pos).getShape(world, pos, collisionContext)));
      }
    } while(rendered < MAX_BLOCKS && extraBlocks.hasNext());
    if (outlines.isEmpty()) {
      return;
    }

    // draw next to the vanilla outline, without replacing it. 26.2: called once per frame with the collector; the outline goes in the same
    // phase as the vanilla one (after terrain for a translucent block)
    event.addCustomRenderer((outlineState, collector, matrices, levelState) -> {
      Vec3 camera = levelState.cameraRenderState.pos;
      boolean afterTerrain = outlineState.isTranslucent();
      // same as the vanilla outline: with the high contrast option, a black secondary outline under a light blue one, else semi-transparent black
      boolean highContrast = outlineState.highContrast();
      if (highContrast) {
        submitOutlines(outlines, matrices, collector, RenderTypes.secondaryBlockOutline(), camera, 0xFF000000, 7.0F, afterTerrain);
      }
      // 26.3: vanilla's outline moved from lines to depth biased lines (high contrast) or translucent lines, without depth write under improved transparency
      RenderType outlineType = highContrast ? RenderTypes.linesDepthBias()
        : Minecraft.getInstance().gameRenderer.useImprovedTransparency() ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
      submitOutlines(outlines, matrices, collector, outlineType, camera, highContrast ? HIGH_CONTRAST_OUTLINE : ARGB.color(102, 0xFF000000), Minecraft.getInstance().getWindow().getAppropriateLineWidth(), afterTerrain);
      return false;
    });
  }

  /**
   * Submits the extra block outlines camera-relative in the given color.
   * 26.2: {@code ShapeRenderer} is gone, outlines go through {@code SubmitNodeCollector#submitShapeOutline}; widths match vanilla {@code LevelRenderer#submitBlockOutline}.
   */
  private static void submitOutlines(List<ExtraOutline> outlines, PoseStack matrices, SubmitNodeCollector collector, RenderType renderType, Vec3 camera, int color, float lineWidth, boolean afterTerrain) {
    for (ExtraOutline outline : outlines) {
      BlockPos pos = outline.pos;
      matrices.pushPose();
      matrices.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
      collector.submitShapeOutline(matrices, outline.shape, renderType, color, lineWidth, afterTerrain);
      matrices.popPose();
    }
  }

  /** Extra block outline extracted for {@link #extractBlockHighlights} */
  private record ExtraOutline(BlockPos pos, VoxelShape shape) {}
  /**
   * Renders the block damage process on the extra blocks.
   * 26.1: {@code BlockRenderDispatcher} and the tripwire stage are gone; the extra blocks are submitted as breaking block models like vanilla
   * {@code LevelRenderer#submitBlockDestroyAnimation}, which draws them into the crumbling buffers with the vanilla ones.
   */
  @SubscribeEvent
  static void renderBlockDamageProgress(SubmitCustomGeometryEvent event) {
    // validate required variables are set
    MultiPlayerGameMode controller = Minecraft.getInstance().gameMode;
    if (controller == null || !controller.isDestroying()) {
      return;
    }
    Level world = Minecraft.getInstance().level;
    Player player = Minecraft.getInstance().player;
    if (world == null || player == null || Minecraft.getInstance().getCameraEntity() == null) {
      return;
    }
    // must have the right tags
    ItemStack stack = player.getMainHandItem();
    if (stack.isEmpty() || !stack.is(TinkerTags.Items.HARVEST)) {
      return;
    }
    // must be targeting a block
    HitResult result = Minecraft.getInstance().hitResult;
    if (result == null || result.getType() != Type.BLOCK) {
      return;
    }
    // must not be broken, must be right interface
    ToolStack tool = ToolStack.from(stack);
    if (tool.isBroken()) {
      return;
    }
    // find breaking progress
    BlockHitResult blockTrace = (BlockHitResult)result;
    BlockPos target = blockTrace.getBlockPos();
    BlockDestructionProgress progress = null;
    // 26.2: the breaking progress moved from LevelRenderer to ClientLevel
    for (Int2ObjectMap.Entry<BlockDestructionProgress> entry : Objects.requireNonNull(Minecraft.getInstance().level).destroyingBlocks.int2ObjectEntrySet()) {
      if (entry.getValue().getPos().equals(target)) {
        progress = entry.getValue();
        break;
      }
    }
    if (progress == null) {
      return;
    }
    // determine extra blocks to highlight
    BlockState state = world.getBlockState(target);
    // must not be broken, and the tool definition must be effective
    if (!IsEffectiveToolHook.isEffective(tool, state)) {
      return;
    }
    UseOnContext context = new UseOnContext(world, player, InteractionHand.MAIN_HAND, stack, blockTrace.withDirection(BlockSideHitListener.getClientSideHit()));
    Iterator<BlockPos> extraBlocks = tool.getHook(ToolHooks.AOE_ITERATOR).getBlocks(tool, context, state, AreaOfEffectIterator.AOEMatchType.BREAKING).iterator();
    if (!extraBlocks.hasNext()) {
      return;
    }

    // finally, submit the blocks
    PoseStack matrices = event.getPoseStack();
    SubmitNodeCollector collector = event.getSubmitNodeCollector();
    BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
    Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
    int progressStage = progress.getProgress();
    List<BlockStateModelPart> parts = new ArrayList<>();
    RandomSource random = RandomSource.createThreadLocalInstance();
    int rendered = 0;
    do {
      BlockPos pos = extraBlocks.next();
      BlockState extraState = world.getBlockState(pos);
      if (extraState.getRenderShape() == RenderShape.MODEL) {
        matrices.pushPose();
        matrices.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        // 26.2: breaking models are submitted as parts, collected like vanilla LevelRenderer#submitBlockDestroyAnimation
        random.setSeed(extraState.getSeed(pos));
        BlockStateModel model = models.get(extraState);
        model.collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, extraState, random, parts);
        // 26.3: the crumbling overlay of a translucent block goes in its own phase, flagged as vanilla does (material flag 1)
        collector.submitBreakingBlockModel(matrices, List.copyOf(parts), progressStage, model.hasMaterialFlag(BlockAndTintGetter.EMPTY, BlockPos.ZERO, extraState, 1));
        parts.clear();
        matrices.popPose();
      }
      rendered++;
    } while (rendered < MAX_BLOCKS && extraBlocks.hasNext());
  }
}
