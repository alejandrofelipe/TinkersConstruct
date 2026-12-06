package slimeknights.tconstruct.tables.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.mantle.util.BlockEntityHelper;
import slimeknights.tconstruct.tables.block.entity.chest.TinkersChestBlockEntity;

import org.jspecify.annotations.Nullable;

/** Dyeable chest block. Color is stored in the {@link DataComponents#DYED_COLOR} component. */
public class TinkersChestBlockItem extends BlockItem {
  public TinkersChestBlockItem(Block blockIn, Properties builder) {
    super(blockIn, builder);
  }

  /** Gets the dye color of the stack, or the default color if undyed */
  public int getColor(ItemStack stack) {
    return DyedItemColor.getOrDefault(stack, TinkersChestBlockEntity.DEFAULT_COLOR);
  }

  /** 26.3: {@code BlockItem#updateCustomBlockEntityTag} became static; NeoForge's post placement callback sets the color instead */
  @Override
  public void onBlockPlacedBy(BlockPlaceContext context, Level worldIn, BlockPos pos, BlockState state, @Nullable Player player, ItemStack stack) {
    if (stack.has(DataComponents.DYED_COLOR)) {
      int color = getColor(stack);
      BlockEntityHelper.get(TinkersChestBlockEntity.class, worldIn, pos).ifPresent(te -> te.setColor(color));
    }
  }
}
