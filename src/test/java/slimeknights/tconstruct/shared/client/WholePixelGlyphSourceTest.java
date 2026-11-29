package slimeknights.tconstruct.shared.client;

import com.mojang.blaze3d.font.GlyphInfo;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

  /**
   * Source mapping a codepoint to an advance of codepoint / 2 (odd codepoints have half pixel advances, like 26.2 unifont glyphs of odd width).
   * Like {@code FontSet}, it returns the same glyph per codepoint until {@link #reload()}, which bakes new ones behind the same source.
   */
  private static class FakeSource implements GlyphSource {
    private final Map<Integer,FakeGlyph> glyphs = new HashMap<>();
    /** Advance of the glyph {@link #getRandomGlyph} returns */
    private float randomAdvance = 3.5f;

    @Override
    public BakedGlyph getGlyph(int codepoint) {
      return glyphs.computeIfAbsent(codepoint, c -> new FakeGlyph(c / 2f));
    }

    @Override
    public BakedGlyph getRandomGlyph(RandomSource random, int width) {
      return new FakeGlyph(randomAdvance);
    }

    /** As {@code FontSet#reload}: the glyphs from before are dropped (their textures closed) */
    void reload() {
      glyphs.clear();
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
  void sourceRoundsEveryGlyphAndKeepsTheWrapperWhileTheGlyphStays() {
    FakeSource source = new FakeSource();
    WholePixelGlyphSource whole = new WholePixelGlyphSource(source);
    // width of "codepoints 7..13": raw 3.5 + 4 + 4.5 + 5 + 5.5 + 6 + 6.5 = 35, whole pixels 3 + 4 + 4 + 5 + 5 + 6 + 6 = 33
    float width = 0;
    for (int codepoint = 7; codepoint <= 13; codepoint++) {
      width += whole.getGlyph(codepoint).info().getAdvance();
    }
    assertThat(width).isEqualTo(33f);
    // wrapped once while the source returns the same glyph; a whole advance glyph is the source's own
    assertThat(whole.getGlyph(9)).isSameAs(whole.getGlyph(9));
    assertThat(whole.getGlyph(8)).isSameAs(source.getGlyph(8));
    assertThat(whole.source()).isSameAs(source);
  }

  /** A font option change reloads the font set in place (same source, new glyphs, the old textures closed): the wrapper must follow */
  @Test
  void reloadedSourceGlyphsAreWrappedAgain() {
    FakeSource source = new FakeSource();
    WholePixelGlyphSource whole = new WholePixelGlyphSource(source);
    BakedGlyph before = whole.getGlyph(9);
    BakedGlyph wholeBefore = whole.getGlyph(8);
    FakeGlyph rawBefore = (FakeGlyph) source.getGlyph(9);

    source.reload();
    BakedGlyph after = whole.getGlyph(9);
    assertThat(after).isNotSameAs(before);
    assertThat(after.info().getAdvance()).isEqualTo(4f);
    assertThat(whole.getGlyph(8)).isNotSameAs(wholeBefore).isSameAs(source.getGlyph(8));
    // drawing goes to the glyph baked by the reload, never to the one from before
    after.createGlyph(1, 0, -1, 0, Style.EMPTY, 0.5f, 0.5f);
    assertThat(((FakeGlyph) source.getGlyph(9)).drawnAt).containsExactly(1f);
    assertThat(rawBefore.drawnAt).isEmpty();
  }

  /**
   * {@code Font} draws an obfuscated glyph as a random one of width {@code ceil(advance)}, the whole pixel advance it measured. The source picks
   * among glyphs whose raw advance rounds up to that width, so a half pixel one (3.5 for width 4) must still advance by the measured 4, not 3.
   */
  @Test
  void randomGlyphAdvancesByTheMeasuredWidth() {
    FakeSource source = new FakeSource();
    WholePixelGlyphSource whole = new WholePixelGlyphSource(source);
    int measured = (int) Math.ceil(whole.getGlyph(8).info().getAdvance());
    assertThat(measured).isEqualTo(4);
    source.randomAdvance = 3.5f;
    assertThat(whole.getRandomGlyph(RandomSource.create(), measured).info().getAdvance()).isEqualTo(4f);
    source.randomAdvance = 4f;
    assertThat(whole.getRandomGlyph(RandomSource.create(), measured).info().getAdvance()).isEqualTo(4f);
  }
}
