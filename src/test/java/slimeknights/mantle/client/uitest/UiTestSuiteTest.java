package slimeknights.mantle.client.uitest;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelSummary;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/** The startup screens the uitest suite gets past on its own: which world backup prompts it confirms, which mod loading warnings fail it */
class UiTestSuiteTest {
  /** The last two runs' PNGs are kept: the current folder becomes the previous one, replacing the older copy */
  @Test
  void rotateScreenshotsKeepsTheLastRun(@TempDir Path dir) throws IOException {
    File current = dir.resolve(UiTestSuite.SCREENSHOT_DIR).toFile();
    File previous = dir.resolve(UiTestSuite.PREVIOUS_SCREENSHOT_DIR).toFile();
    Files.createDirectories(previous.toPath());
    Files.writeString(previous.toPath().resolve("older_run.png"), "older");
    Files.createDirectories(current.toPath());
    Files.writeString(current.toPath().resolve("last_run.png"), "last");

    UiTestSuite.rotateScreenshots(current, previous);

    assertThat(current).doesNotExist();
    assertThat(previous.toPath().resolve("last_run.png")).hasContent("last");
    assertThat(previous.toPath().resolve("older_run.png")).doesNotExist();
  }

  /** The first run ever (no current folder) leaves an existing previous folder alone */
  @Test
  void rotateScreenshotsWithoutAPreviousRunKeepsPrevious(@TempDir Path dir) throws IOException {
    File current = dir.resolve(UiTestSuite.SCREENSHOT_DIR).toFile();
    File previous = dir.resolve(UiTestSuite.PREVIOUS_SCREENSHOT_DIR).toFile();
    Files.createDirectories(previous.toPath());
    Files.writeString(previous.toPath().resolve("older_run.png"), "older");

    UiTestSuite.rotateScreenshots(current, previous);

    assertThat(current).doesNotExist();
    assertThat(previous.toPath().resolve("older_run.png")).hasContent("older");
  }

  /** Vanilla titles the backup prompt {@code selectWorld.backupQuestion.<status>} ({@code WorldOpenFlows#openWorldCheckVersionCompatibility}) */
  @Test
  void confirmsOnlyNonSevereUpgradePrompts() {
    for (LevelSummary.BackupStatus status : LevelSummary.BackupStatus.values()) {
      if (status.shouldBackup()) {
        assertThat(UiTestSuite.isPlainUpgradePrompt("selectWorld.backupQuestion." + status.getTranslationKey()))
          .as(status.name()).isEqualTo(!status.isSevere());
      }
    }
    assertThat(UiTestSuite.isPlainUpgradePrompt("selectWorld.backupQuestion.downgrade")).isFalse();
    // WorldOpenFlows#askForBackup: experimental settings or an old customized world
    assertThat(UiTestSuite.isPlainUpgradePrompt("selectWorld.backupQuestion.experimental")).isFalse();
    assertThat(UiTestSuite.isPlainUpgradePrompt("selectWorld.backupQuestion.customized")).isFalse();
    assertThat(UiTestSuite.isPlainUpgradePrompt("")).isFalse();
  }

  /** 26.2: a file fixing upgrade ends on {@code ConfirmScreen("upgradeWorld.done")} ({@code WorldOpenFlows#upgradeAndOpenWorld}); only that one is joined */
  @Test
  void joinsOnlyAfterTheUpgradeDonePrompt() {
    assertThat(UiTestSuite.isUpgradeDonePrompt("upgradeWorld.done")).isTrue();
    assertThat(UiTestSuite.isUpgradeDonePrompt("upgradeWorld.joinNow")).isFalse();
    assertThat(UiTestSuite.isUpgradeDonePrompt("upgradeWorld.canceled.title")).isFalse();
    assertThat(UiTestSuite.isUpgradeDonePrompt("selectWorld.backupQuestion.file_fixing_required")).isFalse();
    assertThat(UiTestSuite.isUpgradeDonePrompt("")).isFalse();
  }

  /**
   * The suite answers both world prompts through private vanilla fields; a rename or type change would only show when the committed world
   * next needs an upgrade (the run then stalls on the prompt). Constructing the screens needs a running client, so the lookups are checked.
   */
  @Test
  void worldPromptCallbacksResolve() {
    assertThat(UiTestSuite.CONFIRM_CALLBACK.get().getType()).isEqualTo(BooleanConsumer.class);
    assertThat(UiTestSuite.BACKUP_PROCEED.get().getType()).isEqualTo(BackupConfirmScreen.Listener.class);
  }

  /**
   * The uitest window must not take the focus: 26.3 (SDL) {@code SDL_HINT_WINDOW_ACTIVATE_WHEN_SHOWN} set to {@code "0"} before the game
   * creates its window (the GLFW version checked {@code GLFW_FOCUS_ON_SHOW} off before the show)
   */
  @Test
  void windowFocusProblemNeedsActivateWhenShownOffBeforeTheWindow() {
    assertThat(UiTestWindow.focusProblem("0", true)).isNull();
    // never set (the hook did not run), set too late (early loading window, already created and focused), or set but still on
    assertThat(UiTestWindow.focusProblem("1", null)).contains("never set");
    assertThat(UiTestWindow.focusProblem(null, null)).contains("never set");
    assertThat(UiTestWindow.focusProblem("0", false)).contains("after the game window was created");
    assertThat(UiTestWindow.focusProblem("1", true)).contains("expected 0");
    assertThat(UiTestWindow.focusProblem(null, true)).contains("expected 0");
  }

  /** A forced backend that fails to start makes vanilla fall back to the other one ({@code Minecraft} catches {@code BackendCreationException}) */
  @Test
  void backendMismatchOnlyWhenAForcedBackendDiffers() {
    // positive control: the fallback the check exists for
    assertThat(UiTestSuite.backendMismatch("vulkan", "OpenGL")).isTrue();
    assertThat(UiTestSuite.backendMismatch("opengl", "Vulkan")).isTrue();
    // the forced backend started; property values are lower case, DeviceInfo#backendName is capitalized
    assertThat(UiTestSuite.backendMismatch("vulkan", "Vulkan")).isFalse();
    assertThat(UiTestSuite.backendMismatch("OpenGL", "OpenGL")).isFalse();
    assertThat(UiTestSuite.backendMismatch(" vulkan ", "Vulkan")).isFalse();
    // nothing forced
    assertThat(UiTestSuite.backendMismatch(null, "OpenGL")).isFalse();
    assertThat(UiTestSuite.backendMismatch("", "Vulkan")).isFalse();
    assertThat(UiTestSuite.backendMismatch("  ", "Vulkan")).isFalse();
    assertThat(UiTestSuite.backendMismatch("default", "Vulkan")).isFalse();
    assertThat(UiTestSuite.backendMismatch("DEFAULT", "OpenGL")).isFalse();
  }

  @Test
  void ownModWarningsKeepsOnlyOurMods() {
    // the canonical constructor: withAffectedMod also reads the mod's file, which the stub doesn't have
    ModLoadingIssue ours = new ModLoadingIssue(ModLoadingIssue.Severity.WARNING, "fml.modloadingissue.test", List.of("a"), null, null, null, mod("tconstruct"));
    ModLoadingIssue theirs = new ModLoadingIssue(ModLoadingIssue.Severity.WARNING, "fml.modloadingissue.other", List.of(), null, null, null, mod("craftingtweaks"));
    ModLoadingIssue unattributed = ModLoadingIssue.warning("fml.modloadingissue.none");
    List<String> own = UiTestSuite.ownModWarnings(List.of(ours, theirs, unattributed), Set.of("mantle", "tconstruct"));
    assertThat(own).containsExactly("tconstruct: fml.modloadingissue.test [a]");
    assertThat(UiTestSuite.ownModWarnings(List.of(theirs, unattributed), Set.of("mantle", "tconstruct"))).isEmpty();
  }

  @Test
  void ownModWarningsMatchesIssuesAttributedByModFile() {
    // no affected mod, only the file: any mod of the file counts
    ModLoadingIssue ourFile = new ModLoadingIssue(ModLoadingIssue.Severity.WARNING, "fml.modloadingissue.file", List.of(), null, null, modFile("other", "mantle"), null);
    ModLoadingIssue theirFile = new ModLoadingIssue(ModLoadingIssue.Severity.WARNING, "fml.modloadingissue.file", List.of(), null, null, modFile("balm"), null);
    // the affected mod wins over its file
    ModLoadingIssue theirModInOurFile = new ModLoadingIssue(ModLoadingIssue.Severity.WARNING, "fml.modloadingissue.mod", List.of(), null, null, modFile("tconstruct"), mod("craftingtweaks"));
    List<String> own = UiTestSuite.ownModWarnings(List.of(ourFile, theirFile, theirModInOurFile), Set.of("mantle", "tconstruct"));
    assertThat(own).containsExactly("mantle: fml.modloadingissue.file []");
  }

  @Test
  void selectAppliesEachFilterAndTheirIntersection() {
    UiTestScenario station = scenario("station_reflow", UiTestTags.GUI);
    UiTestScenario jei = scenario("jei_melting_category", UiTestTags.JEI, UiTestTags.GUI);
    UiTestScenario compat = scenario("crafting_tweaks_rotate", UiTestTags.COMPAT);
    UiTestScenario book = scenario("book_export", UiTestTags.BOOK);
    List<UiTestScenario> all = List.of(station, jei, compat, book);
    // unset or blank runs everything
    assertThat(UiTestSuite.select(all, null, null)).containsExactlyElementsOf(all);
    assertThat(UiTestSuite.select(all, " ", "")).containsExactlyElementsOf(all);
    // id substrings, any token
    assertThat(UiTestSuite.select(all, "station_,book", null)).containsExactly(station, book);
    // tags, any listed tag, spaces trimmed
    assertThat(UiTestSuite.select(all, null, "jei, compat")).containsExactly(jei, compat);
    assertThat(UiTestSuite.select(all, null, "gui")).containsExactly(station, jei);
    // both given: intersection
    assertThat(UiTestSuite.select(all, "jei_,book", "gui")).containsExactly(jei);
    assertThat(UiTestSuite.select(all, "book", "jei")).isEmpty();
  }

  @Test
  void filterFailsOnUnknownTagsAndEmptySelections() {
    UiTestScenario station = scenario("station_reflow", UiTestTags.GUI);
    UiTestScenario book = scenario("book_export", UiTestTags.BOOK);
    List<UiTestScenario> all = List.of(station, book);
    Set<String> known = Set.of(UiTestTags.GUI, UiTestTags.BOOK, UiTestTags.JEI);
    // no filter: fine, even with nothing registered
    assertThat(failure(all, null, null, known)).isNull();
    assertThat(failure(List.of(), null, " ", known)).isNull();
    // filters keeping something: fine
    assertThat(failure(all, "station_", null, known)).isNull();
    assertThat(failure(all, null, "book", known)).isNull();
    // a typo in the id filter, a known tag no scenario has, an empty intersection: nothing kept, fails
    assertThat(failure(all, "typo", null, known)).startsWith("fail: ").contains("mantle.uitest.only=typo").contains("matched no scenarios");
    assertThat(failure(all, null, "jei", known)).startsWith("fail: ").contains("matched no scenarios");
    assertThat(failure(all, "station_", "book", known)).startsWith("fail: ").contains("matched no scenarios");
    // an unknown tag fails even when another listed tag keeps scenarios
    assertThat(failure(all, null, "gui,guii", known)).startsWith("fail: ").contains("unknown tag(s) [guii]").doesNotContain("matched no scenarios");
    // both problems at once
    assertThat(failure(all, null, "guii", known)).contains("unknown tag(s) [guii]").contains("matched no scenarios");
  }

  /** The filter failure for the selection the suite would make */
  private static String failure(List<UiTestScenario> all, String only, String tags, Set<String> known) {
    return UiTestSuite.filterFailure(UiTestSuite.select(all, only, tags).size(), only, tags, known);
  }

  @Test
  void heldModifierMovesTheCaptureBackToTheTickBefore() {
    // past or at the capture tick: back to the tick before it, so a capture needs a tick after the release
    assertThat(UiTestSuite.heldPhaseTicks(20, 20)).isEqualTo(19);
    assertThat(UiTestSuite.heldPhaseTicks(27, 20)).isEqualTo(19);
    // earlier in the wait: unchanged, never moved forward
    assertThat(UiTestSuite.heldPhaseTicks(19, 20)).isEqualTo(19);
    assertThat(UiTestSuite.heldPhaseTicks(3, 20)).isEqualTo(3);
    // no settle wait: before the first tick
    assertThat(UiTestSuite.heldPhaseTicks(0, 0)).isEqualTo(-1);
  }

  @Test
  void suiteTimeoutNamesTheModifierHold() {
    assertThat(UiTestSuite.suiteTimeoutResult(0)).isEqualTo("fail: suite timeout");
    assertThat(UiTestSuite.suiteTimeoutResult(4321)).startsWith("fail: suite timeout").contains("Shift, Ctrl or Alt").contains("4321 tick(s)");
  }

  @Test
  void tagProblemsNeedOneKnownTag() {
    Set<String> known = Set.of(UiTestTags.GUI, UiTestTags.JEI);
    assertThat(UiTestTags.problems(Set.of(UiTestTags.GUI), known)).isEmpty();
    assertThat(UiTestTags.problems(Set.of(), known)).containsExactly("no tags");
    assertThat(UiTestTags.problems(Set.of(UiTestTags.GUI, "guii"), known)).containsExactly("unknown tag 'guii'");
    // the shared vocabulary is registered by Mantle itself
    assertThat(UiTestTags.known()).contains(UiTestTags.SMOKE, UiTestTags.SUITE, UiTestTags.GUI, UiTestTags.WORLD, UiTestTags.RENDER,
                                            UiTestTags.FLUID, UiTestTags.JEI, UiTestTags.BOOK, UiTestTags.COMPAT);
  }

  /** Scenario stub with an id and tags, never run */
  private static UiTestScenario scenario(String path, String... tags) {
    Set<String> tagSet = Set.of(tags);
    return new UiTestScenario() {
      @Override
      public Identifier id() {
        return Identifier.fromNamespaceAndPath("test", path);
      }

      @Override
      public Set<String> tags() {
        return tagSet;
      }

      @Override
      public void prepare(UiTestContext ctx) {}

      @Override
      public void open(UiTestContext ctx) {}

      @Override
      public String toString() {
        return path;
      }
    };
  }

  /** Mod file stub answering only its mod infos */
  private static IModFile modFile(String... ids) {
    List<IModInfo> infos = Arrays.stream(ids).map(UiTestSuiteTest::mod).toList();
    return (IModFile) Proxy.newProxyInstance(IModFile.class.getClassLoader(), new Class<?>[] {IModFile.class}, (proxy, method, args) -> switch (method.getName()) {
      case "getModInfos" -> infos;
      case "toString" -> "file" + infos;
      case "hashCode" -> System.identityHashCode(proxy);
      case "equals" -> proxy == args[0];
      default -> throw new UnsupportedOperationException(method.getName());
    });
  }

  /** A final check fails the run with its problem or when it throws, and a passing one adds no result */
  @Test
  void finalChecksRecordOnlyFailures() {
    Map<String, String> results = new LinkedHashMap<>();
    results.put("mod:scenario", "ok");
    Map<Identifier, Supplier<String>> checks = new LinkedHashMap<>();
    checks.put(Identifier.fromNamespaceAndPath("mod", "passing"), () -> null);
    checks.put(Identifier.fromNamespaceAndPath("mod", "failing"), () -> "2 unblamed failures");
    checks.put(Identifier.fromNamespaceAndPath("mod", "throwing"), () -> {
      throw new IllegalStateException("broken check");
    });

    UiTestSuite.runFinalChecks(results, checks);

    assertThat(results).containsOnlyKeys("mod:scenario", "mod:failing", "mod:throwing");
    assertThat(results.get("mod:failing")).isEqualTo("fail: 2 unblamed failures");
    assertThat(results.get("mod:throwing")).startsWith("fail: check threw ").contains("broken check");
  }

  /** Mod info stub answering only its mod id */
  private static IModInfo mod(String id) {
    return (IModInfo) Proxy.newProxyInstance(IModInfo.class.getClassLoader(), new Class<?>[] {IModInfo.class}, (proxy, method, args) -> switch (method.getName()) {
      case "getModId", "toString" -> id;
      case "hashCode" -> id.hashCode();
      case "equals" -> proxy == args[0];
      default -> throw new UnsupportedOperationException(method.getName());
    });
  }
}
