package slimeknights.tconstruct.shared;

import net.minecraft.resources.Identifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.ClientEventBase;
import slimeknights.tconstruct.common.TinkerEffect;
import slimeknights.tconstruct.library.client.book.TinkerBook;
import slimeknights.tconstruct.library.client.model.UniqueGuiModel;
import slimeknights.tconstruct.library.utils.DomainDisplayName;
import slimeknights.tconstruct.shared.client.FluidParticle;
import slimeknights.tconstruct.shared.client.WholePixelGlyphSource;

import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT)
public class CommonsClientEvents extends ClientEventBase {
  /** Vanilla's uniform font set (26.2 dropped the {@code Minecraft.UNIFORM_FONT} constant, the font file is unchanged) */
  private static final Identifier UNIFORM_FONT = Identifier.withDefaultNamespace("uniform");

  @SubscribeEvent
  static void addResourceListeners(AddClientReloadListenersEvent event) {
    DomainDisplayName.addResourceListener(event);
  }

  @SubscribeEvent
  static void registerBlockModelLoaders(ModelEvent.RegisterLoaders event) {
    event.register(TConstruct.getResource("gui"), UniqueGuiModel.LOADER);
  }

  @SubscribeEvent
  static void clientSetup(final FMLClientSetupEvent event) {
    Font unicode = unicodeFontRender();
    TinkerBook.MATERIALS_AND_YOU.fontRenderer = unicode;
    TinkerBook.TINKERS_GADGETRY.fontRenderer = unicode;
    TinkerBook.PUNY_SMELTING.fontRenderer = unicode;
    TinkerBook.MIGHTY_SMELTING.fontRenderer = unicode;
    TinkerBook.FANTASTIC_FOUNDRY.fontRenderer = unicode;
    TinkerBook.ENCYCLOPEDIA.fontRenderer = unicode;
  }

  /**
   * 1.21.4: {@code MobEffect#initializeClient} was removed; every Tinkers effect registers its client extensions here: the show/hide of
   * {@link TinkerEffect#initializeClient}, or the effect's own icons where it overrides it (carry). An addon's {@code TinkerEffect} gets the same
   * unless the addon registers one itself: lowest priority, after every mod's normal listeners ({@code ModLoader#postEvent} runs each priority across
   * all mods), so the addon's registration comes first and is skipped here instead of failing as a duplicate.
   */
  @SubscribeEvent(priority = EventPriority.LOWEST)
  static void registerClientExtensions(RegisterClientExtensionsEvent event) {
    for (MobEffect effect : BuiltInRegistries.MOB_EFFECT) {
      if (effect instanceof TinkerEffect tinker && !event.isMobEffectRegistered(effect)) {
        tinker.initializeClient(extensions -> event.registerMobEffect(extensions, effect));
      }
    }
  }

  @SubscribeEvent
  static void registerParticleFactories(RegisterParticleProvidersEvent event) {
    event.registerSpecial(TinkerCommons.fluidParticle.get(), new FluidParticle.Factory());
  }

  private static Font unicodeRenderer;

  /** Gets the unicode font renderer */
  public static Font unicodeFontRender() {
    if (unicodeRenderer == null)
      // 1.21.9: fonts take a provider of glyph sources per font description; the default font is drawn with the uniform font set,
      // every other description (other fonts, atlas sprites, player heads) resolves like the vanilla font
      unicodeRenderer = new Font(new Font.Provider() {
        /** Provider of the vanilla font, resolves every description */
        private Font.Provider vanilla() {
          return Minecraft.getInstance().font.provider;
        }

        /** Uniform font set, null if the resource packs do not define it */
        @Nullable
        private FontSet uniform() {
          return Minecraft.getInstance().fontManager.fontSets.get(UNIFORM_FONT);
        }

        /** Uniform glyphs with whole pixel advances, rebuilt when a reload replaces the font set */
        @Nullable
        private WholePixelGlyphSource wholePixel;

        @Override
        public GlyphSource glyphs(FontDescription fontDescription) {
          if (FontDescription.DEFAULT.equals(fontDescription)) {
            FontSet uniform = uniform();
            if (uniform != null) {
              // 26.2 advances unifont glyphs by half pixels; the books are laid out for whole ones (see WholePixelGlyphSource)
              GlyphSource source = uniform.source(false);
              if (wholePixel == null || wholePixel.source() != source) {
                wholePixel = new WholePixelGlyphSource(source);
              }
              return wholePixel;
            }
          }
          return vanilla().glyphs(fontDescription);
        }

        @Override
        public EffectGlyph effect() {
          FontSet uniform = uniform();
          return uniform != null ? uniform.whiteGlyph() : vanilla().effect();
        }
      });

    return unicodeRenderer;
  }
}
