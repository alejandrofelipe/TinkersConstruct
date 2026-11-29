package slimeknights.mantle.client.render;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

/** A capture off OpenGL submits its copy on its own, so inside a frame it must fail, before the copy is recorded */
class RenderTargetCaptureTest {
  @Test
  void vulkanInsideAFrameFails() {
    assertThatThrownBy(() -> RenderTargetCapture.requireBetweenFrames("Vulkan", () -> true))
      .isInstanceOf(IllegalStateException.class)
      .hasMessageContaining("inside a frame");
  }

  @Test
  void vulkanBetweenFramesPasses() {
    assertThatCode(() -> RenderTargetCapture.requireBetweenFrames("Vulkan", () -> false)).doesNotThrowAnyException();
  }

  /** OpenGL waits on its own sync anywhere, and never asks for the window surface */
  @Test
  void openGlNeverAsksForTheSurface() {
    AtomicInteger asked = new AtomicInteger();
    assertThatCode(() -> RenderTargetCapture.requireBetweenFrames("OpenGL", () -> asked.incrementAndGet() > 0)).doesNotThrowAnyException();
    assertThat(asked).hasValue(0);
  }
}
