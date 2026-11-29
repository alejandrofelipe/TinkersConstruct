package slimeknights.tconstruct.shared.client;

import com.mojang.blaze3d.font.GlyphInfo;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Glyph source rounding every glyph advance down to a whole pixel. 26.2 advances unifont glyphs by half pixels ({@code UnihexProvider}:
 * {@code width / 2.0F + 1}, was {@code width / 2 + 1}), which makes the uniform font about 3% wider: book lines wrapped earlier and long page
 * titles were cut ("Materials & You" drew "Materials &"). The Tinkers books are laid out for whole pixel advances, so their font keeps them.
 * <p>
 * Glyphs with a whole advance are returned as they are; the others are wrapped, the wrapper kept per codepoint for as long as the source
 * returns the same glyph. The source is asked on every call: a font option change ({@code FontManager#updateOptions}) reloads the font set
 * in place, closing the glyph textures and baking new glyphs behind the same source, so a wrapper of an older glyph would draw from a closed
 * texture.
 */
public class WholePixelGlyphSource implements GlyphSource {
  private final GlyphSource source;
  private final Int2ObjectMap<Rounded> cache = new Int2ObjectOpenHashMap<>();

  public WholePixelGlyphSource(GlyphSource source) {
    this.source = source;
  }

  /** Source this wraps, to compare against for a reload */
  public GlyphSource source() {
    return source;
  }

  @Override
  public BakedGlyph getGlyph(int codepoint) {
    BakedGlyph glyph = source.getGlyph(codepoint);
    float advance = glyph.info().getAdvance();
    float whole = (float) Math.floor(advance);
    if (whole == advance) {
      return glyph;
    }
    Rounded rounded = cache.get(codepoint);
    if (rounded == null || rounded.glyph != glyph) {
      rounded = new Rounded(glyph, whole);
      cache.put(codepoint, rounded);
    }
    return rounded;
  }

  /**
   * {@code Font} draws an obfuscated glyph ({@code §k}) as a random glyph of the width it measured, {@code ceil} of the advance this source gave,
   * i.e. the whole pixel advance. The source picks among glyphs whose raw advance rounds up to that width, which round down to one less when
   * they have a half pixel advance, so the random glyph advances by the width it was picked for, matching the measured text.
   */
  @Override
  public BakedGlyph getRandomGlyph(RandomSource random, int width) {
    BakedGlyph glyph = source.getRandomGlyph(random, width);
    return glyph.info().getAdvance() == width ? glyph : new Rounded(glyph, width);
  }

  /** Returns the glyph with its advance rounded down to a whole pixel, the same glyph if it already is whole */
  public static BakedGlyph wholePixel(BakedGlyph glyph) {
    float advance = glyph.info().getAdvance();
    float whole = (float) Math.floor(advance);
    return whole == advance ? glyph : new Rounded(glyph, whole);
  }

  /** Glyph drawn as the given one with another advance */
  private static final class Rounded implements BakedGlyph, GlyphInfo {
    private final BakedGlyph glyph;
    private final GlyphInfo info;
    private final float advance;

    private Rounded(BakedGlyph glyph, float advance) {
      this.glyph = glyph;
      this.info = glyph.info();
      this.advance = advance;
    }

    @Override
    public GlyphInfo info() {
      return this;
    }

    @Override
    public float getAdvance() {
      return advance;
    }

    @Override
    public float getBoldOffset() {
      return info.getBoldOffset();
    }

    @Override
    public float getShadowOffset() {
      return info.getShadowOffset();
    }

    @Override
    public TextRenderable.@Nullable Styled createGlyph(float x, float y, int color, int shadowColor, Style style, float boldOffset, float shadowOffset) {
      return glyph.createGlyph(x, y, color, shadowColor, style, boldOffset, shadowOffset);
    }
  }
}
