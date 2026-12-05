package slimeknights.mantle.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.junit.jupiter.api.Test;
import slimeknights.mantle.data.loadable.RegistryJsonOps;
import slimeknights.mantle.loot.LootTableInjection.LootPoolInjection;
import slimeknights.mantle.util.typed.TypedMap;
import slimeknights.tconstruct.test.BaseMcTest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** M9 Phase 1 review finding F1a-1: Mantle's loot formats reject the 26.2 {@code conditions} / {@code functions} keys instead of ignoring them */
class LegacyLootKeysTest extends BaseMcTest {
  /** Stand-in for a loot modifier codec: optional fields only, so unknown keys pass unless rejected */
  private static final MapCodec<Optional<String>> OPTIONAL_ONLY = RecordCodecBuilder.mapCodec(inst -> inst.group(
    Codec.STRING.optionalFieldOf("condition").forGetter(o -> o)).apply(inst, o -> o));

  private static JsonElement json(String json) {
    return JsonParser.parseString(json);
  }

  private static <A> DataResult<A> decode(Codec<A> codec, String json) {
    return codec.parse(JsonOps.INSTANCE, json(json));
  }

  @Test
  void rejecting_controlWithoutLegacyKeys_parses() {
    assertThat(decode(LegacyLootKeys.rejecting(OPTIONAL_ONLY).codec(), "{\"condition\": \"a\"}").result()).contains(Optional.of("a"));
    // control: without the wrapper the old key is silently ignored
    assertThat(decode(OPTIONAL_ONLY.codec(), "{\"conditions\": [\"a\"]}").result()).contains(Optional.empty());
  }

  @Test
  void rejecting_legacyConditions_errorNamesNewKey() {
    DataResult<Optional<String>> result = decode(LegacyLootKeys.rejecting(OPTIONAL_ONLY).codec(), "{\"conditions\": [\"a\"]}");
    assertThat(result.error()).hasValueSatisfying(error -> assertThat(error.message()).contains("'conditions'").contains("'condition'"));
  }

  @Test
  void rejecting_legacyFunctions_errorNamesNewKey() {
    DataResult<Optional<String>> result = decode(LegacyLootKeys.rejecting(OPTIONAL_ONLY).codec(), "{\"functions\": []}");
    assertThat(result.error()).hasValueSatisfying(error -> assertThat(error.message()).contains("'functions'").contains("'modifier'"));
  }

  @Test
  void rejectingEntry_nestedChild_rejected() {
    Codec<Optional<String>> entry = LegacyLootKeys.rejectingEntry(OPTIONAL_ONLY.codec());
    assertThat(decode(entry, "{\"children\": [{\"condition\": \"a\"}, {\"children\": [{}]}]}").result()).isPresent();
    DataResult<Optional<String>> result = decode(entry, "{\"children\": [{}, {\"children\": [{\"functions\": []}]}]}");
    assertThat(result.error()).hasValueSatisfying(error -> assertThat(error.message()).startsWith("children: children: 'functions'"));
  }

  /** The real formats: a modifier and an injection written for 26.2 fail to load instead of dropping their conditions */
  @Test
  void mantleLootFormats_legacyJson_rejected() {
    DynamicOps<JsonElement> ops = RegistryJsonOps.get(TypedMap.EMPTY);
    String entry = "{\"type\": \"minecraft:item\", \"name\": \"minecraft:stick\"}";
    String legacyEntry = "{\"type\": \"minecraft:item\", \"name\": \"minecraft:stick\", \"functions\": [{\"function\": \"minecraft:set_count\", \"count\": 2}]}";
    String legacyConditions = "\"conditions\": [{\"condition\": \"minecraft:random_chance\", \"chance\": 0.5}]";

    // control: the 26.3 form loads
    assertThat(AddEntryLootModifier.CODEC.codec().parse(ops, json("{\"post_conditions\": [], \"entry\": " + entry + "}")).result()).isPresent();
    assertThat(AddEntryLootModifier.CODEC.codec().parse(ops, json("{" + legacyConditions + ", \"post_conditions\": [], \"entry\": " + entry + "}")).error()).isPresent();
    assertThat(AddEntryLootModifier.CODEC.codec().parse(ops, json("{\"post_conditions\": [], \"entry\": " + legacyEntry + "}")).error()).isPresent();
    assertThat(ReplaceItemLootModifier.CODEC.codec().parse(ops, json("{\"original\": \"minecraft:stick\", \"replacement\": \"minecraft:stone\", \"functions\": []}")).error()).isPresent();
    assertThat(ReplaceItemLootModifier.CODEC.codec().parse(ops, json("{\"original\": \"minecraft:stick\", \"replacement\": \"minecraft:stone\"}")).result()).isPresent();

    // the injection format is a Mantle loadable
    assertThat(LootPoolInjection.LOADABLE.deserialize(json("{\"name\": \"main\", \"entries\": [" + entry + "]}").getAsJsonObject()).entries()).hasSize(1);
    assertThatThrownBy(() -> LootPoolInjection.LOADABLE.deserialize(json("{\"name\": \"main\", \"entries\": [" + legacyEntry + "]}").getAsJsonObject()))
      .hasMessageContaining("'functions'");
  }
}
