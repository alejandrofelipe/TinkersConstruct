package slimeknights.tconstruct.fluids.fluids;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import slimeknights.mantle.fluid.texture.ClientTextureFluidType;
import slimeknights.mantle.recipe.helper.FluidOutput;
import slimeknights.tconstruct.fluids.TinkerFluids;

import org.jspecify.annotations.Nullable;
import java.util.function.Consumer;

public class PotionFluidType extends FluidType {
  public PotionFluidType(Properties properties) {
    super(properties);
  }

  /** Gets the potion contents stored on the given fluid stack */
  public static PotionContents getContents(FluidStack stack) {
    return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
  }

  /** Checks if the contents represent an empty (water/none) potion */
  private static boolean isEmptyContents(PotionContents contents) {
    return contents.potion().isEmpty() && contents.customEffects().isEmpty() && contents.customColor().isEmpty();
  }

  @Override
  public String getDescriptionId(FluidStack stack) {
    // PORT 1.21.4: Potion.getName(Optional,String) was removed; fall back to the base fluid name
    // (potion-specific fluid naming dropped for now, revisit in Phase 4 via PotionContents).
    return super.getDescriptionId(stack);
  }

  @Override
  public ItemStack getBucket(FluidStack fluidStack) {
    ItemStack itemStack = new ItemStack(fluidStack.getFluid().getBucket());
    PotionContents contents = getContents(fluidStack);
    if (!isEmptyContents(contents)) {
      itemStack.set(DataComponents.POTION_CONTENTS, contents);
    }
    return itemStack;
  }

  /**
   * Creates the client extensions: the fluid texture of the type, tinted by the potion color of the stack (an empty potion keeps the texture color).
   * 1.21.4: {@code FluidType#initializeClient} was removed, {@code FluidClientEvents} calls this (from 1.21.4 to the post-M8 patch nothing did); 26.1:
   * the texture and tint live in the fluid model, which Mantle builds from the {@link ClientTextureFluidType} registered here.
   */
  public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
    consumer.accept(new ClientTextureFluidType(this) {
      @Override
      protected FluidTintSource createTintSource() {
        FluidTintSource texture = super.createTintSource();
        return new FluidTintSource() {
          @Override
          public int color(FluidState state) {
            return texture.color(state);
          }

          @Override
          public int colorAsStack(FluidStack stack) {
            return tintColor(stack, texture.colorAsStack(stack));
          }
        };
      }
    });
  }

  /**
   * Gets the tint color of a potion fluid stack, based on the stored {@link PotionContents}
   * @param stack     Fluid stack
   * @param fallback  Color for an empty potion
   * @return  Opaque potion color, or the fallback
   */
  public static int tintColor(FluidStack stack, int fallback) {
    PotionContents contents = getContents(stack);
    if (isEmptyContents(contents)) {
      return fallback;
    }
    return contents.getColor() | 0xFF000000;
  }

  /** Creates a fluid stack for the given potion */
  public static FluidStack potionFluid(@Nullable Holder<Potion> potion, int size) {
    FluidStack stack = new FluidStack(TinkerFluids.potion.get(), size);
    if (potion != null && !potion.is(Potions.WATER)) {
      stack.set(DataComponents.POTION_CONTENTS, new PotionContents(potion));
    }
    return stack;
  }

  /** Creates a fluid output for the given potion */
  public static FluidOutput potionResult(@Nullable Holder<Potion> potion, int size) {
    return FluidOutput.fromStack(potionFluid(potion, size));
  }

  /** Creates a potion bucket for the given potion */
  public static ItemStack potionBucket(@Nullable Holder<Potion> potion) {
    ItemStack stack = new ItemStack(TinkerFluids.potion);
    if (potion != null && !potion.is(Potions.WATER)) {
      stack.set(DataComponents.POTION_CONTENTS, new PotionContents(potion));
    }
    return stack;
  }
}
