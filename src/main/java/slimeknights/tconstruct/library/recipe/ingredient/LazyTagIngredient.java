package slimeknights.tconstruct.library.recipe.ingredient;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

import org.jspecify.annotations.Nullable;
import java.util.List;

/**
 * Helper producing a vanilla {@link Ingredient} backed by an item tag that resolves lazily.
 *
 * <p>1.21.4 removed the lazy {@code Ingredient.of(TagKey)} overload; the remaining
 * {@code Ingredient.of(HolderSet)} needs a resolved {@link HolderSet}. Resolving
 * {@code BuiltInRegistries.ITEM.getOrThrow(tag)} eagerly throws "Tags not bound" when it runs in a static field or any
 * registration/datagen context (the static registry binds tags only when a world or datapack loads).
 *
 * <p>This {@link HolderSet} is a {@link HolderSet.Named} of the tag (so the ingredient serializes as {@code "#tag"}, exactly
 * like the old behavior; since 26.3 {@code HolderSetCodec} writes a tag only for a {@code Named} set and writes the element
 * list of any other set) and defers its contents to the real tag holder set, resolved on first use. Membership
 * ({@link #contains(Holder)}) goes through {@link Holder#is(TagKey)}, which needs no resolution. The result: no crash at
 * class-load, identical {@code #tag} datagen output, correct runtime matching.
 */
public final class LazyTagIngredient extends HolderSet.Named<Item> {
  private HolderSet.@Nullable Named<Item> resolved;

  private LazyTagIngredient(TagKey<Item> tag) {
    super(BuiltInRegistries.ITEM, tag);
  }

  /** Creates a vanilla ingredient matching the items in the given tag, resolving the tag lazily */
  public static Ingredient of(TagKey<Item> tag) {
    return Ingredient.of(new LazyTagIngredient(tag));
  }

  /** Resolves the backing tag holder set; only call once tags have bound (runtime), never at load/datagen */
  private HolderSet.Named<Item> resolve() {
    HolderSet.Named<Item> set = this.resolved;
    if (set == null) {
      set = BuiltInRegistries.ITEM.getOrThrow(key());
      this.resolved = set;
    }
    return set;
  }

  @Override
  public List<Holder<Item>> contents() {
    // stream, size, get, iterator and random element of the list backed set all read the contents
    return resolve().contents();
  }

  @Override
  public boolean canSerializeIn(HolderOwner<Item> owner) {
    // item tags are always valid in the item registry context used by recipe serialization
    return true;
  }

  @Override
  public boolean isBound() {
    try {
      return resolve().isBound();
    } catch (RuntimeException e) {
      return false;
    }
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof LazyTagIngredient lazy && key().equals(lazy.key());
  }

  @Override
  public int hashCode() {
    return key().hashCode();
  }

  @Override
  public String toString() {
    return "LazyTagIngredient(" + key().location() + ")";
  }
}
