package slimeknights.tconstruct.gametest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.gadgets.entity.shuriken.FlintShurikenEntity;
import slimeknights.tconstruct.library.fluid.FluidAction;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.fluid.EffectLevel;
import slimeknights.tconstruct.library.modifiers.fluid.FluidEffectContext;
import slimeknights.tconstruct.library.modifiers.fluid.entity.PotionFluidEffect;
import slimeknights.tconstruct.library.recipe.TagPredicate;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.ModifierIds;
import slimeknights.tconstruct.tools.data.material.MaterialIds;
import slimeknights.tconstruct.tools.modules.ranged.ammo.TippedModule;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Damage cooldown reference (M9 plan R1 guard S17): 26.3 makes {@code Entity#invulnerableTime} private and moves a living entity's damage
 * cooldown to the new {@code LivingEntity#damageCooldownTime}. Tinkers resets the cooldown around its extra damage; reset through an access
 * transformer on the old field, everything would still compile but the reset would no longer touch the cooldown, and the extra damage would
 * silently stop landing on a target that was just hit. Each test hits a cow first ({@link #PRE_HIT} damage: last hurt 10, cooldown 20 ticks),
 * then runs one Tinkers damage path and compares the health it took with the same path on a fresh cow. A third cow is the control: a plain
 * hit of 1 within the cooldown deals nothing, so a passing test proves the reset, not a missing cooldown.
 */
public class DamageCooldownGameTests {
  /** Damage of the first hit, at least the damage of every tested path so the cooldown would block it completely without the reset */
  private static final float PRE_HIT = 10;
  /** Allowed difference between two health deltas */
  private static final float TOLERANCE = 1e-3f;

  /** Fills the arena floor with stone */
  private static void floor(GameTestHelper helper) {
    for (int x = 0; x < 9; x++) {
      for (int z = 0; z < 9; z++) {
        helper.setBlock(x, 0, z, Blocks.STONE);
      }
    }
  }

  /** A cow without AI goals and 100 health at the relative position, so no hit kills it */
  private static Cow cow(GameTestHelper helper, double x, double z) {
    Cow cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(x, 1, z));
    Objects.requireNonNull(cow.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(100);
    cow.setHealth(100);
    return cow;
  }

  /** Health the cow loses to the action */
  private static float damageDealt(Cow cow, Consumer<Cow> action) {
    float before = cow.getHealth();
    action.accept(cow);
    return before - cow.getHealth();
  }

  /** A plain hit, which puts the target inside its damage cooldown */
  private static float plainHit(GameTestHelper helper, Cow cow, float damage) {
    return damageDealt(cow, target -> target.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), damage));
  }

  /**
   * Runs the damage path on a fresh cow (expected damage) and on a cow hit {@link #PRE_HIT} right before (inside the damage cooldown), and
   * checks both took the same damage. The control cow checks that the cooldown blocks a plain hit at that moment.
   */
  private static void expectFullDamageWithinCooldown(GameTestHelper helper, String path, Consumer<Cow> damage) {
    floor(helper);
    Cow fresh = cow(helper, 1.5, 4.5);
    Cow cooled = cow(helper, 4.5, 4.5);
    Cow control = cow(helper, 7.5, 4.5);

    float expected = damageDealt(fresh, damage);
    helper.assertTrue(expected > 0 && expected <= PRE_HIT, Component.literal(String.format(Locale.ROOT,
      "test setup: %s should deal between 0 and %.1f damage on a fresh cow, dealt %.3f", path, PRE_HIT, expected)));

    plainHit(helper, control, PRE_HIT);
    float blocked = plainHit(helper, control, 1);
    helper.assertTrue(blocked == 0, Component.literal(String.format(Locale.ROOT,
      "control: a plain hit of 1 right after a hit of %.1f dealt %.3f, the damage cooldown no longer blocks it", PRE_HIT, blocked)));

    plainHit(helper, cooled, PRE_HIT);
    float dealt = damageDealt(cooled, damage);
    helper.assertTrue(Math.abs(dealt - expected) < TOLERANCE, Component.literal(String.format(Locale.ROOT,
      "%s dealt %.3f right after a hit of %.1f, expected %.3f as on a fresh cow: its damage cooldown reset no longer applies", path, dealt, PRE_HIT, expected)));
    helper.succeed();
  }

  /** {@code ToolAttackUtil#hurtNoInvulnerableTime}, the secondary damage of traits and {@code CustomExplosion} */
  @TinkerGameTest(template = "gametest/empty_9x9x9", timeoutTicks = 100)
  public static void damage_cooldown_hurt_no_invulnerable_time(GameTestHelper helper) {
    expectFullDamageWithinCooldown(helper, "ToolAttackUtil#hurtNoInvulnerableTime",
      cow -> ToolAttackUtil.hurtNoInvulnerableTime(cow, helper.getLevel().damageSources().generic(), 4));
  }

  /** {@code BleedingEffect#applyEffectTick}, the lacerating modifier's effect */
  @TinkerGameTest(template = "gametest/empty_9x9x9", timeoutTicks = 100)
  public static void damage_cooldown_bleeding(GameTestHelper helper) {
    expectFullDamageWithinCooldown(helper, "bleeding",
      cow -> TinkerEffects.bleeding.get().applyEffectTick(helper.getLevel(), cow, 0));
  }

  /** {@code TippedModule#onProjectileHitEntity} with a harming potion, as tipped ammo hitting the target */
  @TinkerGameTest(template = "gametest/empty_9x9x9", timeoutTicks = 100)
  public static void damage_cooldown_tipped_harming(GameTestHelper helper) {
    Player thrower = helper.makeMockPlayer(GameType.SURVIVAL);
    ModifierEntry tipped = new ModifierEntry(ModifierIds.tipped, 4);
    expectFullDamageWithinCooldown(helper, "tipped harming", cow -> {
      FlintShurikenEntity projectile = new FlintShurikenEntity(helper.getLevel(), thrower);
      ModDataNBT data = new ModDataNBT();
      data.putString(tipped.getId().getLocation(), "minecraft:harming");
      TippedModule.INSTANCE.onProjectileHitEntity(ModifierNBT.EMPTY, data, tipped, projectile, new EntityHitResult(cow), null, cow);
      projectile.discard();
    });
  }

  /** {@code PotionFluidEffect#apply} with a harming potion fluid, as a fluid effect spilled on the target */
  @TinkerGameTest(template = "gametest/empty_9x9x9", timeoutTicks = 100)
  public static void damage_cooldown_potion_fluid_harming(GameTestHelper helper) {
    PotionFluidEffect effect = new PotionFluidEffect(1, TagPredicate.ANY);
    expectFullDamageWithinCooldown(helper, "potion fluid harming", cow -> {
      FluidStack fluid = new FluidStack(TinkerFluids.potion.get(), 250);
      fluid.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HARMING));
      effect.apply(fluid, new EffectLevel(1, 1), FluidEffectContext.builder(helper.getLevel()).target(cow), FluidAction.EXECUTE);
    });
  }


  /* ToolAttackUtil#performAttack: fast weapons shorten the cooldown of their target */

  /** Ticks between the two dagger attacks: the plain cooldown (20) still blocks then, the shortened one ({@code (20 + 20/speed) / 2}) no longer does */
  private static final int SECOND_ATTACK_DELAY = 7;

  /** A fully charged tool attack of the mock player on the target, as {@code ToolAttackUtil#attackEntity} does */
  private static void attack(Player player, ToolStack tool, Cow target) {
    player.setItemSlot(EquipmentSlot.MAINHAND, tool.createStack());
    ToolAttackUtil.performAttack(tool, ToolAttackContext.attacker(player).target(target).cooldown(1).toolAttributes(tool).build());
  }

  /**
   * {@code ToolAttackUtil#performAttack} averages the target's cooldown with {@code 20 / attack speed} after the hit, so a dagger (speed 2:
   * cooldown 15) lands a second full hit {@link #SECOND_ATTACK_DELAY} ticks later. The control cow takes two plain hits of the dagger's damage
   * with the same delay, and the second one is blocked.
   */
  @TinkerGameTest(template = "gametest/empty_9x9x9", timeoutTicks = 100)
  public static void damage_cooldown_fast_weapon(GameTestHelper helper) {
    floor(helper);
    Cow target = cow(helper, 2.5, 4.5);
    Cow control = cow(helper, 6.5, 4.5);
    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
    Vec3 pos = helper.absoluteVec(new Vec3(2.5, 1, 3));
    player.snapTo(pos.x, pos.y, pos.z, 0, 0);
    player.setOnGround(true);
    ToolStack dagger = ToolStack.from(ToolBuildHandler.createSingleMaterial((IModifiable) TinkerTools.dagger.get(), MaterialVariant.of((MaterialVariantId) MaterialIds.iron)));

    float speed = dagger.getStats().get(ToolStats.ATTACK_SPEED);
    int shortened = (20 + Math.round(20f / speed)) / 2;
    helper.assertTrue(shortened - SECOND_ATTACK_DELAY <= 9, Component.literal(String.format(Locale.ROOT,
      "test setup: the dagger's attack speed %.2f shortens the cooldown to %d, too long to land a hit %d ticks later", speed, shortened, SECOND_ATTACK_DELAY)));

    float first = damageDealt(target, cow -> attack(player, dagger, cow));
    helper.assertTrue(first > 0, Component.literal("the first dagger attack dealt no damage"));
    plainHit(helper, control, first);
    helper.runAfterDelay(SECOND_ATTACK_DELAY, () -> {
      float blocked = plainHit(helper, control, first);
      helper.assertTrue(blocked == 0, Component.literal(String.format(Locale.ROOT,
        "control: a plain hit of %.3f %d ticks after the same hit dealt %.3f, the damage cooldown no longer blocks it", first, SECOND_ATTACK_DELAY, blocked)));
      float second = damageDealt(target, cow -> attack(player, dagger, cow));
      helper.assertTrue(Math.abs(second - first) < TOLERANCE, Component.literal(String.format(Locale.ROOT,
        "a dagger attack %d ticks after the first dealt %.3f, expected %.3f: the fast weapon cooldown adjustment no longer applies (speed %.2f)",
        SECOND_ATTACK_DELAY, second, first, speed)));
      helper.succeed();
    });
  }
}
