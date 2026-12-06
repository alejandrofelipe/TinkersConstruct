package slimeknights.tconstruct.library.client;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 2D review, fix C: 26.3 pipelines only get the color targets they declare, and the vanilla lines snippet no longer declares one (26.2
 * carried translucent blending in it). Without a target the smeltery error outline does not render.
 */
class TinkerRenderTypesTest {
  @Test
  void errorBlockPipeline_hasTranslucentColorTarget() {
    assertThat(TinkerRenderTypes.Pipelines.ERROR_BLOCK.getColorTargetStates())
      .as("color targets of the error block pipeline")
      .containsExactly(new ColorTargetState(BlendFunction.TRANSLUCENT));
  }
}
