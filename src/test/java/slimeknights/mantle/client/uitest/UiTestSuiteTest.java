package slimeknights.mantle.client.uitest;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure helpers of Mantle's {@link UiTestSuite} (the suite itself runs in a client, see runClientUiTest) */
class UiTestSuiteTest {
  @Test
  void heldModifierMovesTheCaptureBackToTheTickBefore() {
    assertThat(UiTestSuite.heldPhaseTicks(20, 20)).isEqualTo(19);
    assertThat(UiTestSuite.heldPhaseTicks(27, 20)).isEqualTo(19);
    assertThat(UiTestSuite.heldPhaseTicks(19, 20)).isEqualTo(19);
    assertThat(UiTestSuite.heldPhaseTicks(3, 20)).isEqualTo(3);
    assertThat(UiTestSuite.heldPhaseTicks(0, 0)).isEqualTo(-1);
  }

  @Test
  void suiteTimeoutNamesTheModifierHold() {
    assertThat(UiTestSuite.suiteTimeoutResult(0)).isEqualTo("fail: suite timeout");
    assertThat(UiTestSuite.suiteTimeoutResult(4321)).startsWith("fail: suite timeout").contains("Shift, Ctrl or Alt").contains("4321 tick(s)");
  }
}
