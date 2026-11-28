package slimeknights.tconstruct.shared.client;

import com.mojang.blaze3d.font.GlyphInfo;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 26.2 unifont glyphs advance by half pixels; the Tinkers book font rounds them down to the whole pixels its pages are laid out for */
class WholePixelGlyphSourceTest {
  /** Glyph with the given advance, recording the draw calls it gets */
  private static class FakeGlyph implements BakedGlyph {
    private final GlyphInfo info;
    private final List<Float> drawnAt = new ArrayList<>();

    FakeGlyph(float advance) {
      this.info = new GlyphInfo() {
        @Override
        public float getAdvance() {
          return advance;
        }

        @Override
        public float getBoldOffset() {
          return 0.5f;
        }

        @Override
        public float getShadowOffset() {
          return 0.5f;
        }
      };
    }

    @Override
    public GlyphInfo info() {
      return info;
    }

    @Override
    public TextRenderable.Styled createGlyph(float x, float y, int color, int shadowColor, Style style, float boldOffset, float shadowOffset) {
      drawnAt.add(x);
      return null;
    }
  }

  /** Source mapping a codepoint to an advance of codepoint / 2 (odd codepoints have half pixel advances, like 26.2 unifont glyphs of odd width) */
  private static class FakeSource implements GlyphSource {
    private int lookups = 0;

    @Override
    public BakedGlyph getGlyph(int codepoint) {
      lookups++;
      return new FakeGlyph(codepoint / 2f);
    }

    @Override
    public BakedGlyph getRandomGlyph(RandomSource random, int width) {
      return new FakeGlyph(4.5f);
    }
  }

  @Test
  void halfPixelAdvanceRoundsDown() {
    FakeGlyph glyph = new FakeGlyph(4.5f);
    BakedGlyph whole = WholePixelGlyphSource.wholePixel(glyph);
    assertThat(whole.info().getAdvance()).isEqualTo(4f);
    assertThat(whole.info().getAdvance(true)).isEqualTo(4.5f);
    assertThat(whole.info().getShadowOffset()).isEqualTo(0.5f);
    // drawing goes to the original glyph
    whole.createGlyph(3, 0, -1, 0, Style.EMPTY, 0.5f, 0.5f);
    assertThat(glyph.drawnAt).containsExactly(3f);
  }

  @Test
  void wholeAdvanceKeepsTheGlyph() {
    FakeGlyph glyph = new FakeGlyph(5f);
    assertThat(WholePixelGlyphSource.wholePixel(glyph)).isSameAs(glyph);
  }

  @Test
  void sourceRoundsEveryGlyphAndCachesPerCodepoint() {
    FakeSource source = new FakeSource();
    WholePixelGlyphSource whole = new WholePixelGlyphSource(source);
    // width of "codepoints 7..13": raw 3.5 + 4 + 4.5 + 5 + 5.5 + 6 + 6.5 = 35, whole pixels 3 + 4 + 4 + 5 + 5 + 6 + 6 = 33
    float width = 0;
    for (int codepoint = 7; codepoint <= 13; codepoint++) {
      width += whole.getGlyph(codepoint).info().getAdvance();
    }
    assertThat(width).isEqualTo(33f);
    assertThat(whole.getGlyph(9)).isSameAs(whole.getGlyph(9));
    assertThat(source.lookups).isEqualTo(7);
    assertThat(whole.getRandomGlyph(RandomSource.create(), 4).info().getAdvance()).isEqualTo(4f);
    assertThat(whole.source()).isSameAs(source);
  }
}
