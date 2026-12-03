package slimeknights.tconstruct.library.client.model;

import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import slimeknights.tconstruct.library.client.model.FluidContainerModel.Baked;
import slimeknights.tconstruct.test.BaseMcTest;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Covers the per fluid model cache of {@link FluidContainerModel.Baked}. {@link FluidStack} does not override equals/hashCode, so a cache
 * keyed by plain stacks never hit: every frame baked the model again and added an entry, growing the map while a fluid container rendered.
 * Baking needs the client texture atlas, so each lookup here is one the cache must answer: the entry is put in first, and a lookup that
 * misses tries to bake, which fails the test.
 */
class FluidContainerModelCacheTest extends BaseMcTest {
  private static Baked baked() {
    return new Baked(ItemTransforms.NO_TRANSFORMS, null, null, null, FluidStack.EMPTY, false);
  }

  @SuppressWarnings("unchecked")
  private static Map<FluidStack, BakedModel> cache(Baked baked) throws ReflectiveOperationException {
    Field field = Baked.class.getDeclaredField("cache");
    field.setAccessible(true);
    return (Map<FluidStack, BakedModel>) field.get(baked);
  }

  /** Calls the private cache lookup, failing the test if it misses (a miss bakes, which cannot work without the client atlas) */
  private static BakedModel lookup(Baked baked, FluidStack fluid) throws ReflectiveOperationException {
    Method method = Baked.class.getDeclaredMethod("getCachedModel", FluidStack.class);
    method.setAccessible(true);
    try {
      return (BakedModel) method.invoke(baked, fluid);
    } catch (InvocationTargetException e) {
      return fail("the cache missed " + fluid.getFluid() + " x" + fluid.getAmount() + " and tried to bake it (" + e.getCause() + "), map size " + cache(baked).size(), e.getCause());
    }
  }

  @Test
  void equalFluidsOfAnyAmount_hitOneEntry() throws ReflectiveOperationException {
    Baked baked = baked();
    Map<FluidStack, BakedModel> cache = cache(baked);
    BakedModel water = Mockito.mock(BakedModel.class);
    cache.put(new FluidStack(Fluids.WATER, 1000), water);

    // new stack instances every call, as the renderer reads them from the item each frame
    for (int amount : new int[] { 250, 1000, 1000, 4000 }) {
      assertThat(lookup(baked, new FluidStack(Fluids.WATER, amount))).isSameAs(water);
    }
    assertThat(cache).hasSize(1);
  }

  @Test
  void emptyFluid_hitsWithoutMutatingTheSharedEmptyStack() throws ReflectiveOperationException {
    Baked baked = baked();
    BakedModel empty = Mockito.mock(BakedModel.class);
    cache(baked).put(FluidStack.EMPTY, empty);

    int before = rawAmount(FluidStack.EMPTY);
    assertThat(lookup(baked, FluidStack.EMPTY)).isSameAs(empty);
    // getAmount() reports 0 for any empty stack, so read the field the old copy() + setAmount wrote
    assertThat(rawAmount(FluidStack.EMPTY)).as("amount field of the shared FluidStack.EMPTY").isEqualTo(before);
  }

  private static int rawAmount(FluidStack stack) throws ReflectiveOperationException {
    Field field = FluidStack.class.getDeclaredField("amount");
    field.setAccessible(true);
    return field.getInt(stack);
  }
}
