package slimeknights.tconstruct.tools.modifiers.effect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.TinkerModifiers;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Effect for rendering the charge up when you start using a helmet */
public class HelmetChargingEffect extends MobEffect {
  public HelmetChargingEffect() {
    super(MobEffectCategory.NEUTRAL, -1);
  }

  // 1.21.4: MobEffect#initializeClient was removed; ToolClientEvents registers this on RegisterClientExtensionsEvent (it was never
  // registered from 1.21.4 to the post-M8 patch, so the icon fell back to the plain effect sprite)
  public void initializeClient(Consumer<IClientMobEffectExtensions> consumer) {
    consumer.accept(new IClientMobEffectExtensions() {
      // 1.21.6+: mob effect icons are GUI sprites (textures/gui/sprites/mob_effect/), the mob effect atlas is gone
      private static final Identifier BAR_KEY = TConstruct.getResource("mob_effect/helmet_charging_bar");
      private final Minecraft mc = Minecraft.getInstance();

      @Override
      public boolean isVisibleInInventory(MobEffectInstance instance) {
        return false;
      }

      // extractGuiIcon receives the icon position itself (the deprecated renderGuiIcon, which NeoForge's bridge calls, got it offset by -3)
      @Override
      public boolean extractGuiIcon(MobEffectInstance instance, Gui gui, GuiGraphicsExtractor graphics, int x, int y, int iconWidth, int iconHeight, int color) {
        // start by drawing the original texture, skip alpha
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(instance.getEffect()), x, y, 18, 18);

        // if the helmet has a drawtime, render the extra bar
        if (mc.player != null) {
          ItemStack helmet = mc.player.getItemBySlot(EquipmentSlot.HEAD);
          if (!helmet.isEmpty()) {
            // if we have a drawtime, draw the bar overlaying the icon
            int duration = instance.getDuration();
            int drawtime = ModifierUtil.getPersistentInt(helmet, GeneralInteractionModifierHook.KEY_DRAWTIME, 0);
            int dd = drawtime + 20;
            if (drawtime > 0 && duration < dd) {
              int height;
              if (duration < 20) {
                height = 18;
              } else {
                height = (dd - duration) * 18 / drawtime;
              }
              int yOffset = (18 - height);
              // 1.21.4: GuiGraphicsExtractor#innerBlit is private; clip the full bar sprite to its lower portion with a scissor
              graphics.enableScissor(x, y + yOffset, x + 18, y + 18);
              graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_KEY, x, y, 18, 18);
              graphics.disableScissor();
            }
          }
        }
        return true;
      }
    });
  }


  /* Helpers */

  /** Starts using the helmet with the charge time rendering */
  public static int startUsingHelmet(IToolStackView tool, LivingEntity living, float speedFactor) {
    int time = GeneralInteractionModifierHook.startDrawing(tool, living, speedFactor);
    living.addEffect(new MobEffectInstance(TinkerModifiers.helmetCharging, time + 20, 0, true, false, true));
    return time;
  }
}
