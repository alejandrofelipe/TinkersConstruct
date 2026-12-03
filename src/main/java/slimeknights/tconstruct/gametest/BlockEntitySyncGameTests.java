package slimeknights.tconstruct.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.connection.ConnectionType;
import slimeknights.mantle.block.entity.IRetexturedBlockEntity;
import slimeknights.mantle.block.entity.NameableBlockEntity;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.library.recipe.FluidValues;
import slimeknights.tconstruct.library.tools.part.block.MaterialBlockEntity;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Safety net for every Tinkers block entity: each Tinkers block with a block entity is placed, then its block entity goes
 * through the paths that run outside singleplayer, where a failure drops the block entity data or disconnects the client
 * ("Network Protocol Error"): save then load into a fresh instance (chunk save/load) with an identical re-save, the chunk
 * sync update tag ({@code handleUpdateTag}) and the block entity data packet (network codec, then {@code onDataPacket}).
 * Done empty and again filled with a custom name, a texture, a material, an item and a fluid where the block entity takes them;
 * a client copy holding the filled data must also follow the empty data back (both client paths).
 * An empty tank saves no tank tag, which made {@code TankBlockEntity} throw on load (1.21.8 3.14.0).
 */
public class BlockEntitySyncGameTests {
  @TinkerGameTest(template = "gametest/empty_5x5x5", timeoutTicks = 100)
  public static void block_entities_save_load_and_sync(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
    Set<BlockEntityType<?>> covered = new HashSet<>();
    List<String> failures = new ArrayList<>();
    int checked = 0;
    for (Block block : BuiltInRegistries.BLOCK) {
      ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
      if (!TConstruct.MOD_ID.equals(id.getNamespace()) || !(block instanceof EntityBlock)) {
        continue;
      }
      try {
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        // structure blocks (seared bricks, glass, ladders) only have a block entity in some states (in_structure)
        BlockState state = blockEntityState(block, pos);
        if (state == null) {
          failures.add(id + ": no block state has a block entity");
          continue;
        }
        level.setBlockAndUpdate(pos, state);
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
          failures.add(id + ": no block entity after placing " + state);
          continue;
        }
        covered.add(be.getType());
        checked++;
        checkRoundTrip(level, id + " (empty)", be, failures);
        // update data of the empty block entity, applied below to a client copy that already holds the filled data
        CompoundTag emptyUpdate = be.getUpdateTag(level.registryAccess());
        Packet<ClientGamePacketListener> emptyPacket = be.getUpdatePacket();
        if (fill(level, pos)) {
          checkRoundTrip(level, id + " (filled)", be, failures);
          checkEmptyAfterFilled(level, id + " (filled, then emptied on the client)", be, emptyUpdate, emptyPacket, failures);
        }
      } catch (Throwable t) {
        TConstruct.LOG.error("Block entity of {} failed the save/sync round trip", id, t);
        failures.add(id + ": " + t);
      }
    }
    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    for (BlockEntityType<?> type : BuiltInRegistries.BLOCK_ENTITY_TYPE) {
      ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
      if (id != null && TConstruct.MOD_ID.equals(id.getNamespace()) && !covered.contains(type)) {
        failures.add(id + ": block entity type not placed by any Tinkers block");
      }
    }
    helper.assertTrue(checked > 0, Component.literal("no Tinkers block entities found"));
    helper.assertTrue(failures.isEmpty(), Component.literal(failures.size() + " block entity save/sync failure(s) over " + checked + " block(s):\n" + String.join("\n", failures)));
    helper.succeed();
  }

  /** Finds a state of the block that has a block entity, preferring the default state */
  @Nullable
  private static BlockState blockEntityState(Block block, BlockPos pos) {
    EntityBlock entityBlock = (EntityBlock) block;
    if (entityBlock.newBlockEntity(pos, block.defaultBlockState()) != null) {
      return block.defaultBlockState();
    }
    for (BlockState state : block.getStateDefinition().getPossibleStates()) {
      if (entityBlock.newBlockEntity(pos, state) != null) {
        return state;
      }
    }
    return null;
  }

  /** Runs the save/load and client sync paths on the block entity, adding any failure to the list */
  private static void checkRoundTrip(ServerLevel level, String name, BlockEntity be, List<String> failures) {
    RegistryAccess registries = level.registryAccess();
    ProblemReporter.Collector problems = new ProblemReporter.Collector();
    BlockPos pos = be.getBlockPos();
    Supplier<BlockEntity> fresh = () -> be.getType().create(pos, be.getBlockState());

    // chunk save, then chunk load into a fresh block entity without a level (BlockEntity.loadStatic), which must save the same
    CompoundTag saved = save(be, problems, registries);
    BlockEntity loaded = fresh.get();
    loaded.loadWithComponents(TagValueInput.create(problems, registries, saved));
    CompoundTag resaved = save(loaded, problems, registries);
    if (!saved.equals(resaved)) {
      failures.add(name + ": re-save after load differs\n  saved:   " + saved + "\n  resaved: " + resaved);
    }

    // chunk sync: the update tag is handled by a fresh client block entity
    CompoundTag update = be.getUpdateTag(registries);
    fresh.get().handleUpdateTag(TagValueInput.create(problems, registries, update));

    // block entity data packet: network codec, then handled by the client block entity
    if (be.getUpdatePacket() instanceof ClientboundBlockEntityDataPacket packet) {
      RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
      try {
        ClientboundBlockEntityDataPacket.STREAM_CODEC.encode(buffer, packet);
        ClientboundBlockEntityDataPacket decoded = ClientboundBlockEntityDataPacket.STREAM_CODEC.decode(buffer);
        fresh.get().onDataPacket(null, TagValueInput.create(problems, registries, decoded.getTag()));
      } finally {
        buffer.release();
      }
    }
    if (!problems.isEmpty()) {
      failures.add(name + ": serialization problems\n" + problems.getTreeReport());
    }
  }

  private static CompoundTag save(BlockEntity be, ProblemReporter problems, RegistryAccess registries) {
    TagValueOutput output = TagValueOutput.createWithContext(problems, registries);
    be.saveWithFullMetadata(output);
    return output.buildResult();
  }

  /**
   * Applies the empty block entity's update data to client copies that already received the filled data, through both client paths,
   * and requires each copy to end up as a fresh client copy given the empty data would (same update tag). Catches a load that only reads
   * a key if present while the save leaves the key out when empty, which keeps the old name, texture or contents on the client.
   */
  private static void checkEmptyAfterFilled(ServerLevel level, String name, BlockEntity be, CompoundTag emptyUpdate,
                                            @Nullable Packet<ClientGamePacketListener> emptyPacket, List<String> failures) {
    RegistryAccess registries = level.registryAccess();
    ProblemReporter.Collector problems = new ProblemReporter.Collector();
    BlockPos pos = be.getBlockPos();
    Supplier<BlockEntity> fresh = () -> be.getType().create(pos, be.getBlockState());
    // what a client copy holds after receiving only the empty data
    BlockEntity reference = fresh.get();
    reference.handleUpdateTag(TagValueInput.create(problems, registries, emptyUpdate.copy()));
    CompoundTag expected = reference.getUpdateTag(registries);

    CompoundTag filledUpdate = be.getUpdateTag(registries);
    // chunk resent: handleUpdateTag on the existing client block entity
    BlockEntity client = fresh.get();
    client.handleUpdateTag(TagValueInput.create(problems, registries, filledUpdate.copy()));
    client.handleUpdateTag(TagValueInput.create(problems, registries, emptyUpdate.copy()));
    CompoundTag actual = client.getUpdateTag(registries);
    if (!expected.equals(actual)) {
      failures.add(name + ": handleUpdateTag of the empty data over the filled data kept old state\n  expected: " + expected + "\n  actual:   " + actual);
    }
    // block update: onDataPacket on the existing client block entity (this line's client applies every packet, an empty tag included)
    if (emptyPacket instanceof ClientboundBlockEntityDataPacket packet) {
      client = fresh.get();
      client.handleUpdateTag(TagValueInput.create(problems, registries, filledUpdate.copy()));
      client.onDataPacket(null, TagValueInput.create(problems, registries, packet.getTag()));
      actual = client.getUpdateTag(registries);
      if (!expected.equals(actual)) {
        failures.add(name + ": onDataPacket of the empty data over the filled data kept old state\n  expected: " + expected + "\n  actual:   " + actual);
      }
    }
    if (!problems.isEmpty()) {
      failures.add(name + ": serialization problems\n" + problems.getTreeReport());
    }
  }

  /**
   * Fills the block entity at the position with whatever it accepts: a custom name, a texture, a material, items and a fluid (items
   * first, so a casting table holds a cast before the fluid arrives); true if anything changed
   */
  private static boolean fill(ServerLevel level, BlockPos pos) {
    boolean filled = false;
    BlockEntity be = level.getBlockEntity(pos);
    if (be instanceof NameableBlockEntity nameable) {
      nameable.setCustomName(Component.literal("Round Trip"));
      filled = true;
    }
    if (be instanceof IRetexturedBlockEntity retextured) {
      retextured.updateTexture("minecraft:stone_bricks");
      filled = true;
    }
    if (be instanceof MaterialBlockEntity material) {
      material.setMaterial(MaterialIds.iron);
      filled = true;
    }
    IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    if (items == null) {
      items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
    }
    if (items != null) {
      List<ItemStack> candidates = List.of(new ItemStack(TinkerSmeltery.ingotCast.get()), new ItemStack(Items.IRON_INGOT), TinkerToolParts.pickHead.get().withMaterial(MaterialIds.iron), new ItemStack(Items.COBBLESTONE));
      insert:
      for (ItemStack candidate : candidates) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
          if (items.insertItem(slot, candidate.copy(), false).getCount() < candidate.getCount()) {
            filled = true;
            break insert;
          }
        }
      }
    }
    IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
    if (fluids == null) {
      fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
    }
    if (fluids != null) {
      for (Fluid fluid : List.of(TinkerFluids.moltenIron.get(), Fluids.LAVA, Fluids.WATER)) {
        if (fluids.fill(new FluidStack(fluid, FluidValues.INGOT), FluidAction.EXECUTE) > 0) {
          filled = true;
          break;
        }
      }
    }
    return filled;
  }
}
