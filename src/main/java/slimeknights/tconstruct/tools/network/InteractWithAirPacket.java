package slimeknights.tconstruct.tools.network;

import lombok.RequiredArgsConstructor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import slimeknights.mantle.network.packet.IThreadsafePacket;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.tools.logic.InteractionHandler;

/** Packet sent client to server when an empty hand interaction */
@RequiredArgsConstructor
public enum InteractWithAirPacket implements IThreadsafePacket {
  /** Right click with an empty main hand and a chestplate */
  MAINHAND(InteractionHand.MAIN_HAND),
  /** Right click with an empty off hand and a chestplate */
  OFFHAND(InteractionHand.OFF_HAND),
  /** Left click with a supported tool */
  LEFT_CLICK(InteractionHand.MAIN_HAND);

  private final InteractionHand hand;

  public static final CustomPacketPayload.Type<InteractWithAirPacket> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(TConstruct.MOD_ID, "interact_with_air"));
  public static final StreamCodec<RegistryFriendlyByteBuf, InteractWithAirPacket> STREAM_CODEC = NeoForgeStreamCodecs.enumCodec(InteractWithAirPacket.class);

  /** Gets the packet for the given hand */
  public static InteractWithAirPacket fromChestplate(InteractionHand hand) {
    return hand == InteractionHand.OFF_HAND ? OFFHAND : MAINHAND;
  }

  @Override
  public CustomPacketPayload.Type<InteractWithAirPacket> type() {
    return TYPE;
  }

  @Override
  public void handleThreadsafe(IPayloadContext context) {
    if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
      if (this == LEFT_CLICK) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(TinkerTags.Items.INTERACTABLE_LEFT)) {
          InteractionResult result = InteractionHandler.onLeftClickInteraction(player, held, hand);
          swing(player, hand, result, held.getAttackAnimation());
        }
      } else {
        ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chestplate.is(TinkerTags.Items.INTERACTABLE_ARMOR) && player.getItemInHand(hand).isEmpty()) {
          InteractionResult result = InteractionHandler.onChestplateUse(player, chestplate, hand);
          swing(player, hand, result, player.getItemInHand(hand).getInteractAnimation());
        }
      }
    }
  }

  /**
   * Swings on the server after an interaction, as vanilla does for item use ({@code ServerGamePacketListenerImpl#handleUseItem}): 26.3 removed
   * {@code ServerboundSwingPacket}, so a client prediction no longer reaches other players by itself. A predicted swing goes to the players
   * tracking the swinging one (the client already swung), a server-only swing to them and the swinging player.
   */
  public static void swing(ServerPlayer player, InteractionHand hand, InteractionResult result, SwingAnimation animation) {
    if (result instanceof InteractionResult.Success success && success.shouldSwing()) {
      player.swing(hand, animation, success.swingSource() != InteractionResult.SwingSource.PREDICTED);
    }
  }
}
