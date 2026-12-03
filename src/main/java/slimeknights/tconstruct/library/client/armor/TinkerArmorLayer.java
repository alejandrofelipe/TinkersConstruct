package slimeknights.tconstruct.library.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import slimeknights.tconstruct.library.client.armor.ArmorModelManager.ArmorModelDispatcher;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Draws worn armor whose client extensions are an {@link ArmorModelDispatcher}, from the texture layers of its armor model.
 * Mirrors vanilla's {@link HumanoidArmorLayer}, and is added next to it on every renderer that has one, using the same armor models.
 * <p>
 * 1.21.4: replaces returning a custom model from the armor model hook, which can no longer composite dynamic layers ({@code Model#renderToBuffer}
 * is final). Tinkers armor drawn from an armor model sets an equipment asset whose layers the dispatcher skips (see
 * {@code ModifiableArmorItem#EQUIPMENT_ASSET}), so vanilla's layer draws nothing for it.
 */
public class TinkerArmorLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>, A extends HumanoidModel<S>> extends RenderLayer<S, M> {
  private final A innerModel;
  private final A outerModel;
  private final A innerModelBaby;
  private final A outerModelBaby;
  private final ElytraModel elytraModel;
  private final ElytraModel elytraBabyModel;

  public TinkerArmorLayer(RenderLayerParent<S, M> renderer, A innerModel, A outerModel, A innerModelBaby, A outerModelBaby, EntityModelSet models) {
    super(renderer);
    this.innerModel = innerModel;
    this.outerModel = outerModel;
    this.innerModelBaby = innerModelBaby;
    this.outerModelBaby = outerModelBaby;
    this.elytraModel = new ElytraModel(models.bakeLayer(ModelLayers.ELYTRA));
    this.elytraBabyModel = new ElytraModel(models.bakeLayer(ModelLayers.ELYTRA_BABY));
  }

  /**
   * Adds this layer right after the vanilla armor layer of the renderer, reusing its armor models. Does nothing if the renderer has no armor layer.
   * @param renderer  Renderer to add the layer to
   * @param models    Model set to bake the wing models
   */
  @SuppressWarnings({"unchecked", "rawtypes"})
  public static void addTo(@Nullable EntityRenderer<?,?> renderer, EntityModelSet models) {
    if (renderer instanceof LivingEntityRenderer<?,?,?> living) {
      List<RenderLayer> layers = (List<RenderLayer>)(List<?>)living.layers;
      for (int i = 0; i < layers.size(); i++) {
        if (layers.get(i) instanceof HumanoidArmorLayer armorLayer) {
          layers.add(i + 1, new TinkerArmorLayer(living, armorLayer.innerModel, armorLayer.outerModel, armorLayer.innerModelBaby, armorLayer.outerModelBaby, models));
          return;
        }
      }
    }
  }

  @Override
  public void render(PoseStack matrices, MultiBufferSource bufferSource, int packedLight, S state, float yRot, float xRot) {
    ClientLevel level = Minecraft.getInstance().level;
    if (level == null) {
      return;
    }
    Context<S> context = new Context<>(state, getParentModel(), state.isBaby ? elytraBabyModel : elytraModel, matrices, bufferSource, packedLight, level.registryAccess());
    // same order as vanilla
    renderPiece(state.chestEquipment, EquipmentSlot.CHEST, context);
    renderPiece(state.legsEquipment, EquipmentSlot.LEGS, context);
    renderPiece(state.feetEquipment, EquipmentSlot.FEET, context);
    renderPiece(state.headEquipment, EquipmentSlot.HEAD, context);
  }

  /** Renders a single armor piece if it draws through an armor model, posing the armor model like vanilla's armor layer does */
  private void renderPiece(ItemStack stack, EquipmentSlot slot, Context<S> context) {
    if (!stack.isEmpty() && HumanoidArmorLayer.shouldRender(stack, slot) && IClientItemExtensions.of(stack) instanceof ArmorModelDispatcher dispatcher) {
      // the armor models are shared with the vanilla layer, which left them posed and shown for its last piece
      A armorModel = getArmorModel(context.state(), slot);
      getParentModel().copyPropertiesTo(armorModel);
      setPartVisibility(armorModel, slot);
      dispatcher.renderArmor(stack, slot, armorModel, context);
    }
  }

  /** Same model choice as vanilla's armor layer: the inner model for leggings */
  private A getArmorModel(S state, EquipmentSlot slot) {
    if (slot == EquipmentSlot.LEGS) {
      return state.isBaby ? innerModelBaby : innerModel;
    }
    return state.isBaby ? outerModelBaby : outerModel;
  }

  /** Same parts as vanilla's {@code HumanoidArmorLayer#setPartVisibility} */
  private static void setPartVisibility(HumanoidModel<?> model, EquipmentSlot slot) {
    model.setAllVisible(false);
    switch (slot) {
      case HEAD -> {
        model.head.visible = true;
        model.hat.visible = true;
      }
      case CHEST -> {
        model.body.visible = true;
        model.rightArm.visible = true;
        model.leftArm.visible = true;
      }
      case LEGS -> {
        model.body.visible = true;
        model.rightLeg.visible = true;
        model.leftLeg.visible = true;
      }
      case FEET -> {
        model.rightLeg.visible = true;
        model.leftLeg.visible = true;
      }
      default -> {}
    }
  }

  /**
   * Entity being rendered, passed to the armor renderers.
   * @param state           Render state of the entity
   * @param parent          Model of the entity, already posed for this state
   * @param wings           Wings model for armor with the elytra modifier, posed by the renderer drawing it
   * @param matrices        Pose of the entity
   * @param bufferSource    Buffers to draw into
   * @param packedLight     Packed light at the entity
   * @param registryAccess  Client registries, for trim lookups
   */
  public record Context<S extends HumanoidRenderState>(S state, HumanoidModel<S> parent, ElytraModel wings, PoseStack matrices, MultiBufferSource bufferSource, int packedLight, RegistryAccess registryAccess) {}
}
