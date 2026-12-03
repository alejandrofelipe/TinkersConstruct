package slimeknights.tconstruct.library.client.item;

import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import javax.annotation.Nullable;

/** Client extensions for modifiable crossbows. Adds in the arm pose when charged. */
public class ModifiableCrossbowClientExtension extends ModifiableItemClientExtension {
  public static final ModifiableCrossbowClientExtension INSTANCE = new ModifiableCrossbowClientExtension();

  protected ModifiableCrossbowClientExtension() {}

  /**
   * {@code CROSSBOW_HOLD} when loaded, else null. NeoForge's {@code PlayerRenderer#getArmPose(AbstractClientPlayer, HumanoidArm)} hands the
   * extension's pose to {@code PlayerRenderer#getArmPose(Player, ItemStack, InteractionHand, ArmPose)}, which returns any non-null pose before
   * vanilla's use animation poses, so null is what keeps vanilla's {@code CROSSBOW_CHARGE} while charging, {@code BLOCK} while blocking and
   * {@code ITEM} otherwise. Upstream (Forge 1.20.1) returned {@code ITEM} here, which was harmless there: Forge asked the extension last.
   */
  @Nullable
  @Override
  public ArmPose getArmPose(LivingEntity living, InteractionHand hand, ItemStack stack) {
    if (!living.swinging && !stack.isComponentsPatchEmpty()) {
      // must have ammo in persistent data
      if (ToolStack.from(stack).getPersistentData().contains(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO, Tag.TAG_COMPOUND)) {
        return ArmPose.CROSSBOW_HOLD;
      }
    }
    return null;
  }
}
