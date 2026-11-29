package slimeknights.tconstruct.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.entity.ArmoredSlimeEntity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Tinkers slimes are sized like the vanilla slime. Backport of the post-M8 guard {@code tinker_slimes_size} from 26.2.
 */
@PrefixGameTestTemplate(false)
@GameTestHolder(TConstruct.MOD_ID)
public class SlimeEntityGameTests {
  /** Every Tinkers slime type */
  private static Map<String, Supplier<EntityType<? extends ArmoredSlimeEntity>>> types() {
    Map<String, Supplier<EntityType<? extends ArmoredSlimeEntity>>> types = new LinkedHashMap<>();
    types.put("sky_slime", TinkerWorld.skySlimeEntity::get);
    types.put("ender_slime", TinkerWorld.enderSlimeEntity::get);
    types.put("terracube", TinkerWorld.terracubeEntity::get);
    return types;
  }

  /** Spawns a slime of the given type and size without AI */
  private static <T extends Slime> T slime(GameTestHelper helper, EntityType<T> type, int size, Vec3 pos) {
    T slime = helper.spawn(type, pos);
    slime.setNoAi(true);
    slime.setSize(size, true);
    return slime;
  }

  /**
   * Size sets the bounding box, health and attack damage of every Tinkers slime. The bounding box, eye height and spawn box match the vanilla slime's
   * at the same size (vanilla 1.21.1: {@code sized(0.52F, 0.52F)}, eye height 0.325, spawn box scale 4, all scaled by the size). From the 1.21.1 port
   * to the post-M8 patch the Tinkers types kept the 1.20.1 base {@code sized(2.04F, 2.04F)}, which 1.20.5+ scales by the size again: 4x too wide.
   */
  @GameTest(template = "gametest/empty_9x9x9", timeoutTicks = 20)
  public static void tinker_slimes_size(GameTestHelper helper) {
    List<String> problems = new ArrayList<>();
    List<String> measured = new ArrayList<>();
    double x = 1.5;
    for (Map.Entry<String, Supplier<EntityType<? extends ArmoredSlimeEntity>>> entry : types().entrySet()) {
      EntityType<? extends ArmoredSlimeEntity> type = entry.getValue().get();
      for (int size : new int[] {1, 2, 4}) {
        ArmoredSlimeEntity slime = slime(helper, type, size, new Vec3(x, 1, 4.5));
        Slime vanilla = slime(helper, EntityType.SLIME, size, new Vec3(x, 1, 1.5));
        measured.add(String.format(Locale.ROOT, "%s/%d: width %.3f, height %.3f, eye %.3f, health %.1f, attack %.1f", entry.getKey(), size, slime.getBbWidth(),
                                   slime.getBbHeight(), slime.getEyeHeight(), slime.getMaxHealth(), slime.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        if (slime.getSize() != size) {
          problems.add(entry.getKey() + " set to size " + size + " reports " + slime.getSize());
        }
        if (Math.abs(slime.getBbWidth() - vanilla.getBbWidth()) > 1.0E-4 || Math.abs(slime.getBbHeight() - vanilla.getBbHeight()) > 1.0E-4
            || Math.abs(slime.getEyeHeight() - vanilla.getEyeHeight()) > 1.0E-4) {
          problems.add(String.format(Locale.ROOT, "%s size %d is %.3f x %.3f (eye %.3f), the vanilla slime is %.3f x %.3f (eye %.3f)", entry.getKey(), size,
                                     slime.getBbWidth(), slime.getBbHeight(), slime.getEyeHeight(), vanilla.getBbWidth(), vanilla.getBbHeight(), vanilla.getEyeHeight()));
        }
        if (slime.getMaxHealth() != size * size) {
          problems.add(entry.getKey() + " size " + size + " has " + slime.getMaxHealth() + " max health, expected " + size * size);
        }
        slime.discard();
        vanilla.discard();
      }
      // the box natural spawns and spawners check for room (EntityType#getSpawnAABB): as large as the vanilla slime's, so spawning does not loosen
      AABB spawnBox = type.getSpawnAABB(0, 0, 0), vanillaBox = EntityType.SLIME.getSpawnAABB(0, 0, 0);
      if (Math.abs(spawnBox.getXsize() - vanillaBox.getXsize()) > 1.0E-4 || Math.abs(spawnBox.getYsize() - vanillaBox.getYsize()) > 1.0E-4) {
        problems.add(String.format(Locale.ROOT, "%s spawn box is %.3f x %.3f, the vanilla slime's is %.3f x %.3f", entry.getKey(),
                                   spawnBox.getXsize(), spawnBox.getYsize(), vanillaBox.getXsize(), vanillaBox.getYsize()));
      }
      x += 3;
    }
    TConstruct.LOG.info("tinker_slimes_size: {}", String.join("; ", measured));
    helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
    helper.succeed();
  }
}
