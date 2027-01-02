package slimeknights.tconstruct.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.world.TinkerHeadType;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.block.DirtType;
import slimeknights.tconstruct.world.block.FoliageType;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Fluid flow guard: 26.3 fluids enter only the blocks in {@code #minecraft:washed_away_by_fluids} (or a {@link LiquidBlockContainer}), 26.2
 * fluids entered every block that did not block motion, minus a short list. A Tinkers block missing from the tag quietly stops water and lava.
 */
public class WashedAwayGameTests {
  /**
   * Blocks that fluids break since 26.3 but did not on 26.2: {@code #minecraft:buttons} is in the vanilla tag. Our buttons counted as solid on
   * 26.2 ({@link BlocksMotionGameTests}), unlike vanilla's, which fluids break on both.
   */
  private static final Set<String> ADDED_26_3 = Set.of(
    "tconstruct:bloodshroom_button", "tconstruct:enderbark_button", "tconstruct:greenheart_button", "tconstruct:skyroot_button");

  /**
   * Every Tinkers and Mantle block against the 26.2 rule, {@code FlowingFluid#canHoldAnyFluid}: a {@link LiquidBlockContainer}, or a block that
   * does not block motion and is no door or sign (the rest of its list is vanilla blocks). What blocked motion comes from the 26.2 fixture.
   */
  @SuppressWarnings("deprecation") // isSolid
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 20)
  public static void washed_away_reference(GameTestHelper helper) {
    Set<String> blockedMotion = BlocksMotionReference.IDS_26_2.lines().map(String::strip).collect(Collectors.toSet());
    Set<String> mixed = new TreeSet<>();
    Set<String> expected = new TreeSet<>();
    Set<String> measured = new TreeSet<>();
    for (Block block : BuiltInRegistries.BLOCK) {
      Identifier id = BuiltInRegistries.BLOCK.getKey(block);
      // containers take the same path on both versions and never reach the tag
      if (!Set.of(TConstruct.MOD_ID, "mantle").contains(id.getNamespace()) || block instanceof LiquidBlockContainer) {
        continue;
      }
      // the fixture lists a block when any state blocked motion, 26.2 asked the state: they agree only if all states do
      List<BlockState> states = block.getStateDefinition().getPossibleStates();
      if (states.stream().anyMatch(BlockState::isSolid) && !states.stream().allMatch(BlockState::isSolid)) {
        mixed.add(id.toString());
      }
      if (!blockedMotion.contains(id.toString()) && !(block instanceof DoorBlock)) {
        expected.add(id.toString());
      }
      if (block.defaultBlockState().is(BlockTags.WASHED_AWAY_BY_FLUIDS)) {
        measured.add(id.toString());
      }
    }
    TConstruct.LOG.info("washed_away: 26.2 rule {} blocks, 26.3 tag {}: {}", expected.size(), measured.size(), measured);
    helper.assertTrue(mixed.isEmpty(), Component.literal("blocks with both solid and non-solid states: " + mixed));
    helper.assertTrue(expected.containsAll(Set.of("tconstruct:earth_slime_fern", "tconstruct:blaze_head", "tconstruct:molten_iron_fluid")),
      Component.literal("the 26.2 rule misses a known block: " + expected));

    Set<String> missing = new TreeSet<>(expected);
    missing.removeAll(measured);
    Set<String> extra = new TreeSet<>(measured);
    extra.removeAll(expected);
    helper.assertTrue(missing.isEmpty() && extra.equals(new TreeSet<>(ADDED_26_3)), Component.literal(
      "#minecraft:washed_away_by_fluids differs from the 26.2 rule: missing " + missing + ", extra " + extra + ", allowed extra " + ADDED_26_3));
    helper.succeed();
  }

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 60)
  public static void water_washes_away_plants_and_heads(GameTestHelper helper) {
    checkWashedAway(helper, Blocks.WATER);
  }

  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 200)
  public static void lava_washes_away_plants_and_heads(GameTestHelper helper) {
    checkWashedAway(helper, Blocks.LAVA);
  }

  /** Puts a source between a fern, a head, a wall head and a solid block: it takes the place of the first three */
  private static void checkWashedAway(GameTestHelper helper, Block fluid) {
    BlockPos source = new BlockPos(2, 2, 2);
    fillBasin(helper);
    BlockPos fern = source.west();
    BlockPos head = source.north();
    BlockPos wallHead = source.east();
    BlockPos solid = source.south();
    helper.setBlock(fern.below(), TinkerWorld.slimeDirt.get(DirtType.EARTH));
    helper.setBlock(fern, TinkerWorld.slimeFern.get(FoliageType.EARTH));
    helper.setBlock(head, TinkerWorld.heads.get(TinkerHeadType.BLAZE));
    helper.setBlock(wallHead, TinkerWorld.wallHeads.get(TinkerHeadType.BLAZE).defaultBlockState().setValue(WallSkullBlock.FACING, Direction.WEST));
    helper.setBlock(solid, TinkerCommons.clearGlass.get());
    helper.setBlock(source, fluid);
    helper.succeedWhen(() -> {
      helper.assertBlockPresent(fluid, fern);
      helper.assertBlockPresent(fluid, head);
      helper.assertBlockPresent(fluid, wallHead);
      helper.assertBlockPresent(TinkerCommons.clearGlass.get(), solid);
    });
  }

  /**
   * The fluid blocks are in the tag too, like vanilla's water and lava: a fluid that cannot cross its own flowing blocks forgets the hole it
   * runs to and spreads to every side.
   */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 260)
  public static void molten_metal_flows_only_to_the_hole(GameTestHelper helper) {
    BlockPos source = new BlockPos(2, 2, 2);
    fillBasin(helper);
    Block fluid = TinkerFluids.moltenIron.getBlock();
    helper.setBlock(source.east(), Blocks.AIR);
    helper.setBlock(source.west(), Blocks.AIR);
    helper.setBlock(source.east().below(), Blocks.AIR);
    helper.setBlock(source, fluid);
    // 30 ticks per step: by now the source has spread several times after the east side filled
    helper.runAfterDelay(240, () -> {
      helper.assertBlockPresent(fluid, source.east());
      helper.assertBlockPresent(fluid, source.east().below());
      helper.assertBlockPresent(Blocks.AIR, source.west());
      helper.succeed();
    });
  }

  /** Stone from the bottom of the structure to the level of the source */
  private static void fillBasin(GameTestHelper helper) {
    for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 4, 2, 4)) {
      helper.setBlock(pos, Blocks.STONE);
    }
  }
}
