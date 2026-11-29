package slimeknights.tconstruct.client.uitest;

import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.client.uitest.RenderPathScenarios.Periodicity;
import slimeknights.tconstruct.test.BaseMcTest;

import java.util.Arrays;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The periodicity measure behind the {@code fluid_camera_overlay} uitest assert */
class RenderPathScenariosTest extends BaseMcTest {
  private static final int WIDTH = 1280, ROWS = 180, MIN_LAG = WIDTH / 8, MAX_LAG = WIDTH * 3 / 5;

  /** A 16x16 texel texture tiled every {@code period} pixels, each texel one or two brightness steps off the fog, as the 10 % overlay draws it */
  private static int[][] faintTiles(double period) {
    Random random = new Random(42);
    int[] texels = new int[16 * 16];
    for (int i = 0; i < texels.length; i++) {
      texels[i] = random.nextInt(3);
    }
    int[][] rows = new int[ROWS][WIDTH];
    for (int y = 0; y < ROWS; y++) {
      for (int x = 0; x < WIDTH; x++) {
        int u = (int) (x * 16 / period) % 16, v = (int) (y * 4 * 16 / period) % 16;
        rows[y][x] = 340 + texels[v * 16 + u];
      }
    }
    return rows;
  }

  @Test
  void faintTiledTextureRepeatsAtItsPeriod() {
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(faintTiles(514.3), MIN_LAG, MAX_LAG);
    assertThat(periodicity.lag()).isBetween(512, 516);
    assertThat(periodicity.correlation()).isGreaterThan(0.95);
    assertThat(periodicity.deviation()).isGreaterThan(0.5);
  }

  @Test
  void flatFrameHasNoPeriod() {
    int[][] rows = new int[ROWS][WIDTH];
    for (int[] row : rows) {
      Arrays.fill(row, 343);
    }
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(rows, MIN_LAG, MAX_LAG);
    assertThat(periodicity.correlation()).isZero();
    assertThat(periodicity.deviation()).isZero();
  }

  @Test
  void faintTilesPassTheCameraTilingCheck() {
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(faintTiles(514.3), MIN_LAG, MAX_LAG);
    assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).isNull();
  }

  /** A frame that only changes from row to row has nothing left once the row means are out: no contrast, no correlation */
  @Test
  void verticalGradientFailsTheCameraTilingCheck() {
    int[][] rows = new int[ROWS][WIDTH];
    for (int y = 0; y < ROWS; y++) {
      Arrays.fill(rows[y], 300 + y / 4);
    }
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(rows, MIN_LAG, MAX_LAG);
    assertThat(periodicity.correlation()).isZero();
    assertThat(periodicity.deviation()).isZero();
    assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).isNotNull();
  }

  /**
   * A vertical gradient with noise on top: with the raw brightness the gradient correlates at about 1 at every lag and the noise picks the best lag,
   * landing in the accepted period window for about 40 % of the lags searched. With the row means out only the noise is left, which does not repeat.
   */
  @Test
  void noisyVerticalGradientFailsTheCameraTilingCheck() {
    Random random = new Random(11);
    int[][] rows = new int[ROWS][WIDTH];
    for (int y = 0; y < ROWS; y++) {
      for (int x = 0; x < WIDTH; x++) {
        rows[y][x] = 300 + y / 4 + random.nextInt(3);
      }
    }
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(rows, MIN_LAG, MAX_LAG);
    assertThat(periodicity.correlation()).isLessThan(0.2);
    assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).isNotNull().contains("correlation");
  }

  /** The tiled texture over a fog gradient still shows its period: the gradient goes with the row means */
  @Test
  void faintTilesOverAVerticalGradientPassTheCameraTilingCheck() {
    int[][] rows = faintTiles(514.3);
    for (int y = 0; y < ROWS; y++) {
      for (int x = 0; x < WIDTH; x++) {
        rows[y][x] += y / 4;
      }
    }
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(rows, MIN_LAG, MAX_LAG);
    assertThat(periodicity.lag()).isBetween(512, 516);
    assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).isNull();
  }

  /**
   * A horizontal gradient with noise survives the row means and correlates with itself at every lag (over 0.9), so only the period window rejects it.
   * The correlation falls as the lag grows (the overlapping stretch of the ramp gets shorter, so the noise weighs more) and peaks where the brightness
   * steps of the quantized ramp line up: the search minimum for steps of 4 and 16 pixels, three steps (192) for steps of 64. For the peak to reach
   * the window (0.30 of the width) the steps must be about 128 pixels wide or more, i.e. the ramp spans 10 brightness levels or fewer, and then
   * noise of one level keeps the correlation under 0.9 (about 0.89 for steps of 128).
   */
  @Test
  void noisyHorizontalGradientFailsTheCameraTilingCheck() {
    for (int divisor : new int[] {4, 16, 64, 128}) {
      Random random = new Random(divisor);
      int[][] rows = new int[ROWS][WIDTH];
      for (int[] row : rows) {
        for (int x = 0; x < WIDTH; x++) {
          row[x] = 300 + x / divisor + random.nextInt(3);
        }
      }
      Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(rows, MIN_LAG, MAX_LAG);
      if (divisor < 128) {
        assertThat(periodicity.correlation()).as("ramp x / %d", divisor).isGreaterThan(0.9);
        assertThat(periodicity.lag() / (double) WIDTH).as("ramp x / %d", divisor).isLessThan(RenderPathScenarios.MIN_TILING_PERIOD);
      } else {
        assertThat(periodicity.correlation()).as("ramp x / %d", divisor).isLessThan(RenderPathScenarios.MIN_TILING_CORRELATION);
      }
      assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).as("ramp x / %d", divisor).isNotNull();
    }
  }

  @Test
  void degenerateRegionFails() {
    // a face seen edge on: zero width
    assertThatThrownBy(() -> RenderPathScenarios.pixelBounds(new float[] {0.5f, 0.2f, 0.5f, 0.8f}, WIDTH, 720, "edge on face"))
      .isInstanceOf(IllegalStateException.class).hasMessageContaining("edge on face");
    // 3 x 3 pixels
    assertThatThrownBy(() -> RenderPathScenarios.pixelBounds(new float[] {0, 0, 3f / WIDTH, 3f / 720}, WIDTH, 720, "tiny"))
      .isInstanceOf(IllegalStateException.class);
    assertThat(RenderPathScenarios.pixelBounds(new float[] {0, 0, 4f / WIDTH, 4f / 720}, WIDTH, 720, "smallest")).containsExactly(0, 0, 4, 4);
  }

  @Test
  void noiseHasNoStrongPeriod() {
    Random random = new Random(7);
    int[][] rows = new int[ROWS][WIDTH];
    for (int[] row : rows) {
      for (int x = 0; x < WIDTH; x++) {
        row[x] = 340 + random.nextInt(3);
      }
    }
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(rows, MIN_LAG, MAX_LAG);
    assertThat(periodicity.deviation()).isGreaterThan(0.5);
    assertThat(periodicity.correlation()).isLessThan(0.2);
  }
}
