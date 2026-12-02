package slimeknights.tconstruct.library.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import slimeknights.tconstruct.test.BaseMcTest;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Item definitions {@link AbstractToolItemModelProvider#toolItem} builds for an addon tool model */
class AbstractToolItemModelProviderTest extends BaseMcTest {
  private static final ResourceLocation TOOL = ResourceLocation.fromNamespaceAndPath("testmod", "charge_tool");
  private static final String BASE = """
    { "loader": "tconstruct:tool", "parent": "neoforge:item/default-tool",
      "textures": { "head": "testmod:item/tool/charge_tool/head" },
      "parts": [ { "name": "head", "index": 0 } ],
      "overrides": [ %s ] }""";
  private static final String CHARGING = """
    { "predicate": { "tconstruct:charging": 1 }, "model": "testmod:item/tool/charge_tool/pulling" }""";
  private static final String BROKEN = """
    { "predicate": { "tconstruct:broken": 1 }, "model": "testmod:item/tool/charge_tool/broken" }""";

  @TempDir
  Path output;

  /** Provider for the one test tool: a pulling model and a broken model, both derived from the tool model like {@link AbstractToolItemModelProvider#tool} */
  private JsonObject itemModel(String overrides) {
    ResourceManager manager = mock(ResourceManager.class);
    byte[] json = BASE.formatted(overrides).getBytes(StandardCharsets.UTF_8);
    when(manager.getResource(any())).thenAnswer(invocation -> {
      ResourceLocation path = invocation.getArgument(0);
      return path.equals(ResourceLocation.fromNamespaceAndPath("testmod", "tool_models/charge_tool.json"))
             ? Optional.of(new Resource(mock(PackResources.class), () -> new ByteArrayInputStream(json)))
             : Optional.empty();
    });
    AbstractToolItemModelProvider provider = new AbstractToolItemModelProvider(new PackOutput(output), manager, "testmod") {
      @Override
      protected void addModels() throws IOException {
        JsonObject source = readToolJson(TOOL);
        transformTool("tool/charge_tool/pulling", source, "", false, '/', "pulling", "head");
        JsonObject broken = transformTool("tool/charge_tool/broken", source, "", false, '/', "broken", "head");
        toolItem(TOOL, source, broken);
      }

      @Override
      public String getName() {
        return "Test tool item models";
      }
    };
    CachedOutput cache = (path, data, hash) -> {};
    provider.run(cache).join();
    return provider.itemModels.get(TOOL).getAsJsonObject("model");
  }

  /** Texture of the tool model node */
  private static String head(JsonObject node) {
    assertThat(node.get("type").getAsString()).isEqualTo("tconstruct:tool");
    return node.getAsJsonObject("textures").get("head").getAsString();
  }

  @Test
  void useStateOverridesWithoutBrokenOverride_brokenModelStillDispatched() {
    // an addon tool model whose overrides do not cover broken: before the use state fix the broken condition was emitted, it must not vanish
    JsonObject model = itemModel(CHARGING);
    assertThat(model.get("type").getAsString()).isEqualTo("minecraft:condition");
    assertThat(model.get("property").getAsString()).isEqualTo("tconstruct:broken");
    assertThat(head(model.getAsJsonObject("on_true"))).isEqualTo("testmod:item/tool/charge_tool/head_broken");
    JsonObject range = model.getAsJsonObject("on_false");
    assertThat(range.get("type").getAsString()).isEqualTo("minecraft:range_dispatch");
    assertThat(range.get("property").getAsString()).isEqualTo("tconstruct:charging");
    assertThat(head(range.getAsJsonArray("entries").get(0).getAsJsonObject().getAsJsonObject("model"))).isEqualTo("testmod:item/tool/charge_tool/head_pulling");
    assertThat(head(range.getAsJsonObject("fallback"))).isEqualTo("testmod:item/tool/charge_tool/head");
  }

  @Test
  void brokenOverride_brokenDispatchedOnce() {
    JsonObject model = itemModel(CHARGING + "," + BROKEN);
    assertThat(model.get("type").getAsString()).isEqualTo("minecraft:condition");
    assertThat(model.get("property").getAsString()).isEqualTo("tconstruct:broken");
    assertThat(head(model.getAsJsonObject("on_true"))).isEqualTo("testmod:item/tool/charge_tool/head_broken");
    // the broken override is in the dispatch tree, so no second broken condition wraps it
    assertThat(model.getAsJsonObject("on_false").get("type").getAsString()).isEqualTo("minecraft:range_dispatch");
    assertThat(model.toString()).containsOnlyOnce("tconstruct:broken");
  }

  @Test
  void noOverrides_brokenCondition() {
    JsonObject model = itemModel("");
    assertThat(model).isEqualTo(JsonParser.parseString("""
      { "type": "minecraft:condition", "property": "tconstruct:broken",
        "on_true": { "type": "tconstruct:tool", "transform_model": "neoforge:item/default-tool",
                     "textures": { "head": "testmod:item/tool/charge_tool/head_broken" }, "parts": [ { "name": "head", "index": 0 } ] },
        "on_false": { "type": "tconstruct:tool", "transform_model": "neoforge:item/default-tool",
                      "textures": { "head": "testmod:item/tool/charge_tool/head" }, "parts": [ { "name": "head", "index": 0 } ] } }"""));
  }
}
