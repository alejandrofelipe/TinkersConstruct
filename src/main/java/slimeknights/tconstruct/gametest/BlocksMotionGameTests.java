package slimeknights.tconstruct.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.TConstruct;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/**
 * {@code blocksMotion} reference (M9 plan R1 guard S15): 26.3 removes {@code BlockStateBase#blocksMotion} and reads the block tags
 * {@code #minecraft:blocks_motion} / {@code #minecraft:blocks_motion_no_leaves} instead (suffocation, heightmaps, fluid flow, lava fire spread,
 * teleport targets). A Tinkers or Mantle block missing from the tag after the port would quietly stop blocking motion; nothing fails to compile.
 * This test pins the ids of the blocks of those namespaces for which any state reports {@code blocksMotion() == true} on 26.2: their count and
 * the hash of the sorted id list ({@link #hash(List)}). Phase 2 computes the same count and hash from the 26.3 tag membership. The full list
 * goes to the log on every run, and blocks where only some states block motion are logged separately (a tag is per block). The pinned set
 * includes the slime leaves (26.3: {@code #minecraft:leaves}, part of {@code blocks_motion} but not of {@code blocks_motion_no_leaves}), so
 * Phase 2 compares against {@code #minecraft:blocks_motion}. It also includes the Tinkers wood buttons, which Mantle's
 * {@code BlockDeferredRegister} gives the pressure plate's {@code forceSolidOn} (vanilla buttons do not block motion; they stay in on 26.3), and
 * the Tinkers wood standing and wall signs, also {@code forceSolidOn} there. Vanilla 26.3 takes {@code #signs} out of {@code blocks_motion}
 * (hanging signs stay in), and the Tinkers signs follow it: the 26.3 set is this one minus the standing and wall signs.
 */
public class BlocksMotionGameTests {
  /** Namespaces whose blocks are pinned */
  private static final Set<String> NAMESPACES = Set.of(TConstruct.MOD_ID, "mantle");
  /** Number of blocks with a state that blocks motion, measured on 26.2 (M9 Phase 0.5) */
  private static final int EXPECTED_COUNT = 306;
  /** {@link #hash(List)} of their sorted ids, measured on 26.2 (M9 Phase 0.5) */
  private static final String EXPECTED_HASH = "ce8978a4632dc95b";

  /** First 16 hex digits of the SHA-256 of the ids joined with {@code \n} */
  static String hash(List<String> ids) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(String.join("\n", ids).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest).substring(0, 16);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  @SuppressWarnings("deprecation") // blocksMotion is what 26.3 replaces
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 20)
  public static void blocks_motion_reference(GameTestHelper helper) {
    List<String> ids = new ArrayList<>();
    List<String> partial = new ArrayList<>();
    for (Block block : BuiltInRegistries.BLOCK) {
      Identifier id = BuiltInRegistries.BLOCK.getKey(block);
      if (!NAMESPACES.contains(id.getNamespace())) {
        continue;
      }
      List<BlockState> states = block.getStateDefinition().getPossibleStates();
      long blocking = states.stream().filter(BlockState::blocksMotion).count();
      if (blocking > 0) {
        ids.add(id.toString());
        if (blocking < states.size()) {
          partial.add(id + " (" + blocking + "/" + states.size() + ")");
        }
      }
    }
    ids.sort(null);
    partial.sort(null);
    String hash = hash(ids);
    TConstruct.LOG.info("blocksMotion reference: {} blocks, hash {}: {}", ids.size(), hash, ids);
    TConstruct.LOG.info("blocksMotion reference: {} blocks where only some states block motion: {}", partial.size(), partial);
    helper.assertTrue(ids.size() == EXPECTED_COUNT && hash.equals(EXPECTED_HASH), Component.literal(
      "blocks that block motion changed: " + ids.size() + " blocks, hash " + hash + ", expected " + EXPECTED_COUNT + " blocks, hash " + EXPECTED_HASH
      + " (the list is in the log)"));
    helper.succeed();
  }
}
