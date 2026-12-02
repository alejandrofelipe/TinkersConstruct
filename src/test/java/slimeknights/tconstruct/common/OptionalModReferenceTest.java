package slimeknights.tconstruct.common;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import slimeknights.tconstruct.TConstruct;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Classes annotated {@code @Mod} or {@code @EventBusSubscriber} must not reference classes of optional mods, nor classes extending or
 * implementing one (loading such a class loads its supertypes). FML loads the annotated classes on every client or server, whatever
 * mods are installed: {@code AutomaticEventSubscriber} initializes each {@code @EventBusSubscriber} class with {@code Class.forName},
 * and the bytecode verifier loads the types a method body passes around (a JEI ingredient type handed to a JEI method was enough), then
 * {@code EventBus#register} resolves every parameter and return type through {@code getDeclaredMethods}, synthetic lambdas included.
 * A missing optional mod then fails mod construction with a {@code NoClassDefFoundError}. Code for an optional mod belongs in a
 * separate (nested) class, which only loads when it runs.
 * <p>
 * Only the annotated classes themselves are scanned. Classes they load in turn (from the {@code @Mod} constructor, a subscriber's static
 * initializer or an event handler) are not covered, except for the supertypes of the classes they name.
 */
class OptionalModReferenceTest {
  /** Annotations of classes FML loads unconditionally */
  private static final Set<String> ALWAYS_LOADED = Set.of("Lnet/neoforged/fml/common/EventBusSubscriber;", "Lnet/neoforged/fml/common/Mod;");
  /**
   * Packages of the mods Tinkers compiles against but does not require: JEI ({@code type="optional"} in neoforge.mods.toml), and the
   * compat mod with no dependency entry at all (Crafting Tweaks with Balm and kuma-api). JSON Things is not compiled on this line (its plugin
   * package is excluded and its dependency commented out in {@code build.gradle}); its package stays listed so the check covers the plugin
   * if it comes back.
   */
  private static final List<String> OPTIONAL_PACKAGES = List.of("mezz/", "net/blay09/mods/", "dev/gigaherz/jsonthings/");
  /** Internal name of the generated fixture class */
  private static final String FIXTURE = "slimeknights/tconstruct/common/OptionalModReferenceFixture";
  /** Optional mod supertype found for each class looked up, empty when there is none */
  private static final Map<String, Optional<String>> OPTIONAL_SUPERTYPES = new HashMap<>();

  /** Checks if the class belongs to an optional mod */
  private static boolean isOptional(String internalName) {
    return OPTIONAL_PACKAGES.stream().anyMatch(internalName::startsWith);
  }

  /** The optional mod class the class is, extends or implements (directly or through its supertypes), or null */
  @Nullable
  private static String optionalSupertype(String internalName) {
    if (isOptional(internalName)) {
      return internalName;
    }
    if (internalName.startsWith("java/")) {
      return null;
    }
    Optional<String> cached = OPTIONAL_SUPERTYPES.get(internalName);
    if (cached != null) {
      return cached.orElse(null);
    }
    String found = null;
    try (InputStream input = OptionalModReferenceTest.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
      // a class missing from the test classpath cannot be checked; the main classes and their libraries are all on it
      if (input != null) {
        ClassReader reader = new ClassReader(input);
        List<String> supertypes = new ArrayList<>(List.of(reader.getInterfaces()));
        if (reader.getSuperName() != null) {
          supertypes.add(reader.getSuperName());
        }
        for (String supertype : supertypes) {
          found = optionalSupertype(supertype);
          if (found != null) {
            break;
          }
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    OPTIONAL_SUPERTYPES.put(internalName, Optional.ofNullable(found));
    return found;
  }

  /** Root of the compiled main classes */
  private static Path mainClasses() throws URISyntaxException {
    Path root = Path.of(TConstruct.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    assertThat(root).as("main classes location").isDirectory();
    return root;
  }

  /**
   * Reads the class, returning its references to optional mod classes as {@code member -> class} when it carries one of the always loaded
   * annotations, else null
   */
  private static Set<String> optionalReferences(ClassReader reader) {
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
    String[] member = { "<class>" };
    // the remapper sees every type the class names: descriptors, signatures, instructions, constants, lambdas; it only visits method
    // bodies when the delegate returns method visitors, hence the class writer
    Remapper remapper = new Remapper() {
      @Override
      public String map(String internalName) {
        String optional = optionalSupertype(internalName);
        if (optional != null) {
          found.add(member[0] + " -> " + internalName + (optional.equals(internalName) ? "" : " (a " + optional + ")"));
        }
        return internalName;
      }
    };
    reader.accept(new ClassRemapper(Opcodes.ASM9, new ClassWriter(0), remapper) {
      // the nest and inner class attributes list nested classes without loading them: a nested class for an optional mod is the fix
      @Override
      public void visitInnerClass(String name, String outerName, String innerName, int access) {}

      @Override
      public void visitNestMember(String nestMember) {}

      @Override
      public void visitNestHost(String nestHost) {}

      @Override
      public void visitOuterClass(String owner, String name, String descriptor) {}

      @Override
      public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        member[0] = name;
        return super.visitField(access, name, descriptor, signature, value);
      }

      @Override
      public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        member[0] = name + descriptor;
        return super.visitMethod(access, name, descriptor, signature, exceptions);
      }
    }, 0);
    return found;
  }

  /** Builds a class whose only method casts null to the given type, so the type appears in the method body alone */
  private static ClassReader fixture(boolean annotated, String bodyType) {
    ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, FIXTURE, null, "java/lang/Object", null);
    if (annotated) {
      writer.visitAnnotation("Lnet/neoforged/fml/common/EventBusSubscriber;", true).visitEnd();
    }
    MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V", null, null);
    method.visitCode();
    method.visitInsn(Opcodes.ACONST_NULL);
    method.visitTypeInsn(Opcodes.CHECKCAST, bodyType);
    method.visitInsn(Opcodes.POP);
    method.visitInsn(Opcodes.RETURN);
    method.visitMaxs(0, 0);
    method.visitEnd();
    writer.visitEnd();
    return new ClassReader(writer.toByteArray());
  }

  @Test
  void detection_reportsOptionalTypeUsedOnlyInMethodBody() {
    assertThat(optionalReferences(fixture(true, "mezz/jei/api/runtime/IJeiRuntime")))
      .as("references of a subscriber casting to a JEI type")
      .containsExactly("run()V -> mezz/jei/api/runtime/IJeiRuntime");
    assertThat(optionalReferences(fixture(true, "java/lang/String"))).as("references of a subscriber using no optional mod").isEmpty();
  }

  @Test
  void detection_reportsClassImplementingOptionalType() {
    assertThat(optionalReferences(fixture(true, "slimeknights/tconstruct/plugin/jei/JEIPlugin")))
      .as("references of a subscriber casting to the Tinkers JEI plugin")
      .containsExactly("run()V -> slimeknights/tconstruct/plugin/jei/JEIPlugin (a mezz/jei/api/IModPlugin)");
  }

  @Test
  void detection_skipsClassesWithoutAlwaysLoadedAnnotation() {
    assertThat(optionalReferences(fixture(false, "mezz/jei/api/runtime/IJeiRuntime"))).as("result for a class FML does not load").isNull();
  }

  @Test
  void alwaysLoadedClasses_referenceNoOptionalMod() throws IOException, URISyntaxException {
    Path root = mainClasses();
    int checked = 0;
    List<String> failures = new ArrayList<>();
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
        Set<String> references = optionalReferences(new ClassReader(Files.readAllBytes(file)));
        if (references != null) {
          checked++;
          for (String reference : references) {
            failures.add(root.relativize(file) + ": " + reference);
          }
        }
      }
    }
    // control: the scan found the subscriber classes at all (TConstruct is @Mod, the uitest scenarios are a client subscriber)
    assertThat(checked).as("always loaded classes found").isGreaterThan(10);
    assertThat(failures).as("always loaded classes referencing optional mods").isEmpty();
  }
}
