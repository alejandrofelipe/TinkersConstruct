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
 * Glyphs with a whole advance are returned as they are; the others are wrapped once per codepoint.
 */
public class WholePixelGlyphSource implements GlyphSource {
  private final GlyphSource source;
  private final Int2ObjectMap<BakedGlyph> cache = new Int2ObjectOpenHashMap<>();

  public WholePixelGlyphSource(GlyphSource source) {
    this.source = source;
  }

  /** Source this wraps, to compare against for a reload */
  public GlyphSource source() {
    return source;
  }

  @Override
  public BakedGlyph getGlyph(int codepoint) {
    BakedGlyph glyph = cache.get(codepoint);
    if (glyph == null) {
      glyph = wholePixel(source.getGlyph(codepoint));
      cache.put(codepoint, glyph);
    }
    return glyph;
  }

  @Override
  public BakedGlyph getRandomGlyph(RandomSource random, int width) {
    return wholePixel(source.getRandomGlyph(random, width));
  }

  /** Returns the glyph with its advance rounded down to a whole pixel, the same glyph if it already is whole */
  public static BakedGlyph wholePixel(BakedGlyph glyph) {
    GlyphInfo info = glyph.info();
    float advance = info.getAdvance();
    float whole = (float) Math.floor(advance);
    if (whole == advance) {
      return glyph;
    }
    GlyphInfo wholeInfo = new GlyphInfo() {
      @Override
      public float getAdvance() {
        return whole;
      }

      @Override
      public float getBoldOffset() {
        return info.getBoldOffset();
      }

      @Override
      public float getShadowOffset() {
        return info.getShadowOffset();
      }
    };
    return new BakedGlyph() {
      @Override
      public GlyphInfo info() {
        return wholeInfo;
      }

      @Override
      public TextRenderable.@Nullable Styled createGlyph(float x, float y, int color, int shadowColor, Style style, float boldOffset, float shadowOffset) {
        return glyph.createGlyph(x, y, color, shadowColor, style, boldOffset, shadowOffset);
      }
    };
  }
}
