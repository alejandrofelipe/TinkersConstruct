package slimeknights.tconstruct.client.uitest;

import com.google.common.collect.Ordering;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.gadgets.TinkerGadgets;
import slimeknights.tconstruct.gametest.SmelteryRigs;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.smeltery.block.controller.ControllerBlock;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

import static slimeknights.mantle.client.uitest.UiTestTags.FLUID;
import static slimeknights.mantle.client.uitest.UiTestTags.GUI;
import static slimeknights.mantle.client.uitest.UiTestTags.RENDER;
import static slimeknights.mantle.client.uitest.UiTestTags.WORLD;

/**
 * uitest scenarios for render paths M8 (MC 26.2) rewrote onto the submit collector and the new GUI extract hooks, each with a pixel assert on the
 * captured frame (end-of-milestone review): the smeltery error block outline, the transparent block screen overlay, the in-fluid camera overlay
 * and the Tinkers mob effect icons in the HUD and the inventory. The AOE extra block breaking overlay is asserted by {@code aoe_outline}.
 */
final class RenderPathScenarios {
  private RenderPathScenarios() {}

  /** Same build site as {@link TinkerUiTestScenarios}; these sites start after the last one used there */
  private static final BlockPos SITE = new BlockPos(100, -60, 100);

  static void register(Consumer<UiTestScenario> register) {
    register.accept(new SmelteryErrorOutlineScenario());
    register.accept(new SmelteryExpandOutlineScenario());
    register.accept(new TransparentOverlayScenario());
    register.accept(new FluidCameraOverlayScenario());
    register.accept(new EffectIconsHudScenario());
    register.accept(new EffectIconsInventoryScenario());
  }


  /* Frame helpers */

  /**
   * Region of the frame covering the given world points as the camera of the last frame projects them, as fractions of the frame, shrunk toward its
   * center by {@code shrink} of its size on each side (negative grows it).
   */
  static float[] projectedRegion(Minecraft mc, double shrink, Vec3... points) {
    double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
    for (Vec3 point : points) {
      // normalized device coordinates, y up
      Vec3 ndc = mc.gameRenderer.projectPointToScreen(point);
      double x = (ndc.x + 1) / 2;
      double y = (1 - ndc.y) / 2;
      minX = Math.min(minX, x);
      minY = Math.min(minY, y);
      maxX = Math.max(maxX, x);
      maxY = Math.max(maxY, y);
    }
    double width = maxX - minX, height = maxY - minY;
    return new float[] {
      (float) Math.clamp(minX + width * shrink, 0, 1), (float) Math.clamp(minY + height * shrink, 0, 1),
      (float) Math.clamp(maxX - width * shrink, 0, 1), (float) Math.clamp(maxY - height * shrink, 0, 1)};
  }

  /** {@link #projectedRegion} of the west face of a block */
  static float[] westFaceRegion(Minecraft mc, BlockPos pos, double shrink) {
    double x = pos.getX();
    return projectedRegion(mc, shrink,
      new Vec3(x, pos.getY(), pos.getZ()), new Vec3(x, pos.getY() + 1, pos.getZ()),
      new Vec3(x, pos.getY(), pos.getZ() + 1), new Vec3(x, pos.getY() + 1, pos.getZ() + 1));
  }

  /** {@link #projectedRegion} of a whole block */
  static float[] blockRegion(Minecraft mc, BlockPos pos, double shrink) {
    List<Vec3> corners = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      corners.add(new Vec3(pos.getX() + (i & 1), pos.getY() + (i >> 1 & 1), pos.getZ() + (i >> 2 & 1)));
    }
    return projectedRegion(mc, shrink, corners.toArray(Vec3[]::new));
  }

  /** Pixel counts of a frame region */
  record RegionStats(int matching, int total, int distinctColors, double redDeviation, int averageColor) {
    double share() {
      return matching / (double) total;
    }

    @Override
    public String toString() {
      return String.format(Locale.ROOT, "%d of %d pixels match (%.1f%%), %d distinct colors, red deviation %.2f, average #%06X",
                           matching, total, share() * 100, distinctColors, redDeviation, averageColor & 0xFFFFFF);
    }
  }

  /** Fewest pixels a checked region may have: a smaller one (e.g. a face projected edge on) would pass a "no pixels match" control trivially */
  static final int MIN_REGION_PIXELS = 16;

  /**
   * Pixel bounds {@code x0, y0, x1, y1} (exclusive ends) of a region given in fractions of a frame of the given size
   * @throws IllegalStateException  if the region covers fewer than {@link #MIN_REGION_PIXELS} pixels
   */
  static int[] pixelBounds(float[] region, int width, int height, String description) {
    int x0 = Math.round(region[0] * width), y0 = Math.round(region[1] * height);
    int x1 = Math.round(region[2] * width), y1 = Math.round(region[3] * height);
    long area = (long) Math.max(0, x1 - x0) * Math.max(0, y1 - y0);
    if (area < MIN_REGION_PIXELS) {
      throw new IllegalStateException(String.format(Locale.ROOT, "%s: the region [%d,%d..%d,%d] covers %d pixels, fewer than %d, so its check proves nothing",
                                                    description, x0, y0, x1, y1, area, MIN_REGION_PIXELS));
    }
    return new int[] {x0, y0, x1, y1};
  }

  /** Counts the pixels of a region given in fractions of the frame that pass the test, logging the result to recalibrate */
  static RegionStats regionStats(NativeImage image, float[] region, String description, IntPredicate test) {
    int[] bounds = pixelBounds(region, image.getWidth(), image.getHeight(), description);
    int x0 = bounds[0], y0 = bounds[1], x1 = bounds[2], y1 = bounds[3];
    int matching = 0;
    long red = 0, redSquared = 0, green = 0, blue = 0;
    Set<Integer> colors = new HashSet<>();
    for (int y = y0; y < y1; y++) {
      for (int x = x0; x < x1; x++) {
        int color = image.getPixel(x, y);
        int r = ARGB.red(color);
        red += r;
        redSquared += (long) r * r;
        green += ARGB.green(color);
        blue += ARGB.blue(color);
        colors.add(color & 0xFFFFFF);
        if (test.test(color)) {
          matching++;
        }
      }
    }
    int total = (x1 - x0) * (y1 - y0);
    double meanRed = red / (double) total;
    RegionStats stats = new RegionStats(matching, total, colors.size(), Math.sqrt(Math.max(0, redSquared / (double) total - meanRed * meanRed)),
                                        ARGB.color((int) (red / total), (int) (green / total), (int) (blue / total)));
    TConstruct.LOG.info("{} in [{},{}..{},{}]: {}", description, x0, y0, x1, y1, stats);
    return stats;
  }

  /**
   * How strongly the frame repeats itself horizontally: the lag in pixels at which the brightness (red + green + blue), minus the mean of its row,
   * correlates best with itself shifted right, that correlation, and the deviation of the brightness from its row mean. Taking out the row means
   * leaves only what changes along a row: a flat frame or one that only changes from row to row (a vertical gradient) has no deviation and no
   * correlation, so a fog gradient cannot correlate at every lag and leave the best lag to the noise on top of it.
   */
  record Periodicity(int lag, double correlation, double deviation) {
    @Override
    public String toString() {
      return String.format(Locale.ROOT, "best horizontal period %d pixels (correlation %.3f), brightness deviation %.2f", lag, correlation, deviation);
    }
  }

  /** Finds the {@link Periodicity} of the frame for lags in [{@code minLag}, {@code maxLag}], sampling every fourth row */
  static Periodicity horizontalPeriodicity(NativeImage image, int minLag, int maxLag) {
    int[][] rows = new int[image.getHeight() / 4][image.getWidth()];
    for (int row = 0; row < rows.length; row++) {
      for (int x = 0; x < rows[row].length; x++) {
        int color = image.getPixel(x, row * 4);
        rows[row][x] = ARGB.red(color) + ARGB.green(color) + ARGB.blue(color);
      }
    }
    return horizontalPeriodicity(rows, minLag, maxLag);
  }

  /** Finds the {@link Periodicity} of rows of brightness values (all the same width) for lags in [{@code minLag}, {@code maxLag}], every other column */
  static Periodicity horizontalPeriodicity(int[][] rows, int minLag, int maxLag) {
    int width = rows[0].length;
    // brightness minus the row mean
    double[][] centered = new double[rows.length][width];
    double sumSquared = 0;
    for (int y = 0; y < rows.length; y++) {
      double mean = 0;
      for (int brightness : rows[y]) {
        mean += brightness;
      }
      mean /= width;
      for (int x = 0; x < width; x++) {
        centered[y][x] = rows[y][x] - mean;
        sumSquared += centered[y][x] * centered[y][x];
      }
    }
    double deviation = Math.sqrt(sumSquared / ((double) rows.length * width));
    int bestLag = 0;
    double best = 0;
    for (int lag = minLag; lag <= maxLag && lag < width; lag++) {
      double a = 0, b = 0, aa = 0, bb = 0, ab = 0;
      int pairs = 0;
      for (double[] row : centered) {
        for (int x = 0; x + lag < width; x += 2) {
          double left = row[x], right = row[x + lag];
          a += left;
          b += right;
          aa += left * left;
          bb += right * right;
          ab += left * right;
          pairs++;
        }
      }
      double varianceA = aa / pairs - (a / pairs) * (a / pairs), varianceB = bb / pairs - (b / pairs) * (b / pairs);
      // rounding leaves a few 1e-30 of variance on rows that were all one value
      if (varianceA > 1e-9 && varianceB > 1e-9) {
        double correlation = (ab / pairs - (a / pairs) * (b / pairs)) / Math.sqrt(varianceA * varianceB);
        if (correlation > best) {
          best = correlation;
          bestLag = lag;
        }
      }
    }
    return new Periodicity(bestLag, best, deviation);
  }

  /** Least brightness deviation (red + green + blue) along the rows and least correlation at the tile period, for {@link #cameraTilingProblem} */
  static final double MIN_TILING_DEVIATION = 0.5, MIN_TILING_CORRELATION = 0.9;
  /** Range of the tile period of the fluid camera overlay as a fraction of the width: about 0.4 at 16:9 (4 tiles over the quad) */
  static final double MIN_TILING_PERIOD = 0.30, MAX_TILING_PERIOD = 0.50;

  /**
   * Checks that the periodicity is the camera texture's tiling: enough contrast along the rows, a strong correlation, and at the expected period. A
   * frame that only changes from row to row (a fog gradient) has neither contrast nor correlation once the row means are out
   * ({@link #horizontalPeriodicity}); the period window still rejects a frame repeating at some other period. A horizontal gradient correlates at
   * every lag, most where its brightness steps first line up: below the window for steps up to about 256 pixels. Wider steps line up inside it:
   * clean bands 400 to 500 pixels wide correlate 1.0 at periods of 0.31 to 0.39 of the width and pass. Only noise of about the step size (one
   * brightness level) on top rejects them, dropping their correlation to about 0.6. Acceptable: the frame under the overlay is the flat fog of the
   * fluid, with no gradient.
   * @return  the problem, or null if the frame shows the tiling
   */
  static @Nullable String cameraTilingProblem(Periodicity periodicity, int width) {
    double period = periodicity.lag() / (double) width;
    if (periodicity.deviation() < MIN_TILING_DEVIATION || periodicity.correlation() < MIN_TILING_CORRELATION || period < MIN_TILING_PERIOD || period > MAX_TILING_PERIOD) {
      return String.format(Locale.ROOT, "expected a brightness deviation of at least %.1f and a correlation of at least %.1f at a period between %.2f and %.2f of the width, "
                                        + "found %s (period %.3f of the width)", MIN_TILING_DEVIATION, MIN_TILING_CORRELATION, MIN_TILING_PERIOD, MAX_TILING_PERIOD, periodicity, period);
    }
    return null;
  }

  /** The block entity at the position in the client level */
  private static <T> T clientBlockEntity(UiTestContext ctx, BlockPos pos, Class<T> type, String scenario) {
    BlockEntity be = Objects.requireNonNull(ctx.mc().level).getBlockEntity(pos);
    if (!type.isInstance(be)) {
      throw new IllegalStateException(scenario + " expected a " + type.getSimpleName() + " at " + pos + " on the client, found " + be);
    }
    return type.cast(be);
  }

  /** Clears the box between the two corners (inclusive) to air, on the server thread */
  private static void clear(ServerLevel level, BlockPos from, BlockPos to) {
    for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
      level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }
  }


  /* Smeltery error block */

  /**
   * No menu: {@code HeatingStructureBlockEntityRenderer} outlines the block that keeps a smeltery from forming, red through walls while the error
   * is highlighted (26.2: {@code SubmitNodeCollector#submitShapeOutline} with Tinkers' no depth test {@code ERROR_BLOCK} type, was
   * {@code ShapeRenderer}). A lone controller is not a structure; the scenario points its client block entity at an empty block beside it, as the
   * server's error packet does, and asserts red outline pixels around that block. A stone wall hides the block from the camera, so lines with a
   * depth test fail.
   */
  private static class SmelteryErrorOutlineScenario implements UiTestScenario {
    private static final String NAME = "smeltery_error_outline";
    private final BlockPos controller = SITE.offset(360, 0, 0);
    private final BlockPos error = controller.offset(0, 0, 2);
    /** Red error line blended at half alpha over grass, sky or bricks; none of those is this red */
    private static final IntPredicate RED_LINE = color -> {
      int r = ARGB.red(color);
      return r >= 120 && r - ARGB.green(color) >= 60 && r - ARGB.blue(color) >= 40;
    };
    /** Minimum red pixels around the error block: the 12 edges of a block about 200 pixels wide, 2.5 pixels thick */
    private static final int MIN_LINE_PIXELS = 600;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.setHudHidden(true);
      ctx.sendCommand("tp @s " + (error.getX() - 3.5) + " " + error.getY() + " " + (error.getZ() + 0.5) + " -90 0");
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        clear(level, controller.offset(-1, 0, -1), error.offset(1, 2, 1));
        level.setBlockAndUpdate(controller, TinkerSmeltery.smelteryController.get().defaultBlockState().setValue(ControllerBlock.FACING, Direction.WEST));
        for (BlockPos pos : BlockPos.betweenClosed(error.offset(-1, 0, -1), error.offset(-1, 2, 1))) {
          level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 40; // the server checks the structure and syncs its own error position before the client one is set
    }

    @Override
    public void open(UiTestContext ctx) {
      HeatingStructureBlockEntity smeltery = clientBlockEntity(ctx, controller, HeatingStructureBlockEntity.class, NAME);
      smeltery.setErrorPos(error);
      ctx.lookAt(error);
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      HeatingStructureBlockEntity smeltery = clientBlockEntity(ctx, controller, HeatingStructureBlockEntity.class, NAME);
      if (!error.equals(smeltery.getErrorPos()) || !smeltery.isHighlightError() || smeltery.getStructure() != null) {
        throw new IllegalStateException(NAME + ": expected an unformed smeltery highlighting " + error + ", found error " + smeltery.getErrorPos()
                                        + " highlighted " + smeltery.isHighlightError() + " structure " + smeltery.getStructure());
      }
      try (NativeImage image = ctx.captureFrame()) {
        RegionStats stats = regionStats(image, blockRegion(ctx.mc(), error, -0.05), NAME + ": red outline around the error block", RED_LINE);
        if (stats.matching() < MIN_LINE_PIXELS) {
          throw new IllegalStateException(NAME + ": the error block outline is missing, " + stats + " (expected at least " + MIN_LINE_PIXELS + " red pixels)");
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
      ctx.runOnServer(() -> ctx.serverLevel().setBlockAndUpdate(controller, Blocks.AIR.defaultBlockState()));
    }
  }

  /**
   * No menu: a formed smeltery outlines the block that stops it from expanding in yellow, while the player holds a smeltery block and the error
   * highlight is over ({@code HeatingStructureBlockEntityRenderer}, half transparent lines with a depth test, unlike the red error outline). The
   * scenario points the client block entity at the empty block above the west wall, seen against the sky. Asserts yellow outline pixels there and
   * that none is the pure line color: lines of a type without blending draw at full strength.
   */
  private static class SmelteryExpandOutlineScenario implements UiTestScenario {
    private static final String NAME = "smeltery_expand_outline";
    private final BlockPos origin = SITE.offset(700, 0, 0);
    private final BlockPos controller = origin.offset(1, 1, 2);
    private final BlockPos error = origin.offset(0, 3, 1);
    /** Yellow line blended over the sky, the clouds or the bricks, or unblended */
    private static final IntPredicate YELLOW_LINE = color -> {
      int r = ARGB.red(color), g = ARGB.green(color);
      return Math.min(r, g) >= 100 && Math.min(r, g) - ARGB.blue(color) >= 40 && Math.abs(r - g) <= 60;
    };
    private static final IntPredicate PURE_YELLOW = color -> ARGB.red(color) >= 250 && ARGB.green(color) >= 250 && ARGB.blue(color) <= 5;
    /** Minimum yellow pixels around the block, see {@link SmelteryErrorOutlineScenario#MIN_LINE_PIXELS} */
    private static final int MIN_LINE_PIXELS = 600;

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.setHudHidden(true);
      ctx.sendCommand("tp @s " + (origin.getX() - 3.5) + " " + origin.getY() + " " + (origin.getZ() + 1.5) + " -90 0");
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        clear(level, origin, origin.offset(2, 4, 2));
        SmelteryRigs.buildSmeltery(level, origin);
        level.getServer().getPlayerList().getPlayers().getFirst().getInventory().setItem(0, new ItemStack(TinkerSmeltery.smelteryController));
      });
      ctx.player().getInventory().setSelectedSlot(0);
    }

    @Override
    public int prepareSettleTicks() {
      return 100; // ticks for the multiblock structure to finish forming, see SmelteryScenario
    }

    @Override
    public void open(UiTestContext ctx) {
      HeatingStructureBlockEntity smeltery = clientBlockEntity(ctx, controller, HeatingStructureBlockEntity.class, NAME);
      smeltery.setErrorPos(error);
      // the outline of a held smeltery block, after the 10 seconds in which the error shows through walls
      try {
        Field field = HeatingStructureBlockEntity.class.getDeclaredField("errorVisibleFor");
        field.setAccessible(true);
        field.setInt(smeltery, 0);
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException(NAME + ": cannot end the error highlight", e);
      }
      ctx.lookAt(error);
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      HeatingStructureBlockEntity smeltery = clientBlockEntity(ctx, controller, HeatingStructureBlockEntity.class, NAME);
      if (!error.equals(smeltery.getErrorPos()) || smeltery.isHighlightError() || smeltery.getStructure() == null || !smeltery.showDebugBlockBorder(ctx.player())) {
        throw new IllegalStateException(NAME + ": expected a formed smeltery marking " + error + " for the held block, found error " + smeltery.getErrorPos()
                                        + " highlighted " + smeltery.isHighlightError() + " structure " + smeltery.getStructure() + " holding " + ctx.player().getMainHandItem());
      }
      try (NativeImage image = ctx.captureFrame()) {
        float[] region = blockRegion(ctx.mc(), error, -0.05);
        RegionStats stats = regionStats(image, region, NAME + ": yellow outline around the block", YELLOW_LINE);
        RegionStats pure = regionStats(image, region, NAME + ": unblended yellow", PURE_YELLOW);
        if (stats.matching() < MIN_LINE_PIXELS || pure.matching() > 0) {
          throw new IllegalStateException(NAME + ": expected a half transparent yellow outline, found " + stats + " (expected at least " + MIN_LINE_PIXELS + " yellow pixels), " + pure.matching() + " of them unblended");
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
      ctx.clearInventory();
      ctx.runOnServer(() -> clear(ctx.serverLevel(), origin, origin.offset(2, 4, 2)));
    }
  }


  /* Transparent block overlay */

  /**
   * No menu: the camera inside soul glass ({@code tconstruct:transparent_overlay}). {@code TinkerClient#renderBlockOverlay} cancels vanilla's
   * opaque block overlay and draws the glass texture over the screen instead (26.2: submitted like {@code ScreenEffectRenderer#submitBlockSprite}).
   * The view ends on a white concrete wall, which the half transparent brown soul glass tints warm; without the overlay the wall stays cool white,
   * with vanilla's it turns dark.
   */
  private static class TransparentOverlayScenario implements UiTestScenario {
    private static final String NAME = "transparent_overlay";
    private final BlockPos feet = SITE.offset(375, 0, 0);
    /** Soul glass over the lit wall: red above blue (white concrete has blue at or above red), not as bright as the bare wall */
    private static final IntPredicate WARM_TINT = color -> {
      int r = ARGB.red(color), b = ARGB.blue(color);
      return r - b >= 7 && r >= 40 && r < 200;
    };
    /** Center of the frame, all wall */
    private static final float[] CENTER = {0.35f, 0.35f, 0.65f, 0.65f};

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      ctx.setHudHidden(true);
      ctx.sendCommand("tp @s " + (feet.getX() + 0.5) + " " + feet.getY() + " " + (feet.getZ() + 0.5) + " -90 0");
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        clear(level, feet.offset(-1, 0, -5), feet.offset(4, 5, 5));
        BlockState glass = TinkerCommons.soulGlass.get().defaultBlockState();
        level.setBlockAndUpdate(feet, glass);
        level.setBlockAndUpdate(feet.above(), glass);
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(3, 0, -4), feet.offset(3, 4, 4))) {
          level.setBlockAndUpdate(pos, Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState());
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 20;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      BlockPos eye = BlockPos.containing(player.getEyePosition());
      if (!eye.equals(feet.above()) || !player.level().getBlockState(eye).is(TinkerCommons.soulGlass.get())) {
        throw new IllegalStateException(NAME + ": expected the eye in the soul glass at " + feet.above() + ", found it at " + eye + " in " + player.level().getBlockState(eye));
      }
      try (NativeImage image = ctx.captureFrame()) {
        RegionStats stats = regionStats(image, CENTER, NAME + ": soul glass tint over the white wall", WARM_TINT);
        if (stats.share() < 0.75) {
          throw new IllegalStateException(NAME + ": the soul glass screen overlay is missing or opaque, " + stats);
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        level.setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(feet.above(), Blocks.AIR.defaultBlockState());
      });
    }
  }


  /* Fluid camera overlay */

  /**
   * No menu: the camera inside a pool of mushroom stew under a glass roof (the overlay takes the light at the eye: black in the dark). Mantle's
   * {@code ClientTextureFluidType#renderOverlay} draws the fluid's camera texture over the screen at 10 % opacity through
   * {@code FluidRenderer#submitCamera} (26.2: submitted to the collector). Every side of the pool is past the stew's fog end (2 blocks) and out of
   * reach (no block outline), so without the overlay the frame is one flat fog color. At 10 % opacity the overlay moves the frame by about one
   * brightness step only, so instead of thresholds on that faint contrast the assert looks for what only the overlay draws: the camera texture
   * tiled across the screen (4 tiles over the quad, about 2.5 across a 16:9 frame), i.e. a frame that repeats itself horizontally every
   * {@code width / 2.5} pixels almost exactly (measured correlation 0.999 at 514 of 1280 pixels; a flat frame has none).
   */
  private static class FluidCameraOverlayScenario implements UiTestScenario {
    private static final String NAME = "fluid_camera_overlay";
    private final BlockPos corner = SITE.offset(390, 0, 0);
    /** Inside of the pool: 11x11, 6 deep, above the superflat ground */
    private static final int SIZE = 11, DEPTH = 6;
    private final BlockPos center = corner.offset(1 + SIZE / 2, 1, 1 + SIZE / 2);
    private boolean wasFlying;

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
      wasFlying = ctx.player().getAbilities().flying;
      ctx.sendCommand("tp @s " + (center.getX() + 0.5) + " " + center.getY() + " " + (center.getZ() + 0.5) + " -90 0");
      ctx.runOnServer(() -> {
        ServerLevel level = ctx.serverLevel();
        BlockState stone = Blocks.STONE.defaultBlockState();
        // the overlay is tinted by the light at the eye (black in the dark, like vanilla's water overlay), so let the daylight in from above
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState stew = TinkerFluids.mushroomStew.getBlock().defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(SIZE + 1, DEPTH + 1, SIZE + 1))) {
          boolean wall = pos.getX() == corner.getX() || pos.getX() == corner.getX() + SIZE + 1 || pos.getZ() == corner.getZ() || pos.getZ() == corner.getZ() + SIZE + 1
                         || pos.getY() == corner.getY();
          level.setBlockAndUpdate(pos, wall ? stone : pos.getY() == corner.getY() + DEPTH + 1 ? glass : stew);
        }
      });
    }

    @Override
    public int prepareSettleTicks() {
      return 30;
    }

    @Override
    public void open(UiTestContext ctx) {
      // hold the position in the fluid
      ctx.player().getAbilities().flying = true;
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 20;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      // the fluid type ScreenEffectRenderer draws the overlay of
      if (player.getFluidInteraction().getFirstEyeInFluid() != TinkerFluids.mushroomStew.getType()) {
        throw new IllegalStateException(NAME + ": expected the eye in mushroom stew, found " + player.level().getBlockState(BlockPos.containing(player.getEyePosition())) + " at " + player.getEyePosition());
      }
      int light = player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition()));
      if (light < 8) {
        throw new IllegalStateException(NAME + ": the eye is too dark (light " + light + ") for the overlay to show its texture");
      }
      try (NativeImage image = ctx.captureFrame()) {
        // the tile period is about 0.4 of the width at 16:9; search well around it
        Periodicity periodicity = horizontalPeriodicity(image, image.getWidth() / 8, image.getWidth() * 3 / 5);
        TConstruct.LOG.info("{}: camera texture over the fog (light {}): {}", NAME, light, periodicity);
        String problem = cameraTilingProblem(periodicity, image.getWidth());
        if (problem != null) {
          throw new IllegalStateException(NAME + ": the fluid camera overlay is missing (expected the tiled camera texture over flat fog), " + problem);
        }
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setHudHidden(false);
      ctx.player().getAbilities().flying = wasFlying;
      // out of the pool, so the next scenario does not start in the fluid
      ctx.sendCommand("tp @s " + (corner.getX() - 2) + " " + corner.getY() + " " + corner.getZ() + " 0 0");
    }
  }


  /* Effect icons */

  /** Tinkers mob effect icon sprites and the helmet that makes the charging effect draw its bar */
  private static final Identifier CARRY_3 = TConstruct.getResource("textures/gui/sprites/mob_effect/carry_3.png");
  private static final Identifier HELMET_CHARGING = TConstruct.getResource("textures/gui/sprites/mob_effect/helmet_charging.png");
  private static final Identifier HELMET_CHARGING_BAR = TConstruct.getResource("textures/gui/sprites/mob_effect/helmet_charging_bar.png");
  /** Draw time stored on the helmet, and the charging effect duration: the bar covers (220 - duration) * 18 / 200 rows, 5 to 11 while this runs */
  private static final int DRAWTIME = 200, CHARGING_DURATION = 160;
  /** Allowed difference per channel between a sprite texel and the frame */
  private static final int TEXEL_TOLERANCE = 12;

  /** Gives the player the carry effect at level 3 (third icon) and, optionally, the helmet charging effect with a helmet that draws its bar */
  private static void applyEffects(UiTestContext ctx, boolean charging) {
    ctx.runOnServer(() -> {
      ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
      player.removeAllEffects();
      player.addEffect(new MobEffectInstance(TinkerGadgets.carryEffect, 6000, 2, false, true, true));
      if (charging) {
        ModifiableArmorItem item = TinkerTools.plateArmor.get(ArmorType.HELMET);
        ToolStack helmet = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(MaterialVariant.of(MaterialIds.iron, ""), MaterialVariant.of(MaterialIds.iron, "")));
        helmet.getPersistentData().putInt(GeneralInteractionModifierHook.KEY_DRAWTIME, DRAWTIME);
        player.setItemSlot(EquipmentSlot.HEAD, helmet.createStack());
        // as HelmetChargingEffect#startUsingHelmet adds it
        player.addEffect(new MobEffectInstance(TinkerModifiers.helmetCharging, CHARGING_DURATION, 0, true, false, true));
      }
    });
  }

  /** Removes the effects and the helmet */
  private static void removeEffects(UiTestContext ctx) {
    ctx.runOnServer(() -> {
      ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
      player.removeAllEffects();
    });
    ctx.clearInventory();
  }

  /** Reads a sprite texture from the resource manager */
  private static NativeImage readSprite(UiTestContext ctx, Identifier texture) {
    Resource resource = ctx.mc().getResourceManager().getResource(texture).orElseThrow(() -> new IllegalStateException("uitest: missing texture " + texture));
    try (InputStream stream = resource.open()) {
      return NativeImage.read(stream);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Compares the opaque texels of the sprite rows [{@code fromRow}, {@code toRow}) with the frame where an 18x18 icon at the GUI position draws them,
   * adding a problem when fewer than 90 % match. The icons draw untinted (white), so an opaque texel shows as itself.
   */
  private static void checkIcon(UiTestContext ctx, NativeImage frame, NativeImage sprite, int guiX, int guiY, int fromRow, int toRow, String description, List<String> problems) {
    double scale = (double) frame.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
    int texelSize = 18 / sprite.getWidth();
    int compared = 0, matching = 0;
    List<String> mismatches = new ArrayList<>();
    for (int y = fromRow; y < toRow; y++) {
      for (int x = 0; x < sprite.getWidth(); x++) {
        int texel = sprite.getPixel(x, y);
        if (ARGB.alpha(texel) != 255) {
          continue;
        }
        int frameX = (int) ((guiX + (x + 0.5) * texelSize) * scale);
        int frameY = (int) ((guiY + (y + 0.5) * texelSize) * scale);
        int pixel = frame.getPixel(frameX, frameY);
        compared++;
        if (Math.abs(ARGB.red(pixel) - ARGB.red(texel)) <= TEXEL_TOLERANCE && Math.abs(ARGB.green(pixel) - ARGB.green(texel)) <= TEXEL_TOLERANCE
            && Math.abs(ARGB.blue(pixel) - ARGB.blue(texel)) <= TEXEL_TOLERANCE) {
          matching++;
        } else if (mismatches.size() < 4) {
          mismatches.add(String.format(Locale.ROOT, "(%d,%d) #%06X vs #%06X", x, y, texel & 0xFFFFFF, pixel & 0xFFFFFF));
        }
      }
    }
    String stats = String.format(Locale.ROOT, "%d of %d opaque texels of rows %d-%d match at GUI %d,%d (scale %.2f)%s", matching, compared, fromRow, toRow - 1, guiX, guiY, scale,
                                 mismatches.isEmpty() ? "" : ", e.g. texel vs frame " + mismatches);
    TConstruct.LOG.info("{}: {}", description, stats);
    if (compared == 0 || matching * 10 < compared * 9) {
      problems.add(description + " is not drawn: " + stats);
    }
  }

  /** Fails with every problem the icon checks found (each names its scenario), so one run shows each missing icon */
  private static void assertNoProblems(List<String> problems) {
    if (!problems.isEmpty()) {
      throw new IllegalStateException(String.join("; ", problems));
    }
  }

  /**
   * No menu: the HUD effect icons, drawn by Tinkers' {@code IClientMobEffectExtensions#extractHudIcon} (26.2: the extract hooks receive the icon
   * position, were {@code render*} with an offset position): the carry effect picks its icon by level ({@code carry_3}), the helmet charging effect
   * draws its own icon and, while the helmet charges, the bar over its lower rows. Each icon is compared texel by texel with its sprite where the
   * HUD lays it out (same order and positions as {@code Hud#extractEffects}).
   */
  private static class EffectIconsHudScenario implements UiTestScenario {
    private static final String NAME = "effect_icons_hud";

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      applyEffects(ctx, true);
    }

    @Override
    public int prepareSettleTicks() {
      return 10;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      MobEffectInstance charging = player.getEffect(TinkerModifiers.helmetCharging);
      if (player.getEffect(TinkerGadgets.carryEffect) == null || charging == null) {
        throw new IllegalStateException(NAME + ": expected the carry and helmet charging effects on the client, found " + player.getActiveEffects());
      }
      // the HUD's layout: right to left in reverse natural order, beneficial effects on the top row, the others below
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth();
      int beneficial = 0, harmful = 0;
      int[] carryPos = null, chargingPos = null;
      for (MobEffectInstance instance : Ordering.natural().reverse().sortedCopy(player.getActiveEffects())) {
        if (!IClientMobEffectExtensions.of(instance).isVisibleInGui(instance) || !instance.showIcon()) {
          continue;
        }
        Holder<MobEffect> effect = instance.getEffect();
        int x = guiWidth, y = 1;
        if (effect.value().isBeneficial()) {
          x -= 25 * ++beneficial;
        } else {
          x -= 25 * ++harmful;
          y += 26;
        }
        if (effect.is(TinkerGadgets.carryEffect.getKey())) {
          carryPos = new int[] {x + 3, y + 3};
        } else if (effect.is(TinkerModifiers.helmetCharging.getKey())) {
          chargingPos = new int[] {x + 3, y + 3};
        }
      }
      if (carryPos == null || chargingPos == null) {
        throw new IllegalStateException(NAME + ": the HUD shows no icon for carry or helmet charging: " + player.getActiveEffects());
      }
      try (NativeImage frame = ctx.captureFrame();
           NativeImage carry = readSprite(ctx, CARRY_3);
           NativeImage chargingIcon = readSprite(ctx, HELMET_CHARGING);
           NativeImage bar = readSprite(ctx, HELMET_CHARGING_BAR)) {
        List<String> problems = new ArrayList<>();
        checkIcon(ctx, frame, carry, carryPos[0], carryPos[1], 0, 18, NAME + ": carry level 3 icon", problems);
        // the bar covers 5 to 11 of the 18 rows from the bottom while the effect runs down: top rows show the icon, bottom rows the bar
        checkIcon(ctx, frame, chargingIcon, chargingPos[0], chargingPos[1], 0, 6, NAME + ": helmet charging icon above the bar", problems);
        checkIcon(ctx, frame, bar, chargingPos[0], chargingPos[1], 14, 18, NAME + ": helmet charging bar (duration " + charging.getDuration() + ")", problems);
        assertNoProblems(problems);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      removeEffects(ctx);
    }
  }

  /**
   * The survival inventory's effect list with the carry effect at level 3: Tinkers' {@code IClientMobEffectExtensions#extractInventoryIcon} draws
   * {@code carry_3} at the position the list passes (26.2: received directly, was {@code renderInventoryIcon} with an offset position). Compared
   * texel by texel with the sprite at {@code EffectsInInventory}'s first entry. The helmet charging effect is hidden in the inventory.
   */
  private static class EffectIconsInventoryScenario implements UiTestScenario {
    private static final String NAME = "effect_icons_inventory";

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs
      ctx.sendCommand("gamemode survival");
      applyEffects(ctx, false);
    }

    @Override
    public int prepareSettleTicks() {
      return 10;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(new InventoryScreen(ctx.player()));
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof InventoryScreen screen)) {
        throw new IllegalStateException(NAME + ": the inventory closed before the capture, found " + ctx.screen());
      }
      if (ctx.player().getActiveEffects().size() != 1 || ctx.player().getEffect(TinkerGadgets.carryEffect) == null) {
        throw new IllegalStateException(NAME + ": expected only the carry effect on the client, found " + ctx.player().getActiveEffects());
      }
      // EffectsInInventory: the list starts right of the inventory, the icon 7 pixels into the entry
      int x0 = screen.leftPos + screen.imageWidth + 2;
      try (NativeImage frame = ctx.captureFrame(); NativeImage carry = readSprite(ctx, CARRY_3)) {
        List<String> problems = new ArrayList<>();
        checkIcon(ctx, frame, carry, x0 + 7, screen.topPos + 7, 0, 18, NAME + ": carry level 3 icon in the inventory", problems);
        assertNoProblems(problems);
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
      removeEffects(ctx);
      ctx.sendCommand("gamemode creative");
    }
  }
}
