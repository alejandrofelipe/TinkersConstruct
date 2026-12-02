package slimeknights.tconstruct.fluids;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import slimeknights.mantle.registration.object.FlowingFluidObject;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.ClientEventBase;
import slimeknights.tconstruct.fluids.fluids.PotionFluidType;
import slimeknights.tconstruct.library.client.model.FluidContainerModel;

@EventBusSubscriber(modid = TConstruct.MOD_ID, value = Dist.CLIENT, bus = Bus.MOD)
public class FluidClientEvents extends ClientEventBase {
  @SubscribeEvent
  static void clientSetup(final FMLClientSetupEvent event) {
    setTranslucent(TinkerFluids.honey);
    // slime
    setTranslucent(TinkerFluids.earthSlime);
    setTranslucent(TinkerFluids.skySlime);
    setTranslucent(TinkerFluids.enderSlime);
    // molten
    setTranslucent(TinkerFluids.moltenDiamond);
    setTranslucent(TinkerFluids.moltenEmerald);
    setTranslucent(TinkerFluids.moltenGlass);
    setTranslucent(TinkerFluids.moltenGlass);
    setTranslucent(TinkerFluids.liquidSoul);
    setTranslucent(TinkerFluids.moltenSoulsteel);
    setTranslucent(TinkerFluids.moltenAmethyst);
  }

  // PORT 1.21.4: RegisterColorHandlersEvent.Item was removed; the potion fluid item's tint should move to a registered
  // ItemTintSource referenced from its item JSON (deferred to the item-tint batch).

  /**
   * 1.21.4: {@code FluidType#initializeClient} was removed; the potion fluid is not a Mantle texture fluid type, so its potion tinted extension
   * registers here. Mantle's fluid model listener then gives the potion fluids a model from it (26.1: without it they had none).
   */
  @SubscribeEvent
  static void registerClientExtensions(RegisterClientExtensionsEvent event) {
    PotionFluidType potion = (PotionFluidType) TinkerFluids.potion.getType();
    potion.initializeClient(extensions -> event.registerFluidType(extensions, potion));
  }

  // PORT 1.21.4: FluidContainerModel is an item model now (ItemModel.Unbaked MapCodec on RegisterItemModelsEvent)
  @SubscribeEvent
  static void registerItemModels(RegisterItemModelsEvent event) {
    event.register(TConstruct.getResource("fluid_container"), FluidContainerModel.Unbaked.MAP_CODEC);
  }

  private static void setTranslucent(FlowingFluidObject<?> fluid) {
    ItemBlockRenderTypes.setRenderLayer(fluid.getStill(), RenderType.translucent());
    ItemBlockRenderTypes.setRenderLayer(fluid.getFlowing(), RenderType.translucent());
  }
}
