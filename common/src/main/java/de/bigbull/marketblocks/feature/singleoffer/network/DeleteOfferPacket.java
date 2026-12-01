package de.bigbull.marketblocks.feature.singleoffer.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.network.NetworkHandler;
import de.bigbull.marketblocks.platform.network.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Client-to-server packet that deletes the active offer from a single-offer shop.
 */
public record DeleteOfferPacket(BlockPos pos) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<DeleteOfferPacket> TYPE = new CustomPacketPayload.Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "delete_offer"));

    public static final StreamCodec<ByteBuf, DeleteOfferPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            DeleteOfferPacket::pos,
            DeleteOfferPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DeleteOfferPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Level level = player.level();
            if (!(player.containerMenu instanceof SingleOfferShopMenu openMenu)) {
                return;
            }
            SingleOfferShopBlockEntity shopEntity = openMenu.getBlockEntity();
            if (shopEntity != level.getBlockEntity(packet.pos()) || !openMenu.stillValid(player) || !shopEntity.isOwner(player)) {
                return;
            }

            shopEntity.clearOffer();

            for (int i = 0; i < 2; i++) {
                returnOrDrop(player, level, packet.pos(), shopEntity.getPaymentHandler().extractItem(i, Integer.MAX_VALUE, false));
            }
            returnOrDrop(player, level, packet.pos(), shopEntity.getOfferHandler().extractItem(0, Integer.MAX_VALUE, false));

            shopEntity.updateOfferSlot();

            if (level instanceof ServerLevel serverLevel) {
                for (ServerPlayer p : serverLevel.players()) {
                    if (p.containerMenu instanceof SingleOfferShopMenu menu && menu.getBlockEntity() == shopEntity) {
                        NetworkHandler.sendToPlayer(p, new OfferStatusPacket(packet.pos(), false));
                    }
                }
            }

            Constants.LOG.info("Player {} deleted offer at {}", player.getName().getString(), packet.pos());
        });
    }

    private static void returnOrDrop(ServerPlayer player, Level level, BlockPos pos, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, stack);
        }
    }
}
