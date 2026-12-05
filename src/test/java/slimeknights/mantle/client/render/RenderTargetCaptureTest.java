package slimeknights.mantle.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.GpuDevice;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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

  /**
   * The capture itself checks the precondition first: inside a frame off OpenGL it fails before reading the target or recording anything on the
   * device (removing the {@code requireBetweenFrames} call from {@code capture} makes it read the target and fail differently).
   */
  @Test
  void captureChecksThePreconditionBeforeTouchingTheTarget() {
    DeviceInfo info = mock(DeviceInfo.class);
    when(info.backendName()).thenReturn("Vulkan");
    GpuDevice device = mock(GpuDevice.class);
    when(device.getDeviceInfo()).thenReturn(info);
    RenderTarget target = mock(RenderTarget.class);
    assertThatThrownBy(() -> RenderTargetCapture.capture(target, true, device, () -> true))
      .isInstanceOf(IllegalStateException.class)
      .hasMessageContaining("inside a frame");
    verifyNoInteractions(target);
    verify(device, never()).createCommandEncoder();
  }

  /** OpenGL waits on its own sync anywhere, and never asks for the window surface */
  @Test
  void openGlNeverAsksForTheSurface() {
    AtomicInteger asked = new AtomicInteger();
    assertThatCode(() -> RenderTargetCapture.requireBetweenFrames("OpenGL", () -> asked.incrementAndGet() > 0)).doesNotThrowAnyException();
    assertThat(asked).hasValue(0);
  }
}
