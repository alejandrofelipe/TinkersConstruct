package slimeknights.tconstruct.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import slimeknights.tconstruct.gadgets.item.PiggyBackPackItem;

/**
 * MC 1.21.4 added a check to {@code Entity#startRiding}: on the server, a vehicle whose type does not save is refused. Players never save into chunks
 * ({@code EntityTypes.PLAYER} is {@code noSave()}), so the piggyback pack could not put a mob on the player's back any more. While the pack mounts its
 * target on that vehicle ({@link PiggyBackPackItem#isMountingOn}, keyed by passenger and vehicle), that one check passes. The pack mounts with
 * {@code force = true}, as upstream did, so {@code canRide} (the boarding cooldown) and {@code canAddPassenger} are skipped; the other checks of
 * {@code startRiding} (already riding it, {@code couldAcceptPassenger}, passenger loops, the mount event) still run. Matches the 1.21.1 behaviour: a
 * carried mob is not saved with the chunk while it rides, and the player drops it on logout ({@code ServerPlayer#disconnect} ejects the passengers).
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
  @ModifyExpressionValue(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
  private boolean tconstruct$piggybackMountsOnPlayers(boolean canSerialize, @Local(argsOnly = true) Entity entityToRide) {
    return canSerialize || PiggyBackPackItem.isMountingOn((Entity) (Object) this, entityToRide);
  }
}
