package slimeknights.tconstruct.common;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import slimeknights.tconstruct.TConstruct;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Classes FML loads on every client or server, whatever mods are installed, must not reference classes of optional mods. FML's
 * {@code AutomaticEventSubscriber} initializes each {@code @EventBusSubscriber} class with {@code Class.forName}, and the bytecode verifier
 * loads the types a method body passes around (a JEI ingredient type handed to a JEI method was enough), then {@code EventBus#register}
 * resolves every parameter and return type through {@code getDeclaredMethods}, synthetic lambdas included. A missing optional mod then
 * fails mod construction with a {@code NoClassDefFoundError}. Code for an optional mod belongs in a separate (nested) class, which only
 * loads when it runs.
 */
class OptionalModReferenceTest {
  /** Annotations of classes FML loads unconditionally */
  private static final Set<String> ALWAYS_LOADED = Set.of("Lnet/neoforged/fml/common/EventBusSubscriber;", "Lnet/neoforged/fml/common/Mod;");
  /**
   * Packages of the mods Tinkers compiles against but does not require: JEI ({@code type="optional"} in neoforge.mods.toml), and the
   * compat mods with no dependency entry at all (Crafting Tweaks with Balm, JSON Things, Immersive Engineering)
   */
  private static final List<String> OPTIONAL_PACKAGES = List.of("mezz/", "net/blay09/mods/", "dev/gigaherz/jsonthings/", "blusunrize/");

  /** Root of the compiled main classes */
  private static Path mainClasses() throws URISyntaxException {
    Path root = Path.of(TConstruct.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    assertThat(root).as("main classes location").isDirectory();
    return root;
  }

  /** Reads the class, returning the optional mod classes it references when it carries one of the always loaded annotations, else null */
  private static Set<String> optionalReferences(InputStream input) throws IOException {
    ClassReader reader = new ClassReader(input);
    boolean[] alwaysLoaded = { false };
    reader.accept(new ClassVisitor(Opcodes.ASM9) {
      @Override
      public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
        if (ALWAYS_LOADED.contains(descriptor)) {
          alwaysLoaded[0] = true;
        }
        return null;
      }
    }, ClassReader.SKIP_CODE);
    if (!alwaysLoaded[0]) {
      return null;
    }
    Set<String> found = new TreeSet<>();
    // the remapper sees every type the class names: descriptors, signatures, instructions, constants, lambdas; it only visits method
    // bodies when the delegate returns method visitors, hence the class writer
    reader.accept(new ClassRemapper(new ClassWriter(0), new Remapper() {
      @Override
      public String map(String internalName) {
        for (String prefix : OPTIONAL_PACKAGES) {
          if (internalName.startsWith(prefix)) {
            found.add(internalName);
          }
        }
        return internalName;
      }
    }), 0);
    return found;
  }

  @Test
  void alwaysLoadedClasses_referenceNoOptionalMod() throws IOException, URISyntaxException {
    Path root = mainClasses();
    int checked = 0;
    List<String> failures = new ArrayList<>();
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
        Set<String> references;
        try (InputStream input = Files.newInputStream(file)) {
          references = optionalReferences(input);
        }
        if (references != null) {
          checked++;
          if (!references.isEmpty()) {
            failures.add(root.relativize(file) + " -> " + references);
          }
        }
      }
    }
    // control: the scan found the subscriber classes at all (TConstruct is @Mod, the uitest scenarios are a client subscriber)
    assertThat(checked).as("always loaded classes found").isGreaterThan(10);
    assertThat(failures).as("always loaded classes referencing optional mods").isEmpty();
  }
}
