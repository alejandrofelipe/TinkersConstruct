package slimeknights.tconstruct.client.uitest;

import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.OptionInstance;
import net.minecraft.resources.Identifier;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.mantle.client.uitest.UiTestTags;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Runs the scenarios that draw our own translucent render types a second time with the improved transparency video option on ({@code <name>_oit}).
 * 26.3: the option (also part of the Fabulous preset) draws translucent geometry order independently, through other pipelines
 * ({@code RenderSetup#setOitPipelines}); a render type without them crashes the client. The checks are those of the normal run, as the option must
 * not change what these scenarios look for.
 */
final class ImprovedTransparencyScenarios {
  private ImprovedTransparencyScenarios() {}

  /** Names of the scenarios to repeat */
  static final Set<String> REPEATED = Set.of(
    // tank fluids, faucets, channels and casting
    "fluid_blocks", "fluid_depth_test", "fluid_in_dark", "casting_pour", "fluid_projectile",
    // the smeltery tank, whose fluid shows from both sides
    "smeltery_tank_world", "smeltery_tank_inside",
    // lines
    "smeltery_error_outline", "smeltery_expand_outline", "aoe_outline_translucent");

  /** Registers the repeated ones of the scenarios */
  static void register(Consumer<UiTestScenario> register, List<UiTestScenario> scenarios) {
    for (UiTestScenario scenario : scenarios) {
      if (REPEATED.contains(scenario.id().getPath())) {
        register.accept(new ImprovedTransparencyScenario(scenario));
      }
    }
  }

  /** Runs another scenario with improved transparency on */
  private static class ImprovedTransparencyScenario implements UiTestScenario {
    private final UiTestScenario scenario;
    private boolean previous;
    private GraphicsPreset previousPreset = GraphicsPreset.CUSTOM;

    private ImprovedTransparencyScenario(UiTestScenario scenario) {
      this.scenario = scenario;
    }

    @Override
    public Identifier id() {
      return scenario.id().withSuffix("_oit");
    }

    @Override
    public Set<String> tags() {
      Set<String> tags = new HashSet<>(scenario.tags());
      tags.remove(UiTestTags.SMOKE);
      return tags;
    }

    private static OptionInstance<Boolean> option(UiTestContext ctx) {
      return ctx.mc().options.improvedTransparency();
    }

    @Override
    public void prepare(UiTestContext ctx) {
      previous = option(ctx).get();
      previousPreset = ctx.mc().options.graphicsPreset().get();
      option(ctx).set(true);
      scenario.prepare(ctx);
    }

    @Override
    public int prepareSettleTicks() {
      // changing the option builds every chunk again
      return Math.max(40, scenario.prepareSettleTicks());
    }

    @Override
    public void open(UiTestContext ctx) {
      scenario.open(ctx);
    }

    @Override
    public int settleTicks() {
      return scenario.settleTicks();
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!ctx.mc().gameRenderer.useImprovedTransparency()) {
        throw new IllegalStateException(id().getPath() + ": the frame was drawn without improved transparency");
      }
      scenario.close(ctx);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      try {
        scenario.cleanup(ctx);
      } finally {
        option(ctx).set(previous);
        // changing the option made the preset custom
        ctx.mc().options.graphicsPreset().set(previousPreset);
      }
    }
  }
}
