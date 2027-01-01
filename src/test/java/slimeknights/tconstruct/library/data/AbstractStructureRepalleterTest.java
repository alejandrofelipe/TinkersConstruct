package slimeknights.tconstruct.library.data;

import net.minecraft.SharedConstants;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.test.BaseMcTest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 26.3 reads structure palette blocks only as {@code "id"} / {@code "properties"}; structures saved before it use {@code "Name"} /
 * {@code "Properties"} and are upgraded by the data fixer when the game loads them. The repalleter must replace blocks in both forms, and a
 * reprocessed structure (loaded through {@code StructureTemplate} and saved with the current data version) must be upgraded first, or every
 * block of it becomes air.
 */
class AbstractStructureRepalleterTest extends BaseMcTest {
  /** 26.2 data version: palette blocks as "Name" */
  private static final int LEGACY_DATA_VERSION = 4903;

  @TempDir
  Path output;

  /** A 1x1x1 structure of one dirt block, the block written under the given key */
  private static CompoundTag dirtStructure(String idKey, int dataVersion) {
    CompoundTag structure = new CompoundTag();
    structure.putInt("DataVersion", dataVersion);
    ListTag size = new ListTag();
    size.add(IntTag.valueOf(1));
    size.add(IntTag.valueOf(1));
    size.add(IntTag.valueOf(1));
    structure.put("size", size);
    ListTag palette = new ListTag();
    CompoundTag dirt = new CompoundTag();
    dirt.putString(idKey, "minecraft:dirt");
    palette.add(dirt);
    structure.put("palette", palette);
    ListTag blocks = new ListTag();
    CompoundTag block = new CompoundTag();
    ListTag pos = new ListTag();
    pos.add(IntTag.valueOf(0));
    pos.add(IntTag.valueOf(0));
    pos.add(IntTag.valueOf(0));
    block.put("pos", pos);
    block.putInt("state", 0);
    blocks.add(block);
    structure.put("blocks", blocks);
    structure.put("entities", new ListTag());
    return structure;
  }

  private static byte[] compress(CompoundTag tag) throws IOException {
    ByteArrayOutputStream stream = new ByteArrayOutputStream();
    NbtIo.writeCompressed(tag, stream);
    return stream.toByteArray();
  }

  /** Resource manager answering only {@code getResource} from the given files */
  private static ResourceManager resources(Map<Identifier, byte[]> files) {
    return (ResourceManager) Proxy.newProxyInstance(ResourceManager.class.getClassLoader(), new Class<?>[] {ResourceManager.class}, (proxy, method, args) -> {
      if (method.getName().equals("getResource")) {
        byte[] bytes = files.get((Identifier) args[0]);
        return bytes == null ? Optional.empty() : Optional.of(new Resource(null, () -> new ByteArrayInputStream(bytes)));
      }
      throw new UnsupportedOperationException(method.getName());
    });
  }

  @Test
  void repalettesLegacyAndCurrentBlockKeys() throws IOException {
    Map<Identifier, byte[]> files = Map.of(
      TConstruct.getResource("structure/test/legacy.nbt"), compress(dirtStructure("Name", LEGACY_DATA_VERSION)),
      TConstruct.getResource("structure/test/current.nbt"), compress(dirtStructure("id", SharedConstants.getCurrentVersion().dataVersion().version())));
    AbstractStructureRepalleter repalleter = new AbstractStructureRepalleter(new PackOutput(output), resources(files), TConstruct.MOD_ID) {
      @Override
      public void addStructures() {
        repalette(TConstruct.getResource("test/legacy"), "test/legacy_reprocessed", true, replacement().addMapping(Blocks.DIRT, Blocks.STONE));
        repalette(TConstruct.getResource("test/current"), "test/current_copied", false, replacement().addMapping(Blocks.DIRT, Blocks.STONE));
      }

      @Override
      public String getName() {
        return "test repalleter";
      }
    };
    Map<String, CompoundTag> written = new ConcurrentHashMap<>(); // the files are saved on worker threads
    CachedOutput cache = (path, bytes, hash) -> written.put(path.getFileName().toString(), NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtAccounter.unlimitedHeap()));
    repalleter.run(cache).join();

    assertThat(written).containsOnlyKeys("legacy_reprocessed.nbt", "current_copied.nbt");
    // reprocessed: upgraded to the current format before the template load, so the block survives as stone
    CompoundTag reprocessed = written.get("legacy_reprocessed.nbt").getListOrEmpty("palette").getCompoundOrEmpty(0);
    assertThat(reprocessed.getStringOr("id", "<none>")).as("reprocessed legacy palette block").isEqualTo("minecraft:stone");
    // copied: the 26.3 key is replaced too
    CompoundTag copied = written.get("current_copied.nbt").getListOrEmpty("palette").getCompoundOrEmpty(0);
    assertThat(copied.getStringOr("id", "<none>")).as("copied current palette block").isEqualTo("minecraft:stone");
  }
}
