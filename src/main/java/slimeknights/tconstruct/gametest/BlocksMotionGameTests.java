package slimeknights.tconstruct.gametest;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import slimeknights.tconstruct.TConstruct;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * {@code blocksMotion} guard (M9 plan R1 guard S15): 26.3 removes {@code BlockStateBase#blocksMotion} and reads the block tags
 * {@code #minecraft:blocks_motion} / {@code #minecraft:blocks_motion_no_leaves} instead (suffocation, heightmaps, fluid flow, lava fire spread,
 * teleport targets). A Tinkers or Mantle block missing from the tag after the port would quietly stop blocking motion; nothing fails to compile.
 * <p>
 * The 26.2 reference is {@link BlocksMotionReference}: every block of those namespaces with a state reporting {@code blocksMotion() == true}
 * (306 blocks). It includes the slime leaves (26.3: {@code #minecraft:leaves}, part of {@code blocks_motion} but not of
 * {@code blocks_motion_no_leaves}), so this test compares against {@code #minecraft:blocks_motion}. It also includes the Tinkers wood buttons,
 * which Mantle's {@code BlockDeferredRegister} gives the pressure plate's {@code forceSolidOn} (vanilla buttons do not block motion; they stay
 * in), and the Tinkers wood standing and wall signs, also {@code forceSolidOn} there. Vanilla 26.3 takes {@code #signs} out of
 * {@code blocks_motion} (hanging signs stay in), and the Tinkers signs follow it (coordinator decision 2026-12-05): the 26.3 set is the 26.2
 * set minus the 8 standing and wall signs, 298 blocks.
 */
public class BlocksMotionGameTests {
  /** Namespaces whose blocks are pinned */
  private static final Set<String> NAMESPACES = Set.of(TConstruct.MOD_ID, "mantle");
  /** Blocks of the 26.2 set that leave {@code #minecraft:blocks_motion} on 26.3 on purpose: the Tinkers wood standing and wall signs */
  private static final Set<String> REMOVED_26_3 = Set.of(
    "tconstruct:bloodshroom_sign", "tconstruct:bloodshroom_wall_sign", "tconstruct:enderbark_sign", "tconstruct:enderbark_wall_sign",
    "tconstruct:greenheart_sign", "tconstruct:greenheart_wall_sign", "tconstruct:skyroot_sign", "tconstruct:skyroot_wall_sign");
  /** Size of the 26.3 expectation */
  private static final int EXPECTED_COUNT = 298;

  /** First 16 hex digits of the SHA-256 of the ids joined with {@code \n} */
  static String hash(List<String> ids) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(String.join("\n", ids).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest).substring(0, 16);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  @SuppressWarnings("deprecation") // builtInRegistryHolder tag check
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 20)
  public static void blocks_motion_reference(GameTestHelper helper) {
    // the fixture is the 26.2 measurement, unchanged
    List<String> reference = BlocksMotionReference.IDS_26_2.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
    helper.assertTrue(reference.size() == BlocksMotionReference.COUNT_26_2 && hash(reference).equals(BlocksMotionReference.HASH_26_2),
      Component.literal("26.2 fixture altered: " + reference.size() + " ids, hash " + hash(reference)));
    helper.assertTrue(reference.containsAll(REMOVED_26_3), Component.literal("26.2 fixture lacks a removed sign"));

    // expectation: the 26.2 set minus the standing and wall signs
    Set<String> expected = new TreeSet<>(reference);
    expected.removeAll(REMOVED_26_3);
    helper.assertTrue(expected.size() == EXPECTED_COUNT, Component.literal("expected set has " + expected.size() + " ids, not " + EXPECTED_COUNT));

    // measured: our blocks in #minecraft:blocks_motion
    Set<String> measured = new TreeSet<>();
    for (Block block : BuiltInRegistries.BLOCK) {
      Identifier id = BuiltInRegistries.BLOCK.getKey(block);
      Holder<Block> holder = block.builtInRegistryHolder();
      if (NAMESPACES.contains(id.getNamespace()) && holder.is(BlockTags.BLOCKS_MOTION)) {
        measured.add(id.toString());
      }
    }
    List<String> measuredList = new ArrayList<>(measured);
    TConstruct.LOG.info("blocks_motion: {} blocks, hash {}: {}", measuredList.size(), hash(measuredList), measuredList);

    Set<String> missing = new TreeSet<>(expected);
    missing.removeAll(measured);
    Set<String> extra = new TreeSet<>(measured);
    extra.removeAll(expected);
    helper.assertTrue(missing.isEmpty() && extra.isEmpty(), Component.literal(
      "#minecraft:blocks_motion differs from the 26.2 set minus the signs: missing " + missing + ", extra " + extra));
    helper.succeed();
  }
}
