package slimeknights.tconstruct.library.client;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import slimeknights.tconstruct.TConstruct;

import java.util.Optional;

/**
 * Render types defined by Tinkers.
 * 1.21.5: no longer extends {@link RenderType}; shader, transparency, cull, depth and write mask state moved into
 * {@link RenderPipeline}s, see {@link Pipelines}.
 * 1.21.11: {@code RenderStateShard} and {@code CompositeState} are gone; each type is a {@link RenderSetup} on the same pipeline.
 */
public class TinkerRenderTypes {
  private TinkerRenderTypes() {}

  /**
   * Render type for the error block that is seen through everything, mostly based on {@link net.minecraft.client.renderer.rendertype.RenderTypes#LINES}.
   * 1.21.11: the line width (window scaled) is set per vertex by the caller.
   * 26.3: render setups lost their output target (vanilla's lines dropped {@code ITEM_ENTITY_TARGET} the same way).
   */
  public static final RenderType ERROR_BLOCK = RenderType.create(
    TConstruct.resourceString("lines"),
    RenderSetup.builder(Pipelines.ERROR_BLOCK)
               .setOitPipelines(Pipelines.ERROR_BLOCK_OIT)
               .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
               .createRenderSetup());

  /**
   * Render pipelines for the above render types. Separate class so pipelines can be registered without loading the
   * render types. The smeltery fluid type moved to Mantle as {@code MantleRenderTypes.FLUID_NO_CULL}.
   */
  @EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT)
  public static class Pipelines {
    private Pipelines() {}

    /**
     * Pipeline for the error block, vanilla lines without depth testing so it shows through everything.
     * 26.1: {@code DepthTestFunction.NO_DEPTH_TEST} is gone; no depth stencil state = no depth test (as vanilla's GUI text snippet).
     * 26.3: the lines snippet no longer carries a color target (26.2 had translucent blending in it) and a pipeline only gets the targets it
     * declares, so the translucent target is set here, as vanilla's {@code LINES_TRANSLUCENT}.
     */
    public static final RenderPipeline ERROR_BLOCK = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
      .withLocation(TConstruct.getResource("pipeline/error_block"))
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withDepthStencilState(Optional.empty())
      .build();

    /**
     * {@link #ERROR_BLOCK} while improved transparency is on: vanilla's {@link RenderPipelines#OIT_LINES_TRANSLUCENT} without the depth test.
     * 26.3: a render type drawn in the translucent phase without such a set crashes the game with that option.
     */
    public static final OitPipelineSet ERROR_BLOCK_OIT = OitPipelineSet.builder(TConstruct.getResource("error_block"), RenderPipeline.builder(RenderPipelines.OIT_LINES_SNIPPET))
      .withoutDepthTest()
      .build();

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
      event.registerPipeline(ERROR_BLOCK);
      event.registerOitPipelineSet(ERROR_BLOCK_OIT);
    }
  }
}
