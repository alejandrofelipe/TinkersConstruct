package slimeknights.tconstruct.fluids;

import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import slimeknights.tconstruct.fluids.util.ConstantFluidContainerWrapper;

/**
 * Fluid helpers formerly registered as game event listeners.
 */
@SuppressWarnings("unused")
public class FluidEvents {
  // 26.3: the blazing blood bucket burn time (FurnaceFuelBurnTimeEvent, removed) is its cooking fuel component, see TinkerFluids; with no
  // listener left this class is no longer an event bus subscriber (registering a class without listeners throws)

  /**
   * Creates the fluid handler for the vanilla powder snow bucket.
   * Registered on RegisterCapabilitiesEvent via
   * {@code event.registerItem(Capabilities.Fluid.ITEM, FluidEvents::powderSnowHandler, Items.POWDER_SNOW_BUCKET)}.
   */
  public static ResourceHandler<FluidResource> powderSnowHandler(net.minecraft.world.item.ItemStack stack, ItemAccess access) {
    return new ConstantFluidContainerWrapper(new FluidStack(TinkerFluids.powderedSnow.get(), FluidType.BUCKET_VOLUME), access, ItemResource.of(Items.BUCKET));
  }
}
