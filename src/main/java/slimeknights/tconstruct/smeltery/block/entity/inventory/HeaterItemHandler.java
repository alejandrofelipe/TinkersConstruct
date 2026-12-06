package slimeknights.tconstruct.smeltery.block.entity.inventory;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.mantle.block.entity.MantleBlockEntity;
import slimeknights.mantle.inventory.SingleItemHandler;
import slimeknights.tconstruct.smeltery.block.entity.module.SolidFuelModule;

/**
 * Item handler holding the heater inventory
 */
public class HeaterItemHandler extends SingleItemHandler<MantleBlockEntity> {
  public HeaterItemHandler(MantleBlockEntity parent) {
    super(parent, 64);
  }

  @Override
  protected boolean isItemValid(ItemStack stack) {
    // 26.3: fuel is the cooking fuel component; its time resolves on the server only, the client accepts any fuel like the vanilla furnace slot
    if (!stack.has(DataComponents.COOKING_FUEL)) {
      return false;
    }
    // fuel module divides by 4, so anything 3 or less is treated as 0
    Level level = parent.getLevel();
    return !(level instanceof ServerLevel) || SolidFuelModule.getBurnTime(level, stack) > 3;
  }
}
