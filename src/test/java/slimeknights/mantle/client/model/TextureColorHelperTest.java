package slimeknights.mantle.client.model;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The average color of a sprite comes back as ARGB with the texture's own channels. 1.21.4+: {@code TextureAtlasSprite#getPixelRGBA} returns
 * ARGB ({@code NativeImage#getPixel}), where 1.21.1 returned the raw ABGR int; decoding it as ABGR swapped red and blue in every computed fluid
 * fog color. The sprites are read from real PNG bytes, so the test does not depend on how the image packs its pixels.
 */
class TextureColorHelperTest {
  /** Average color of a sprite whose pixels are all the given opaque RGB color */
  private static int averageOfUniform(String name, int width, int height, int rgb) throws IOException {
    BufferedImage awt = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    for (int x = 0; x < width; x++) {
      for (int y = 0; y < height; y++) {
        awt.setRGB(x, y, 0xFF000000 | rgb);
      }
    }
    ByteArrayOutputStream png = new ByteArrayOutputStream();
    assertThat(ImageIO.write(awt, "png", png)).isTrue();
    NativeImage image = NativeImage.read(png.toByteArray());
    try {
      ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mantle", "test/" + name);
      SpriteContents contents = new SpriteContents(id, new FrameSize(width, height), image, ResourceMetadata.EMPTY);
      TextureAtlasSprite sprite = new TextureAtlasSprite(ResourceLocation.withDefaultNamespace("blocks"), contents, width, height, 0, 0) {};
      return TextureColorHelper.getAverageColor(sprite);
    } finally {
      image.close();
    }
  }

  @Test
  void pureRedStaysRed() throws IOException {
    assertThat(Integer.toHexString(averageOfUniform("red", 1, 1, 0xFF0000))).isEqualTo("ffff0000");
  }

  @Test
  void pureBlueStaysBlue() throws IOException {
    assertThat(Integer.toHexString(averageOfUniform("blue", 1, 1, 0x0000FF))).isEqualTo("ff0000ff");
  }

  /** A color with three distinct channels, like a honey texture: each channel lands where it was (within float rounding) */
  @Test
  void orangeKeepsEveryChannel() throws IOException {
    int color = averageOfUniform("orange", 2, 2, 0xE08020);
    assertThat(color >>> 24).isEqualTo(0xFF);
    assertThat(color >> 16 & 0xFF).isBetween(0xDF, 0xE0);
    assertThat(color >> 8 & 0xFF).isBetween(0x7F, 0x80);
    assertThat(color & 0xFF).isBetween(0x1F, 0x20);
  }
}
