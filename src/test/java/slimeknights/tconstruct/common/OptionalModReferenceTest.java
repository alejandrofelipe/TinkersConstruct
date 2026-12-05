package slimeknights.tconstruct.common;

import org.jspecify.annotations.Nullable;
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
   * A mod Tinkers supports but does not require: JEI ({@code type="optional"} in neoforge.mods.toml), and the compat mods with no
   * dependency entry at all (Crafting Tweaks with Balm and kuma-api, JSON Things, Immersive Engineering).
   * @param marker       a class of the mod, on the test classpath whenever the build compiles against the mod
   * @param packages     packages of the mod (and the libraries it brings)
   * @param tinkersCode  Tinkers classes or packages that exist only for this mod
   */
  private record OptionalMod(String name, String marker, List<String> packages, List<String> tinkersCode) {
    /** The build excludes the mod (no dependency, plugin sources excluded) when its marker class is not on the classpath */
    boolean excluded() {
      return OptionalModReferenceTest.class.getClassLoader().getResource(marker + ".class") == null;
    }
  }
  /**
   * Every optional mod. A mod with no build for the current Minecraft version is excluded (Immersive Engineering since 1.21.4, JSON
   * Things since 26.3): its dependency is commented out in {@code build.gradle}, so its marker class disappears from
   * the classpath and {@link #excludedMods_leaveNoTrace()} checks that no Tinkers code for it is left behind.
   */
  private static final List<OptionalMod> OPTIONAL_MODS = List.of(
    new OptionalMod("JEI", "mezz/jei/api/IModPlugin", List.of("mezz/"), List.of("slimeknights/tconstruct/plugin/jei/")),
    new OptionalMod("Crafting Tweaks", "net/blay09/mods/craftingtweaks/CraftingTweaks", List.of("net/blay09/mods/"), List.of("slimeknights/tconstruct/plugin/craftingtweaks/")),
    new OptionalMod("JSON Things", "dev/gigaherz/jsonthings/JsonThings", List.of("dev/gigaherz/jsonthings/"),
                    List.of("slimeknights/tconstruct/plugin/jsonthings/", "slimeknights/tconstruct/gametest/JsonThingsGameTests")),
    new OptionalMod("Immersive Engineering", "blusunrize/immersiveengineering/ImmersiveEngineering", List.of("blusunrize/immersiveengineering/"),
                    List.of("slimeknights/tconstruct/plugin/ImmersiveEngineeringPlugin")));
  /** Packages of all optional mods */
  private static final List<String> OPTIONAL_PACKAGES = OPTIONAL_MODS.stream().flatMap(mod -> mod.packages().stream()).toList();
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


  /* Excluded mods (M9 plan R1 guard S14) */

  /**
   * Names the class uses from the given packages or classes (internal names, prefix match): types anywhere in the class, and string
   * constants naming them in internal or binary form ({@code Class.forName}, a service name). Any class of an excluded mod is reported,
   * whether or not it carries an always loaded annotation.
   */
  private static Set<String> traces(ClassReader reader, List<String> names) {
    Set<String> found = new TreeSet<>();
    Remapper remapper = new Remapper() {
      @Override
      public String map(String internalName) {
        if (names.stream().anyMatch(internalName::startsWith)) {
          found.add(internalName);
        }
        return internalName;
      }

      @Override
      public Object mapValue(Object value) {
        if (value instanceof String string) {
          for (String name : names) {
            if (string.contains(name) || string.contains(name.replace('/', '.'))) {
              found.add("\"" + string + "\"");
            }
          }
        }
        return super.mapValue(value);
      }
    };
    reader.accept(new ClassRemapper(new ClassWriter(0), remapper), 0);
    return found;
  }

  /** Names an excluded mod leaves behind: its own packages and the Tinkers code for it */
  private static List<String> traceNames(OptionalMod mod) {
    return Stream.concat(mod.packages().stream(), mod.tinkersCode().stream()).toList();
  }

  /** Builds a class whose only method loads the given string constant */
  private static ClassReader stringFixture(String constant) {
    ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, FIXTURE, null, "java/lang/Object", null);
    MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V", null, null);
    method.visitCode();
    method.visitLdcInsn(constant);
    method.visitInsn(Opcodes.POP);
    method.visitInsn(Opcodes.RETURN);
    method.visitMaxs(0, 0);
    method.visitEnd();
    writer.visitEnd();
    return new ClassReader(writer.toByteArray());
  }

  private static OptionalMod mod(String name) {
    return OPTIONAL_MODS.stream().filter(mod -> mod.name().equals(name)).findFirst().orElseThrow();
  }

  @Test
  void excludedMods_detection_reportsTypesAndStrings() {
    List<String> ie = traceNames(mod("Immersive Engineering"));
    assertThat(traces(fixture(false, "blusunrize/immersiveengineering/api/Lib"), ie)).as("traces of a class casting to an IE type")
      .containsExactly("blusunrize/immersiveengineering/api/Lib");
    assertThat(traces(stringFixture("blusunrize.immersiveengineering.common.register.IEItems"), ie)).as("traces of a class naming an IE class")
      .containsExactly("\"blusunrize.immersiveengineering.common.register.IEItems\"");
    assertThat(traces(stringFixture("slimeknights.tconstruct.plugin.ImmersiveEngineeringPlugin"), ie)).as("traces of a class naming the IE plugin")
      .containsExactly("\"slimeknights.tconstruct.plugin.ImmersiveEngineeringPlugin\"");
    assertThat(traces(fixture(false, "slimeknights/tconstruct/gametest/JsonThingsGameTests"), traceNames(mod("JSON Things"))))
      .as("traces of a class casting to the JSON Things gametests").containsExactly("slimeknights/tconstruct/gametest/JsonThingsGameTests");
    assertThat(traces(stringFixture("immersiveengineering"), ie)).as("traces of the bare mod id").isEmpty();
    assertThat(traces(fixture(false, "java/lang/String"), ie)).as("traces of a class using no optional mod").isEmpty();
  }

  @Test
  void excludedMods_classification() {
    // control for the marker classes: Immersive Engineering has no build since 1.21.4, JSON Things none since 26.3, JEI is always compiled
    // against. Re-adding an excluded mod's dependency must update this control together with its plugin sources.
    assertThat(mod("Immersive Engineering").excluded()).as("Immersive Engineering excluded").isTrue();
    assertThat(mod("JSON Things").excluded()).as("JSON Things excluded").isTrue();
    assertThat(mod("JEI").excluded()).as("JEI excluded").isFalse();
  }

  /**
   * A mod the build excludes leaves nothing behind: no compiled Tinkers code for it (a plugin still compiled against a jar of another
   * game version, or a plugin source that was not excluded) and no class naming it, by type or by string. A stale reference would only
   * fail when it runs, with the mod absent everywhere.
   */
  @Test
  void excludedMods_leaveNoTrace() throws IOException, URISyntaxException {
    Path root = mainClasses();
    List<OptionalMod> excluded = OPTIONAL_MODS.stream().filter(OptionalMod::excluded).toList();
    assertThat(excluded).as("excluded mods").isNotEmpty();
    List<String> failures = new ArrayList<>();
    int checked = 0;
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
        ClassReader reader = new ClassReader(Files.readAllBytes(file));
        checked++;
        for (OptionalMod mod : excluded) {
          if (mod.tinkersCode().stream().anyMatch(reader.getClassName()::startsWith)) {
            failures.add(root.relativize(file) + ": compiled code for the excluded " + mod.name());
          }
          for (String trace : traces(reader, traceNames(mod))) {
            failures.add(root.relativize(file) + ": names " + trace + " of the excluded " + mod.name());
          }
        }
      }
    }
    assertThat(checked).as("main classes scanned").isGreaterThan(1000);
    assertThat(failures).as("traces of excluded mods").isEmpty();
  }
}
