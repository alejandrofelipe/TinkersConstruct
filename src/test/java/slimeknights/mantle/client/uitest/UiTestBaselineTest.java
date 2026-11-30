package slimeknights.mantle.client.uitest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The pure parts of the suite's baseline reset and state dump: the particle count, where a failed reset is recorded, the dump file */
class UiTestBaselineTest {
  /** 26.2's ParticleEngine#countParticles is a debug string per render type, ending with the total */
  @Test
  void particleTotalReadsTheTotal() {
    assertThat(UiTestBaseline.particleTotal("O 3 T 0 L 12 T 15")).isEqualTo(15);
    assertThat(UiTestBaseline.particleTotal("T 0")).isEqualTo(0);
    assertThat(UiTestBaseline.particleTotal("")).isEqualTo(-1);
    assertThat(UiTestBaseline.particleTotal("T many")).isEqualTo(-1);
  }

  /** A reset that left state fails the scenario that ran before it, appended to an earlier failure; before the first one it fails the setup */
  @Test
  void recordProblemsBlamesThePreviousScenario() {
    Map<String, String> results = new LinkedHashMap<>();
    results.put("mod:ok_one", "ok");
    results.put("mod:failed_one", "fail: close: boom");

    UiTestBaseline.recordProblems(results, "mod:ok_one", List.of("on fire", "HUD hidden"));
    UiTestBaseline.recordProblems(results, "mod:failed_one", List.of("on fire"));
    UiTestBaseline.recordProblems(results, null, List.of("server: ticks frozen"));

    assertThat(results).containsEntry("mod:ok_one", "fail: baseline reset after it: on fire; HUD hidden")
      .containsEntry("mod:failed_one", "fail: close: boom; baseline reset after it: on fire")
      .containsEntry(UiTestSuite.SETUP_RESULT, "fail: baseline reset after it: server: ticks frozen");
  }

  /** The dump of a scenario goes next to its PNG, one section per failure, appended */
  @Test
  void writeDumpAppendsSections(@TempDir Path dir) throws IOException {
    UiTestBaseline.writeDump(dir.toFile(), "some_scenario", "failed during close: boom", List.of("previous scenario: mod:before", "effects: []"));
    UiTestBaseline.writeDump(dir.toFile(), "some_scenario", "baseline reset after it left: on fire", List.of("previous scenario: mod:before"));

    assertThat(Files.readAllLines(dir.resolve("some_scenario.fail.txt"))).containsExactly(
      "failed during close: boom", "  previous scenario: mod:before", "  effects: []",
      "baseline reset after it left: on fire", "  previous scenario: mod:before");
  }
}
