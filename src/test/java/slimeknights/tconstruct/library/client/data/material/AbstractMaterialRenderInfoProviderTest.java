package slimeknights.tconstruct.library.client.data.material;

import com.google.gson.JsonObject;
import net.minecraft.data.PackOutput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import slimeknights.tconstruct.library.client.data.spritetransformer.GreyToColorMapping;
import slimeknights.tconstruct.library.client.data.spritetransformer.IColorMapping;
import slimeknights.tconstruct.library.client.data.spritetransformer.ISpriteTransformer;
import slimeknights.tconstruct.library.client.data.spritetransformer.RecolorSpriteTransformer;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.test.BaseMcTest;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Render info color {@link AbstractMaterialRenderInfoProvider} derives from the material's sprite transformer */
class AbstractMaterialRenderInfoProviderTest extends BaseMcTest {
  private static final MaterialId PALETTE = new MaterialId("testmod", "palette");
  private static final MaterialId EXPLICIT = new MaterialId("testmod", "explicit");
  /** Skyslime's grey 216 color, ARGB: teal */
  private static final int GREY_216 = 0xFF82D7D5;

  @TempDir
  Path output;

  /** The generator JSON needs the transformer types registered, as {@code TinkerClient} does on the client */
  @BeforeAll
  static void registerTransformers() {
    ISpriteTransformer.SERIALIZER.registerDeserializer(RecolorSpriteTransformer.NAME, RecolorSpriteTransformer.DESERIALIZER);
    IColorMapping.SERIALIZER.registerDeserializer(GreyToColorMapping.NAME, GreyToColorMapping.DESERIALIZER);
  }

  /** Builds the render info JSON of the given material, both test materials use a palette with {@link #GREY_216} */
  private JsonObject renderInfo(MaterialId material, boolean explicitColor) {
    AbstractMaterialSpriteProvider sprites = new AbstractMaterialSpriteProvider() {
      @Override
      public String getName() {
        return "Test material sprites";
      }

      @Override
      protected void addAllMaterials() {
        for (MaterialId id : new MaterialId[] {PALETTE, EXPLICIT}) {
          buildMaterial(id).repairKit().colorMapper(GreyToColorMapping.builderFromBlack().addARGB(63, 0xFF2F5351).addARGB(216, GREY_216).addARGB(255, 0xFFC9F4FE).build());
        }
      }
    };
    JsonObject[] json = new JsonObject[1];
    AbstractMaterialRenderInfoProvider provider = new AbstractMaterialRenderInfoProvider(new PackOutput(output), sprites, null) {
      @Override
      protected void addMaterialRenderInfo() {
        RenderInfoBuilder builder = buildRenderInfo(material);
        if (explicitColor) {
          builder.color(0x2376DD);
        }
        json[0] = builder.build(material);
      }

      @Override
      public String getName() {
        return "Test material render info";
      }
    };
    provider.addMaterialRenderInfo();
    return json[0];
  }

  @Test
  void paletteMaterial_colorIsGrey216Unswapped() {
    // the sprite pipeline is ARGB since 1.21.4; swapping red and blue made skyslime FFD5D782 (olive) instead of FF82D7D5 (teal)
    assertThat(renderInfo(PALETTE, false).get("color").getAsString()).isEqualTo("FF82D7D5");
  }

  @Test
  void explicitColor_winsOverPalette() {
    assertThat(renderInfo(EXPLICIT, true).get("color").getAsString()).isEqualTo("FF2376DD");
  }
}
