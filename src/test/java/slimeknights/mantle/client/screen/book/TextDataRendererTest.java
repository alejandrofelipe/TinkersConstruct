package slimeknights.mantle.client.screen.book;

import net.minecraft.ChatFormatting;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Book text colors by name: parity with the {@code ChatFormatting#getByName} that MC 26.2 removed */
class TextDataRendererTest {
  @Test
  void formattingByName_ignoresCaseAndNonLetters() {
    assertThat(TextDataRenderer.formattingByName("dark_blue")).isEqualTo(ChatFormatting.DARK_BLUE);
    assertThat(TextDataRenderer.formattingByName("DarkBlue")).isEqualTo(ChatFormatting.DARK_BLUE);
    assertThat(TextDataRenderer.formattingByName("darkblue")).isEqualTo(ChatFormatting.DARK_BLUE);
    assertThat(TextDataRenderer.formattingByName("GOLD")).isEqualTo(ChatFormatting.GOLD);
  }

  @Test
  void formattingByName_findsFormatsToo() {
    assertThat(TextDataRenderer.formattingByName("bold")).isEqualTo(ChatFormatting.BOLD);
    assertThat(TextDataRenderer.formattingByName("reset")).isEqualTo(ChatFormatting.RESET);
  }

  @Test
  void formattingByName_unknownOrNull() {
    assertThat(TextDataRenderer.formattingByName("not_a_color")).isNull();
    assertThat(TextDataRenderer.formattingByName(null)).isNull();
  }

  /** The linear scan the static map replaced (cleans every formatting name on every call) */
  private static @Nullable ChatFormatting linearScan(String name) {
    String clean = TextDataRenderer.cleanFormattingName(name);
    for (ChatFormatting formatting : ChatFormatting.values()) {
      if (TextDataRenderer.cleanFormattingName(formatting.name()).equals(clean)) {
        return formatting;
      }
    }
    return null;
  }

  @Test
  void formattingByName_matchesTheLinearScan() {
    List<String> names = new ArrayList<>(List.of("", "_", "§1", "dark-blue!", "dark blue", "dark_blue2", "DARK__BLUE", "light_purple ", "obfuscate",
                                                 "boldd", "re set", "gray", "grey", "darkgrey", "red", "minecraft:red", "123"));
    for (ChatFormatting formatting : ChatFormatting.values()) {
      String name = formatting.name();
      names.add(name);
      names.add(name.toLowerCase(Locale.ROOT));
      names.add(name.replace("_", ""));
      names.add(name.replace("_", " ") + "1");
      names.add(formatting.toString().substring(1));
      names.add(formatting.toString());
      names.add(name.substring(1));
    }
    for (String name : names) {
      assertThat(TextDataRenderer.formattingByName(name)).as(name).isEqualTo(linearScan(name));
    }
    // every formatting is reachable by its own name
    for (ChatFormatting formatting : ChatFormatting.values()) {
      assertThat(TextDataRenderer.formattingByName(formatting.name())).isEqualTo(formatting);
    }
  }
}
