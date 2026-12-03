package slimeknights.tconstruct.tables;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.shared.block.entity.TableBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.ChannelBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.FaucetBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.client.render.ChannelBlockEntityRenderer;
import slimeknights.tconstruct.smeltery.client.render.FaucetBlockEntityRenderer;
import slimeknights.tconstruct.smeltery.client.render.HeatingStructureBlockEntityRenderer;
import slimeknights.tconstruct.tables.block.entity.table.CraftingStationBlockEntity;
import slimeknights.tconstruct.test.BaseMcTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The client culls block entity renderers against the renderer's {@code getRenderBoundingBox}, which defaults to the block itself, not the
 * block entity's bounds. Renderers that draw past their block (channel and faucet fluid below, the smeltery fluid and items across the
 * structure, items on top of a retextured table) must return the block entity's bounds, else their contents vanish once the block leaves the screen.
 */
class BlockEntityRenderBoundsTest extends BaseMcTest {
  private static final BlockPos POS = new BlockPos(10, 64, -20);
  /** Bounds larger than the block, as the block entities report them */
  private static final AABB BOUNDS = new AABB(5, 60, -25, 16, 70, -14);

  /** Mocks a block entity of the given type at {@link #POS} */
  private static <T extends BlockEntity> T mockAt(Class<T> type) {
    T be = mock(type);
    when(be.getBlockPos()).thenReturn(POS);
    return be;
  }

  private static <T extends BlockEntity> void assertBounds(BlockEntityRenderer<T> renderer, T be, AABB expected) {
    assertThat(renderer.getRenderBoundingBox(be)).isEqualTo(expected);
  }

  @Test
  void channel_usesBlockEntityBounds() {
    ChannelBlockEntity be = mockAt(ChannelBlockEntity.class);
    when(be.getRenderBoundingBox()).thenReturn(BOUNDS);
    assertBounds(new ChannelBlockEntityRenderer(null), be, BOUNDS);
  }

  @Test
  void faucet_usesBlockEntityBounds() {
    FaucetBlockEntity be = mockAt(FaucetBlockEntity.class);
    when(be.getRenderBoundingBox()).thenReturn(BOUNDS);
    assertBounds(new FaucetBlockEntityRenderer(null), be, BOUNDS);
  }

  @Test
  void heatingStructure_usesBlockEntityBounds() {
    HeatingStructureBlockEntity be = mockAt(HeatingStructureBlockEntity.class);
    when(be.getRenderBoundingBox()).thenReturn(BOUNDS);
    assertBounds(new HeatingStructureBlockEntityRenderer(null), be, BOUNDS);
  }

  @Test
  void retexturedTable_usesBlockEntityBounds() {
    CraftingStationBlockEntity be = mockAt(CraftingStationBlockEntity.class);
    when(be.getRenderBoundingBox()).thenReturn(BOUNDS);
    assertBounds(TableClientEvents.tableRenderer(null), be, BOUNDS);
  }

  @Test
  void otherTable_keepsBlockBounds() {
    TableBlockEntity be = mockAt(TableBlockEntity.class);
    assertBounds(TableClientEvents.tableRenderer(null), be, new AABB(POS));
  }
}
