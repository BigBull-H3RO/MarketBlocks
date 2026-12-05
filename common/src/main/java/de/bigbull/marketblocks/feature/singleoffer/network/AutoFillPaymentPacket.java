package de.bigbull.marketblocks.feature.singleoffer.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.platform.network.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Client-to-server packet that auto-fills payment slots from the player's inventory.
 */
public record AutoFillPaymentPacket(BlockPos pos) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<AutoFillPaymentPacket> TYPE = new CustomPacketPayload.Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "auto_fill_payment"));

    public static final StreamCodec<ByteBuf, AutoFillPaymentPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            AutoFillPaymentPacket::pos,
            AutoFillPaymentPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AutoFillPaymentPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (player.containerMenu instanceof SingleOfferShopMenu menu) {
                SingleOfferShopBlockEntity blockEntity = menu.getBlockEntity();
                if (blockEntity.getBlockPos().equals(packet.pos()) && blockEntity.canPlayerBuy(player)) {
                    blockEntity.runEconomyUpkeepIfServer();
                    if (blockEntity.isAdminShopEnabled()
                            && blockEntity.getEconomyManager().getRemainingPurchases(player.getUUID()) <= 0) {
                        return;
                    }
                    ItemStack required1 = blockEntity.getOfferPayment1();
                    ItemStack required2 = blockEntity.getOfferPayment2();
                    if (required1.isEmpty() && !required2.isEmpty()) {
                        required1 = required2;
                        required2 = ItemStack.EMPTY;
                    }
                    menu.fillPaymentSlots(required1, required2);
                }
            }
        });
    }
}
