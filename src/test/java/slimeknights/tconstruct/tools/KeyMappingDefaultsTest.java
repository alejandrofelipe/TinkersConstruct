package slimeknights.tconstruct.tools;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.test.BaseMcTest;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the default key of every Tinkers key mapping to its {@link InputConstants} name (M9 plan R1 guard S7). MC 26.3 moves input
 * to SDL and remaps the {@code InputConstants} values, so a default built from a raw key code, or a name that no longer resolves,
 * would silently bind another key (or none) while everything compiles. The names ({@code key.keyboard.z}) are what
 * {@code options.txt} stores, so they must not change across the port.
 */
class KeyMappingDefaultsTest extends BaseMcTest {
  /** Field ({@code owner#name}) holding each key mapping -> its translation key and the expected default key name */
  private static final Map<String, String[]> EXPECTED = Map.of(
    "slimeknights.tconstruct.tools.ToolClientEvents#HELMET_INTERACT", new String[] { "key.tconstruct.helmet_interact", "key.keyboard.z" },
    "slimeknights.tconstruct.tools.ToolClientEvents#LEGGINGS_INTERACT", new String[] { "key.tconstruct.leggings_interact", "key.keyboard.i" });
  private static final String KEY_MAPPING = "L" + KeyMapping.class.getName().replace('.', '/') + ";";

  /** Every static {@link KeyMapping} field declared in the main classes, as {@code owner#name} */
  private static TreeSet<String> keyMappingFields() throws IOException, URISyntaxException {
    Path root = Path.of(TConstruct.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    TreeSet<String> found = new TreeSet<>();
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
        ClassReader reader = new ClassReader(Files.readAllBytes(file));
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
          @Override
          public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            if ((access & Opcodes.ACC_STATIC) != 0 && KEY_MAPPING.equals(descriptor)) {
              found.add(reader.getClassName().replace('/', '.') + "#" + name);
            }
            return null;
          }
        }, ClassReader.SKIP_CODE);
      }
    }
    return found;
  }

  @Test
  void everyKeyMappingIsPinned() throws IOException, URISyntaxException {
    assertThat(keyMappingFields()).as("static KeyMapping fields in the main classes").containsExactlyInAnyOrderElementsOf(EXPECTED.keySet());
  }

  @Test
  void defaultKeys_matchTheirNames() throws ReflectiveOperationException {
    Map<String, String> actual = new TreeMap<>();
    Map<String, String> expected = new TreeMap<>();
    for (Map.Entry<String, String[]> entry : EXPECTED.entrySet()) {
      String[] parts = entry.getKey().split("#");
      Field field = Class.forName(parts[0]).getDeclaredField(parts[1]);
      assertThat(Modifier.isStatic(field.getModifiers())).as(entry.getKey() + " is static").isTrue();
      field.setAccessible(true);
      KeyMapping mapping = (KeyMapping) field.get(null);
      InputConstants.Key key = mapping.getDefaultKey();
      actual.put(entry.getKey(), mapping.getName() + " = " + key.getType() + " " + key.getName());
      expected.put(entry.getKey(), entry.getValue()[0] + " = " + InputConstants.Type.KEYBOARD + " " + entry.getValue()[1]);
      // the name must resolve to a real key, and resolve back to the same key
      assertThat(key).as(entry.getKey() + " default key").isNotEqualTo(InputConstants.UNKNOWN);
      assertThat(InputConstants.getKey(entry.getValue()[1])).as("key named " + entry.getValue()[1]).isEqualTo(key);
    }
    assertThat(actual).isEqualTo(expected);
  }
}
