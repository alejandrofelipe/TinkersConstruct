package slimeknights.tconstruct.library.client.item;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * First person block pose of Tinkers tools and shields, the only client item extension of tools on this line. Vanilla's
 * {@code ItemInHandRenderer#renderArmWithItem} turns any blocking item that is not a {@code ShieldItem} sideways (the sword block pose), and
 * no Tinkers tool or shield is one; their blocking item models ({@code tconstruct:charging} 2) set first person display transforms made for
 * the plain arm transform, upstream's (1.20.1 vanilla's) block pose. Everything else, the hand when not blocking included, is vanilla's.
 */
public class ToolBlockPoseClientExtension implements IClientItemExtensions {
  public static final ToolBlockPoseClientExtension INSTANCE = new ToolBlockPoseClientExtension();

  private ToolBlockPoseClientExtension() {}

  @Override
  public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTicks, float equipProgress, float swingProgress) {
    InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    if (player.isUsingItem() && player.getUseItemRemainingTicks() > 0 && player.getUsedItemHand() == hand && stack.getUseAnimation() == ItemUseAnimation.BLOCK) {
      // ItemInHandRenderer#applyItemArmTransform, without the rotation vanilla adds for a non-ShieldItem
      poseStack.translate((arm == HumanoidArm.RIGHT ? 1 : -1) * 0.56f, -0.52f + equipProgress * -0.6f, -0.72f);
      return true;
    }
    return false;
  }
}
