package slimeknights.tconstruct.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.shared.inventory.BlockContainerOpenedTrigger;
import slimeknights.tconstruct.tables.TinkerTables;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The Tinkers container opened trigger honours its player predicate (M9 plan R1 guard S6). MC 26.3 removes {@code ContextAwarePredicate}
 * (the trigger's {@code player} field becomes a holder), so a port that decodes the field but drops it would award the criterion to any
 * player. Each case decodes a criterion through the trigger codec (the data path), registers it as a listener of a mock player, triggers it
 * the way an opened menu does, and checks whether the criterion was awarded.
 */
public class AdvancementTriggerGameTests {
  /** Encodes the criterion to JSON and decodes it back, as an advancement file would be read */
  private static Criterion<?> throughJson(GameTestHelper helper, Criterion<?> criterion, List<String> problems, String name, boolean expectPlayer) {
    DynamicOps<JsonElement> ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
    JsonElement json = Criterion.CODEC.encodeStart(ops, criterion).getOrThrow();
    boolean hasPlayer = json.getAsJsonObject().getAsJsonObject("conditions").has("player");
    if (hasPlayer != expectPlayer) {
      problems.add(name + ": encoded criterion " + (expectPlayer ? "lacks" : "has") + " a player predicate: " + json);
    }
    return Criterion.CODEC.parse(ops, json).getOrThrow();
  }

  /** A criterion of the trigger for the block entity type, with a player predicate requiring the entity type if set */
  private static Criterion<BlockContainerOpenedTrigger.Instance> criterion(GameTestHelper helper, BlockEntityType<?> type, EntityType<?> player) {
    return TinkerCommons.CONTAINER_OPENED_TRIGGER.createCriterion(new BlockContainerOpenedTrigger.Instance(
      Optional.ofNullable(player).map(entityType -> EntityPredicate.wrap(EntityPredicate.Builder.entity().of(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENTITY_TYPE), entityType))),
      type));
  }

  /**
   * Registers the criterion as the only criterion of a new advancement on the player, triggers the trigger for the block entity, and
   * returns whether the advancement was completed
   */
  @SuppressWarnings("unchecked")
  private static boolean awarded(GameTestHelper helper, String name, Criterion<?> criterion, BlockEntity blockEntity) {
    ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
    PlayerAdvancements advancements = player.getAdvancements();
    AdvancementHolder holder = Advancement.Builder.advancement().addCriterion("opened", criterion).build(TConstruct.getResource("gametest/" + name));
    // the loaded smeltery and foundry advancements use the trigger, so the player already has its listener map; add ours to it
    Map<PlayerAdvancements.TriggerInstanceKey, BlockContainerOpenedTrigger.Instance> listeners = advancements.getTriggerMapForType(TinkerCommons.CONTAINER_OPENED_TRIGGER);
    helper.assertTrue(listeners != null, Component.literal("no listener of the container opened trigger: the loaded advancements no longer use it"));
    listeners.put(new PlayerAdvancements.TriggerInstanceKey(holder, "opened"), (BlockContainerOpenedTrigger.Instance) criterion.triggerInstance());
    TinkerCommons.CONTAINER_OPENED_TRIGGER.trigger(blockEntity, player.getInventory());
    return advancements.getOrStartProgress(holder).isDone();
  }

  /** The container opened trigger awards only a player matching its player predicate, and only for its block entity type */
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void container_opened_trigger_checks_the_player(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
    level.setBlockAndUpdate(pos, TinkerTables.craftingStation.get().defaultBlockState());
    BlockEntity station = level.getBlockEntity(pos);
    helper.assertTrue(station != null, Component.literal("no crafting station block entity"));
    BlockEntityType<?> stationType = station.getType();
    BlockEntityType<?> otherType = TinkerTables.castChestTile.get();

    List<String> problems = new ArrayList<>();
    Map<String, Boolean> cases = new TreeMap<>();
    cases.put("player predicate not matching", awarded(helper, "zombie_only", throughJson(helper, criterion(helper, stationType, EntityTypes.ZOMBIE), problems, "zombie_only", true), station));
    cases.put("player predicate matching", awarded(helper, "player_only", throughJson(helper, criterion(helper, stationType, EntityTypes.PLAYER), problems, "player_only", true), station));
    cases.put("no player predicate", awarded(helper, "anyone", throughJson(helper, criterion(helper, stationType, null), problems, "anyone", false), station));
    cases.put("other block entity type", awarded(helper, "cast_chest", throughJson(helper, criterion(helper, otherType, null), problems, "cast_chest", false), station));
    Map<String, Boolean> expected = Map.of("player predicate not matching", false, "player predicate matching", true, "no player predicate", true, "other block entity type", false);
    if (!cases.equals(new TreeMap<>(expected))) {
      problems.add("awarded " + cases + ", expected " + new TreeMap<>(expected));
    }
    helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
    helper.succeed();
  }
}
