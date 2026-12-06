package slimeknights.tconstruct.library.client.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/** Client extensions for modifiable items. Used in non-armor items to adjust animations. */
public class ModifiableItemClientExtension implements IClientItemExtensions {
  private static final float PI = (float)Math.PI;

  public static final ModifiableItemClientExtension INSTANCE = new ModifiableItemClientExtension();

  protected ModifiableItemClientExtension() {}

  /** Static copy of {@link net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer#applyItemArmTransform(PoseStack, HumanoidArm, float)} */
  private static void applyItemArmTransform(PoseStack poseStack, float equippedProgress, int sideOffset) {
    poseStack.translate(sideOffset * 0.56f, -0.52f + equippedProgress * -0.6f, -0.72f);
  }

  /**
   * Upstream's (1.20.1) copy of the vanilla first person transforms, changed for Tinker tools. Since 26.2 it only handles what it customizes and
   * returns false (vanilla's transform) for the rest:
   * <ul>
   *   <li>Kept from upstream: bow and crossbow draw scaled by the draw time (crossbow merged into the general path), the throw pose with the tool
   *   diagonal and the charge scaled by the draw time ({@code TRIDENT}, 1.20.1's {@code SPEAR}: 1.21.11 renamed the trident hold and gave
   *   {@code SPEAR} to the new kinetic spear jab), eat/drink and brush (same as vanilla), {@code BLOCK} drawn like {@code NONE} (the 1.20.1 vanilla
   *   block pose: Tinkers shields are not {@code ShieldItem}s, and 26.2 vanilla's non-shield block pose would turn them sideways), the riptide spin
   *   at 105 degrees instead of vanilla's 65 (upstream's change, about the 45 degrees its throw pose adds for a diagonal tool).</li>
   *   <li>Vanilla: the other use animations the copy had no case for ({@code TOOT_HORN}, {@code BUNDLE}, the 1.21.11 {@code SPEAR} jab), and the
   *   hand when not using the item, where vanilla's {@code WHACK} swing is the same transform as the copy's and vanilla also honours the
   *   {@code swing_animation} component.</li>
   *   <li>{@code SPYGLASS}, the zoom modifier's tool zoom: not reached while it zooms, since 3.18.1 both hands are hidden then
   *   ({@code ModifierClientEvents#renderHand}, keyed on the zoom state, as vanilla hides the hands while scoping with a spyglass); upstream
   *   drew the zooming tool with no arm transform, which left the handle of a sword or a cleaver magnified near the camera. Any other
   *   {@code SPYGLASS} use falls back to vanilla's transform.</li>
   * </ul>
   */
  @Override
  public boolean applyForgeHandTransform(PoseStack poseStack, PlayerRenderState playerState, HumanoidArm arm, ItemStack stack, float partialTicks, float equipProgress, float swingProgress) {
    // 26.3: the extension gets the extracted render state instead of the player; the use state comes from the avatar and the first person state
    AvatarRenderState player = playerState.avatarRenderState;
    if (player == null) {
      return false;
    }
    FirstPersonHandsAndItemsRenderState hands = playerState.firstPersonHandsAndItems;
    // why don't you give me the arm that is used on the next line???
    InteractionHand hand = arm == player.mainArm ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    // vanilla extracts the use duration per hand with ItemStack#getUseDuration(player)
    int useDuration = hand == InteractionHand.MAIN_HAND ? hands.mainHandUseDuration : hands.offHandUseDuration;
    int useItemRemainingTicks = hands.useItemRemainingTicks;
    // this code is copied from ItemInHandRenderer#renderArmWithItem with changes made for Tinker tools
    // to avoid redundant operations, we copied even methods that are unmodified, changes are noted below
    int sideOffset = arm == HumanoidArm.RIGHT ? 1 : -1;
    if (player.isUsingItem && useItemRemainingTicks > 0 && player.useItemHand == hand) {
      ItemUseAnimation anim = stack.getUseAnimation();
      switch (anim) {
        // merged BLOCK and NONE - same code
        case NONE, BLOCK:
          applyItemArmTransform(poseStack, equipProgress, sideOffset);
          break;

        case EAT:
        case DRINK:
          // start: applyEatTransform
          float timeLeft = useItemRemainingTicks - partialTicks + 1;
          float percentage = timeLeft / useDuration;
          if (percentage < 0.8f) {
            poseStack.translate(0, Mth.abs(Mth.cos(timeLeft / 4f * PI) * 0.1f), 0);
          }

          float speed = 1 - (float)Math.pow(percentage, 27);
          int sideOffset1 = arm == HumanoidArm.RIGHT ? 1 : -1;
          poseStack.translate(speed * 0.6F * (float) sideOffset1, speed * -0.5f, speed * 0);
          poseStack.rotate(Axis.YP.rotationDegrees(sideOffset1 * speed * 90));
          poseStack.rotate(Axis.XP.rotationDegrees(speed * 10));
          poseStack.rotate(Axis.ZP.rotationDegrees(sideOffset1 * speed * 30));
          // end: applyEatTransform
          applyItemArmTransform(poseStack, equipProgress, sideOffset);
          break;

        // crossbow is moved from the vanilla special case to a general animation
        case BOW:
        case CROSSBOW: {
          boolean isBow = anim == ItemUseAnimation.BOW;
          applyItemArmTransform(poseStack, equipProgress, sideOffset);
          // change: merged in crossbow
          if (isBow) {
            poseStack.translate(sideOffset * -0.2785682f, 0.18344387f, 0.15731531f);
            poseStack.rotate(Axis.XP.rotationDegrees(-13.935f));
            poseStack.rotate(Axis.YP.rotationDegrees(sideOffset * 35.3f));
          } else {
            poseStack.translate(sideOffset * -0.4785682f, -0.094387f, 0.05731531f);
            poseStack.rotate(Axis.XP.rotationDegrees(-11.935f));
            poseStack.rotate(Axis.YP.rotationDegrees(sideOffset * 65.3f));
          }
          poseStack.rotate(Axis.ZP.rotationDegrees(sideOffset * -9.785f));

          float remainingTime = (float) useDuration - ((float) useItemRemainingTicks - partialTicks + 1);
          // change: scale charge by drawtime instead of a flat 20f or the crossbow enchantment
          float charge = remainingTime / ModifierUtil.getPersistentInt(stack, GeneralInteractionModifierHook.KEY_DRAWTIME, 20);
          // only bows do this weird charge formula
          if (isBow) {
            charge = (charge * charge + charge * 2) / 3;
          }
          if (charge > 1) {
            charge = 1;
          }

          if (charge > 0.1f) {
            // change: inlined expressions, replaced (value * 0) with 0
            poseStack.translate(0, Mth.sin((remainingTime - 0.1f) * 1.3f) * (charge - 0.1f) * 0.004f, 0);
          }
          // change: replaced (value * 0) with 0
          poseStack.translate(0, 0, charge * 0.04f);
          poseStack.scale(1, 1, 1 + charge * 0.2f);
          poseStack.rotate(Axis.YN.rotationDegrees(sideOffset * 45));
          break;
        }

        // 1.21.11: the trident hold was renamed from SPEAR to TRIDENT (SPEAR is now the kinetic spear jab, left to vanilla)
        case TRIDENT:
          applyItemArmTransform(poseStack, equipProgress, sideOffset);
          poseStack.translate(sideOffset * -0.5f, 0.7f, 0.1f);
          // change: added 45 degrees to take into account tools being diagonal
          poseStack.rotate(Axis.XP.rotationDegrees(-90));
          poseStack.rotate(Axis.YP.rotationDegrees(sideOffset * 35.3f));
          poseStack.rotate(Axis.ZP.rotationDegrees(sideOffset * -9.785f));
          float sRemainingTime = useDuration - (useItemRemainingTicks - partialTicks + 1);
          // change: scale charge by drawtime instead of a flat 10f, tridents have 2.0 drawspeed I decided
          float sCharge = sRemainingTime / ModifierUtil.getPersistentInt(stack, GeneralInteractionModifierHook.KEY_DRAWTIME, 20);
          if (sCharge > 1) {
            sCharge = 1;
          }

          if (sCharge > 0.1F) {
            // change: inlined expressions, replaced (value * 0) with 0
            poseStack.translate(0, Mth.sin((sRemainingTime - 0.1F) * 1.3F) * (sCharge - 0.1F) * 0.004F, 0);
          }
          poseStack.translate(0, 0, sCharge * 0.2f);
          poseStack.scale(1, 1, 1 + sCharge * 0.2f);
          poseStack.rotate(Axis.YN.rotationDegrees(sideOffset * 45));
          break;

        case BRUSH:
          // start: applyBrushTransform
          applyItemArmTransform(poseStack, equipProgress, sideOffset);
          float xRot = -15 + 75 * Mth.cos((1 - ((float) (useItemRemainingTicks % 10) - partialTicks + 1) / 10) * 2 * PI);
          if (arm != HumanoidArm.RIGHT) {
            poseStack.translate(0.1, 0.83, 0.35);
            poseStack.rotate(Axis.XP.rotationDegrees(-80));
            poseStack.rotate(Axis.YP.rotationDegrees(-90));
            poseStack.rotate(Axis.XP.rotationDegrees(xRot));
            poseStack.translate(-0.3, 0.22, 0.35);
          } else {
            poseStack.translate(-0.25, 0.22, 0.35);
            poseStack.rotate(Axis.XP.rotationDegrees(-80));
            poseStack.rotate(Axis.YP.rotationDegrees(90));
            poseStack.rotate(Axis.ZP.rotationDegrees(0));
            poseStack.rotate(Axis.XP.rotationDegrees(xRot));
          }
          // end: applyBrushTransform
          break;

        // change (26.2): no case in the copy, vanilla applies its arm transform (TOOT_HORN, BUNDLE, the 1.21.11 SPEAR jab). Also SPYGLASS: the zoom
        // modifier hides both hands while it zooms (ModifierClientEvents#renderHand), so this is only reached by a SPYGLASS use without that zoom
        default:
          return false;
      }
    } else if (player.isAutoSpinAttack) {
      applyItemArmTransform(poseStack, equipProgress, sideOffset);
      poseStack.translate(sideOffset * -0.4f, 0.8f, 0.3f);
      poseStack.rotate(Axis.YP.rotationDegrees(sideOffset * 105));
      poseStack.rotate(Axis.ZP.rotationDegrees(sideOffset * -85));
    } else {
      // change (26.2): the swing was a copy of vanilla's; vanilla also honours the swing_animation component (WHACK, STAB or NONE)
      return false;
    }
    return true;
  }
}
