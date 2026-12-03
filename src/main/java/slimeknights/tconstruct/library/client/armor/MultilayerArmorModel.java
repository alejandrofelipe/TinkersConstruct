package slimeknights.tconstruct.library.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.client.armor.ArmorModelManager.ArmorModel;
import slimeknights.tconstruct.library.client.armor.TinkerArmorLayer.Context;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.TextureType;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;

/**
 * Renderer for worn armor that just applies the list of textures from its {@link ArmorModel}, called by {@link TinkerArmorLayer}.
 * 1.21.4: was a {@link Model} subclass returned from the custom armor model hook; models are now final, so this draws each texture layer on the
 * vanilla armor model instead.
 */
public class MultilayerArmorModel {
  public static final MultilayerArmorModel INSTANCE = new MultilayerArmorModel();

  protected MultilayerArmorModel() {}

  /**
   * Renders the armor worn in the given slot.
   * @param model       Armor model with the texture layers
   * @param stack       Worn stack
   * @param slot        Slot the stack is worn in
   * @param armorModel  Vanilla armor model for the slot, posed and showing the parts of the slot
   * @param context     Entity being rendered
   */
  public <S extends HumanoidRenderState> void render(ArmorModel model, ItemStack stack, EquipmentSlot slot, HumanoidModel<S> armorModel, Context<S> context) {
    renderLayers(model, stack, TextureType.fromSlot(slot), armorModel, context);
    // elytra modifier adds wings, drawn from the wings variant of the same layers
    if (slot == EquipmentSlot.CHEST && ModifierUtil.checkVolatileFlag(stack, ModifiableArmorItem.ELYTRA)) {
      PoseStack matrices = context.matrices();
      matrices.pushPose();
      // same offset and pose as vanilla's wings layer
      matrices.translate(0.0F, 0.0F, 0.125F);
      ElytraModel wings = context.wings();
      wings.setupAnim(context.state());
      renderLayers(model, stack, TextureType.WINGS, wings, context);
      matrices.popPose();
    }
  }

  /** Renders each texture layer of the armor model in order like vanilla's equipment layer, glint going on the first layer that renders */
  protected static void renderLayers(ArmorModel model, ItemStack stack, TextureType textureType, Model target, Context<?> context) {
    boolean glint = stack.hasFoil();
    for (ArmorTextureSupplier textureSupplier : model.layers()) {
      ArmorTexture texture = textureSupplier.getArmorTexture(stack, textureType, context.registryAccess());
      if (texture != ArmorTexture.EMPTY) {
        texture.renderTexture(target, context.matrices(), context.bufferSource(), context.packedLight(), OverlayTexture.NO_OVERLAY, 1, 1, 1, 1, glint);
        glint = false;
      }
    }
  }
}
