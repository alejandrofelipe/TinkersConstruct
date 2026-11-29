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

  /** A horizontal ramp one brightness level up every {@code step} pixels, plus noise of 0 to {@code noise - 1} levels (none if 0) from the seed */
  private static int[][] horizontalRamp(int step, int noise, long seed) {
    Random random = new Random(seed);
    int[][] rows = new int[ROWS][WIDTH];
    for (int[] row : rows) {
      for (int x = 0; x < WIDTH; x++) {
        row[x] = 300 + x / step + (noise > 0 ? random.nextInt(noise) : 0);
      }
    }
    return rows;
  }

  /**
   * A horizontal gradient survives the row means and correlates with itself at every lag; the correlation falls as the lag grows (the overlapping
   * stretch of the ramp gets shorter, so the noise weighs more) and peaks where the brightness steps of the quantized ramp line up. For steps of 4 to
   * 128 pixels with noise of 0 to 2 levels that peak is at 0.125 to 0.151 of the width, below the period window, which rejects them; the correlation
   * is over 0.9 for steps of 4, 16 and 64 (0.9999, 0.998, 0.973), so only the window rejects those. Measured over 15 seeds per step (60 for 128),
   * the peak's period varies by 0.002 of the width at most, so the fixed seeds are not lucky ones. Steps of 128 also correlate under 0.9 (0.892 to
   * 0.894 over the 60 seeds): a margin of 0.006 only, so that is not asserted.
   */
  @Test
  void noisyNarrowStepGradientFailsOnThePeriodWindow() {
    for (int step : new int[] {4, 16, 64, 128}) {
      Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(horizontalRamp(step, 3, step), MIN_LAG, MAX_LAG);
      if (step < 128) {
        assertThat(periodicity.correlation()).as("ramp x / %d", step).isGreaterThan(0.95);
      }
      assertThat(periodicity.lag() / (double) WIDTH).as("ramp x / %d", step).isLessThan(0.2);
      assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).as("ramp x / %d", step).isNotNull();
    }
  }

  /**
   * Steps of 400 to 500 pixels line up inside the period window, and only noise of about the step size rejects them: with noise of one level
   * (0 or 1) the correlation is 0.53 to 0.63 over 30 seeds per step, far under 0.9.
   */
  @Test
  void noisyWideStepGradientFailsOnCorrelation() {
    for (int step : new int[] {400, 450, 500}) {
      Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(horizontalRamp(step, 2, step), MIN_LAG, MAX_LAG);
      assertThat(periodicity.correlation()).as("ramp x / %d", step).isLessThan(0.75);
      assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).as("ramp x / %d", step).isNotNull();
    }
  }

  /**
   * Known limit, pinned: clean bands 400 to 500 pixels wide correlate 1.0 at periods of 0.31 to 0.39 of the width and pass the check. Acceptable
   * because the frame under the fluid camera overlay is the flat fog of the fluid, with no gradient; this case fails if the check gets stricter.
   */
  @Test
  void cleanWideBandsPassTheCameraTilingCheck() {
    for (int step : new int[] {400, 500}) {
      Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(horizontalRamp(step, 0, 0), MIN_LAG, MAX_LAG);
      assertThat(periodicity.lag()).as("bands of %d", step).isEqualTo(step);
      assertThat(periodicity.correlation()).as("bands of %d", step).isGreaterThan(0.999);
      assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).as("bands of %d", step).isNull();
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
