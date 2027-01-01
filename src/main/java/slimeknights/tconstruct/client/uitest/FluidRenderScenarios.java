package slimeknights.tconstruct.client.uitest;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.client.uitest.RenderPathScenarios.RegionStats;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.gametest.SmelteryRigs;
import slimeknights.tconstruct.library.recipe.FluidValues;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.component.SearedTankBlock.TankType;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.tools.entity.FluidEffectProjectile;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

import static slimeknights.mantle.client.uitest.UiTestTags.FLUID;
import static slimeknights.mantle.client.uitest.UiTestTags.RENDER;
import static slimeknights.mantle.client.uitest.UiTestTags.WORLD;

/**
 * uitest scenarios for what Mantle's fluid render types must keep whatever pipeline draws them: fluids ignore the light, the smeltery fluid shows
 * from the inside, and the fluid projectile draws. {@link ImprovedTransparencyScenarios} repeats them with the improved transparency option on.
 */
final class FluidRenderScenarios {
  private FluidRenderScenarios() {}

  /** Same build site as {@link TinkerUiTestScenarios}; these sites start after the last one used there */
  private static final BlockPos SITE = new BlockPos(100, -60, 100);

  /** Least share of a region that must have the fluid color */
  private static final double MIN_SHARE = 0.75;

  /** Tomato red of beetroot soup, an opaque fluid without light */
  private static final IntPredicate RED = color -> ARGB.red(color) >= 60 && ARGB.red(color) - Math.max(ARGB.green(color), ARGB.blue(color)) >= 30;
  /** Blue of water and molten cobalt */
  private static final IntPredicate BLUE = color -> ARGB.blue(color) >= 60 && ARGB.blue(color) - ARGB.red(color) >= 30;
  /** Green of earth slime, a half transparent fluid */
  private static final IntPredicate GREEN = color -> ARGB.green(color) >= 60 && ARGB.green(color) - Math.max(ARGB.red(color), ARGB.blue(color)) >= 20;

  static void register(Consumer<UiTestScenario> register) {
    register.accept(new DarkTanksScenario());
    register.accept(new SmelteryInsideScenario());
    register.accept(new ProjectileScenario());
  }

  private static void assertShare(NativeImage image, float[] region, String description, IntPredicate test, double share) {
    RegionStats stats = RenderPathScenarios.regionStats(image, region, description, test);
    if (stats.share() < share) {
      throw new IllegalStateException(description + " is missing or has the wrong color: " + stats);
    }
  }

  /**
   * No menu: a tank of water (half transparent) and one of beetroot soup (opaque) in a closed stone room without light. Fluids in block entities
   * ignore the light level, so both show their color while the tanks around them are black.
   */
  private static class DarkTanksScenario implements UiTestScenario {
    private static final String NAME = "fluid_in_dark";
    /** North west bottom corner inside the room, which is 5x4x5 */
    private final BlockPos room = SITE.offset(810, 0, 0);
    private final BlockPos water = room.offset(3, 1, 1);
    private final BlockPos soup = room.offset(3, 1, 3);

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.setHudHidden(true);
      ctx.sendCommand("tp @s " + (room.getX() + 0.5) + " " + room.getY() + " " + (room.getZ() + 2.5) + " -90 0");
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockPos from = room.offset(-1, 0, -1), to = room.offset(5, 4, 5);
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
          boolean shell = pos.getX() == from.getX() || pos.getX() == to.getX() || pos.getZ() == from.getZ() || pos.getZ() == to.getZ() || pos.getY() == to.getY();
          level.setBlockAndUpdate(pos, (shell ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        }
        tank(level, water, Fluids.WATER);
        tank(level, soup, TinkerFluids.beetrootSoup.get());
      });
    }

    private static void tank(ServerLevel level, BlockPos pos, Fluid fluid) {
      level.setBlockAndUpdate(pos, TinkerSmeltery.searedTank.get(TankType.FUEL_TANK).defaultBlockState());
      SmelteryRigs.fillTank(level, pos, new FluidStack(fluid, TankType.FUEL_TANK.getCapacity()));
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.lookAt(room.offset(3, 1, 2));
    }

    /** Inside of the narrow window in the west face of a tank */
    private static float[] window(UiTestContext ctx, BlockPos tank) {
      Vec3 corner = Vec3.atLowerCornerOf(tank);
      return RenderPathScenarios.projectedRegion(ctx.mc(), 0, corner.add(0, 0.3, 0.42), corner.add(0, 0.7, 0.58));
    }

    @Override
    public void close(UiTestContext ctx) {
      int light = Objects.requireNonNull(ctx.mc().level).getMaxLocalRawBrightness(room.offset(2, 1, 2));
      if (light > 0) {
        throw new IllegalStateException(NAME + ": the room has light " + light + ", so the fluids could be lit");
      }
      try (NativeImage image = ctx.captureFrame()) {
        assertShare(image, window(ctx, water), NAME + ": water in the dark", BLUE, MIN_SHARE);
        assertShare(image, window(ctx, soup), NAME + ": beetroot soup in the dark", RED, MIN_SHARE);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
    }
  }

  /**
   * No menu: the camera inside a smeltery full of molten cobalt. The fluid type has no culling ({@code MantleRenderTypes#FLUID_NO_CULL}), so the
   * fluid covers the wall; with culling only the seared bricks show.
   */
  private static class SmelteryInsideScenario implements UiTestScenario {
    private static final String NAME = "smeltery_tank_inside";
    private final BlockPos origin = SITE.offset(830, 0, 0);
    private final BlockPos controller = origin.offset(1, 1, 2);
    /** Center of the frame, clear of the hand */
    private static final float[] CENTER = {0.35f, 0.3f, 0.6f, 0.6f};

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.setHudHidden(true);
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        // the saved world persists across runs: start with an empty tank
        level.setBlockAndUpdate(controller, Blocks.AIR.defaultBlockState());
        SmelteryRigs.buildSmeltery(level, origin);
      });
      // inside, facing the north wall
      ctx.sendCommand("tp @s " + (origin.getX() + 1.5) + " " + (origin.getY() + 1) + " " + (origin.getZ() + 1.5) + " 180 0");
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // ticks for the multiblock structure to finish forming, see SmelteryScenario
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.runOnServer(() -> {
        if (!(ctx.serverLevel().getBlockEntity(controller) instanceof HeatingStructureBlockEntity smeltery) || smeltery.getStructure() == null) {
          throw new IllegalStateException(NAME + ": expected a formed smeltery at " + controller + ", found " + ctx.serverLevel().getBlockEntity(controller));
        }
        // two blocks high, so the eye is in the fluid
        int amount = FluidValues.INGOT * 24;
        try (Transaction tx = Transaction.openRoot()) {
          int filled = smeltery.getTank().insert(FluidResource.of(TinkerFluids.moltenCobalt.get()), amount, tx);
          if (filled != amount) {
            throw new IllegalStateException(NAME + ": the smeltery tank accepted only " + filled + "/" + amount + " mB");
          }
          tx.commit();
        }
      });
    }

    @Override
    public void close(UiTestContext ctx) {
      BlockPos eye = BlockPos.containing(ctx.player().getEyePosition());
      if (!eye.equals(origin.offset(1, 2, 1))) {
        throw new IllegalStateException(NAME + ": expected the eye inside the smeltery, found " + eye);
      }
      try (NativeImage image = ctx.captureFrame()) {
        assertShare(image, CENTER, NAME + ": molten cobalt from the inside", BLUE, MIN_SHARE);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
      // out of the smeltery, so the next scenario does not start in the fluid
      ctx.sendCommand("tp @s " + (origin.getX() - 3) + " " + origin.getY() + " " + origin.getZ() + " 0 0");
    }
  }

  /** No menu: two fluid projectiles hanging in the air ({@code FluidEffectProjectileRenderer}), earth slime (half transparent) and beetroot soup (opaque) */
  private static class ProjectileScenario implements UiTestScenario {
    private static final String NAME = "fluid_projectile";
    private final BlockPos pos = SITE.offset(850, 0, 0);
    private final Vec3 slime = new Vec3(pos.getX() + 2.5, pos.getY() + 1.6, pos.getZ());
    private final Vec3 soup = slime.add(0, 0, 1);
    private final List<Entity> spawned = new CopyOnWriteArrayList<>();

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, FLUID, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.setHudHidden(true);
      ctx.sendCommand("tp @s " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5) + " -90 0");
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.runOnServer(() -> {
        spawn(ctx.serverLevel(), slime, TinkerFluids.earthSlime.get());
        spawn(ctx.serverLevel(), soup, TinkerFluids.beetrootSoup.get());
      });
    }

    private void spawn(ServerLevel level, Vec3 position, Fluid fluid) {
      FluidEffectProjectile projectile = new FluidEffectProjectile(level);
      projectile.setPos(position);
      projectile.setNoGravity(true);
      projectile.setFluid(new FluidStack(fluid, FluidValues.INGOT));
      level.addFreshEntity(projectile);
      spawned.add(projectile);
    }

    /** Box of the projectile model, a cross of cubes half a block wide, above the height of the eye: below it the grass is as green as the slime */
    private static float[] region(UiTestContext ctx, Vec3 position) {
      Vec3 center = position.add(0, 0.15, 0);
      double horizon = ctx.player().getEyeY() + 0.02;
      return RenderPathScenarios.projectedRegion(ctx.mc(), 0, new Vec3(center.x, horizon, center.z - 0.25), center.add(0, 0.25, 0.25));
    }

    @Override
    public void close(UiTestContext ctx) {
      try (NativeImage image = ctx.captureFrame()) {
        assertShare(image, region(ctx, slime), NAME + ": earth slime projectile", GREEN, 0.15);
        assertShare(image, region(ctx, soup), NAME + ": beetroot soup projectile", RED, 0.15);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
      List<Entity> entities = List.copyOf(spawned);
      spawned.clear();
      ctx.runOnServer(() -> entities.forEach(Entity::discard));
    }
  }
}
