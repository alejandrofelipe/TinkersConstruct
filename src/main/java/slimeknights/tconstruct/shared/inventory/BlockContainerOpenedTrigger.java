package slimeknights.tconstruct.shared.inventory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import org.jspecify.annotations.Nullable;
import java.util.Optional;

/** Criteria that triggers when a container is opened */
public class BlockContainerOpenedTrigger extends SimpleCriterionTrigger<BlockContainerOpenedTrigger.Instance> {
  @Override
  public Codec<Instance> codec() {
    return Instance.CODEC;
  }

  /** Triggers this criteria */
  public void trigger(@Nullable BlockEntity tileEntity, @Nullable Inventory inv) {
    if (tileEntity != null && inv != null && inv.player instanceof ServerPlayer serverPlayer) {
      this.trigger(serverPlayer, instance -> instance.test(tileEntity.getType()));
    }
  }

  /** Trigger instance matching a specific block entity type. */
  public record Instance(Optional<Holder<LootItemCondition>> player, BlockEntityType<?> type) implements SimpleCriterionTrigger.SimpleInstance {
    public static final Codec<Instance> CODEC = RecordCodecBuilder.create(inst -> inst.group(
      LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
      Identifier.CODEC.fieldOf("type").<BlockEntityType<?>>xmap(
        id -> BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(id).orElseThrow(() -> new IllegalArgumentException("Unknown tile entity '" + id + "'")),
        type -> BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)
      ).forGetter(Instance::type)
    ).apply(inst, Instance::new));

    /** Builds a criterion matching the given block entity type, for use in datagen. */
    public static Criterion<Instance> container(BlockEntityType<?> type) {
      return slimeknights.tconstruct.shared.TinkerCommons.CONTAINER_OPENED_TRIGGER.createCriterion(new Instance(Optional.empty(), type));
    }

    /** Tests if this instance matches */
    public boolean test(BlockEntityType<?> type) {
      return this.type == type;
    }
  }
}
