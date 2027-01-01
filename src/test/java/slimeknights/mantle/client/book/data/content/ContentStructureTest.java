package slimeknights.mantle.client.book.data.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.Test;
import slimeknights.mantle.Mantle;
import slimeknights.tconstruct.test.BaseMcTest;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Book structures are saved by older versions, with palette blocks as "Name"; 26.3 reads only "id", so without an upgrade every block is air.
 * Mantle's test book structure has vanilla blocks only: no mod blocks are registered here, the uitest {@code book_structure} covers the smeltery.
 */
class ContentStructureTest extends BaseMcTest {
  @Test
  void legacyStructureKeepsItsBlocks() throws IOException {
    CompoundTag tag;
    try (InputStream stream = Objects.requireNonNull(Mantle.class.getResourceAsStream("/assets/mantle/books/test/structure.nbt"))) {
      tag = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
    }
    assertThat(tag.toString()).contains("Name:").doesNotContain("id:");
    assertThat(ContentStructure.loadTemplate(new StructureTemplate(), tag))
      .extracting(info -> BuiltInRegistries.BLOCK.getKey(info.state().getBlock()).toString())
      .contains("minecraft:stone", "minecraft:budding_amethyst", "minecraft:diamond_block");
  }
}
