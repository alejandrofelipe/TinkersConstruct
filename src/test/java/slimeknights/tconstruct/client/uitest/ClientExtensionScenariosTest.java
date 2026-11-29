package slimeknights.tconstruct.client.uitest;

import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.client.uitest.RenderPathScenarios.RegionStats;
import slimeknights.tconstruct.test.BaseMcTest;

import static org.assertj.core.api.Assertions.assertThat;

/** The square color check behind the {@code potion_fluid_tint} uitest, with the averages and red deviations measured on 26.2 */
class ClientExtensionScenariosTest extends BaseMcTest {
  private static final int MAGENTA = 0xFFF800F8;

  private static RegionStats square(int average, double redDeviation) {
    return new RegionStats(14400, 14400, 22, redDeviation, average);
  }

  @Test
  void tintedSquaresFollowTheirTint() {
    assertThat(ClientExtensionScenarios.followsTint(square(0xFF2DD0E2, 5.32), 0xFF33EBFF)).as("swiftness").isTrue();
    assertThat(ClientExtensionScenarios.followsTint(square(0xFFE28700, 26.60), 0xFFFF9900)).as("fire resistance").isTrue();
    assertThat(ClientExtensionScenarios.followsTint(square(0xFFDC00DC, 25.81), MAGENTA)).as("empty potion, texture color").isTrue();
  }

  /** The missing model checker averages magenta at half brightness: the old check (red and blue 60 over green) took it for the empty potion */
  @Test
  void missingModelDoesNotFollowTheTextureColor() {
    assertThat(ClientExtensionScenarios.followsTint(square(0xFF7C007C, 124), MAGENTA)).isFalse();
    // either half of the check alone rejects it
    assertThat(ClientExtensionScenarios.followsTint(square(0xFF7C007C, 10), MAGENTA)).as("brightness ratio 0.5").isFalse();
    assertThat(ClientExtensionScenarios.followsTint(square(0xFFDC00DC, 124), MAGENTA)).as("checker deviation").isFalse();
  }

  @Test
  void wrongTintIsRejected() {
    // the fire resistance square against the swiftness tint, and a grey square against a colored tint
    assertThat(ClientExtensionScenarios.followsTint(square(0xFFE28700, 26.60), 0xFF33EBFF)).isFalse();
    assertThat(ClientExtensionScenarios.followsTint(square(0xFF808080, 5), 0xFFFF9900)).isFalse();
  }
}
