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

  /** A frame that only changes from row to row correlates fully at every lag: only the expected period tells it from the tiled texture */
  @Test
  void verticalGradientFailsTheCameraTilingCheck() {
    int[][] rows = new int[ROWS][WIDTH];
    for (int y = 0; y < ROWS; y++) {
      Arrays.fill(rows[y], 300 + y / 4);
    }
    Periodicity periodicity = RenderPathScenarios.horizontalPeriodicity(rows, MIN_LAG, MAX_LAG);
    assertThat(periodicity.correlation()).isGreaterThan(0.99);
    assertThat(periodicity.deviation()).isGreaterThan(0.5);
    assertThat(RenderPathScenarios.cameraTilingProblem(periodicity, WIDTH)).isNotNull().contains("period");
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
