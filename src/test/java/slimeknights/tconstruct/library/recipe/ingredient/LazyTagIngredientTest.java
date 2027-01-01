package slimeknights.tconstruct.library.recipe.ingredient;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.test.BaseMcTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A lazy tag ingredient must serialize as {@code "#tag"} without resolving the tag. 26.3's {@code HolderSetCodec} writes a tag only for a
 * {@code HolderSet.Named}; any other holder set is written as its element list, which resolves the tag and fails with "Missing tag" in a
 * data run (where no tag is bound).
 */
class LazyTagIngredientTest extends BaseMcTest {
  @Test
  void encodesAsTagWithoutResolving() {
    // a tag nobody binds: resolving it throws
    TagKey<Item> tag = TagKey.create(Registries.ITEM, TConstruct.getResource("test/never_bound"));
    RegistryOps<JsonElement> ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY).createSerializationContext(JsonOps.INSTANCE);
    JsonElement json = Ingredient.CODEC.encodeStart(ops, LazyTagIngredient.of(tag)).getOrThrow();
    assertThat(json).isEqualTo(new JsonPrimitive("#tconstruct:test/never_bound"));
  }
}
