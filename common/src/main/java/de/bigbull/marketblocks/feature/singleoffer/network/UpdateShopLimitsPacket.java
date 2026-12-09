package de.bigbull.marketblocks.feature.singleoffer.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.OfferLimit;
import de.bigbull.marketblocks.feature.singleoffer.entity.ShopEconomyManager;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client-to-server packet updating purchase limits for a single-offer admin shop.
 */
public record UpdateShopLimitsPacket(BlockPos pos, OfferLimit limit, boolean globalDailyLimit)
        implements CustomPacketPayload {

    public static final Type<UpdateShopLimitsPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "update_shop_limits"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateShopLimitsPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, UpdateShopLimitsPacket::pos,
            OfferLimit.STREAM_CODEC, UpdateShopLimitsPacket::limit,
            ByteBufCodecs.BOOL, UpdateShopLimitsPacket::globalDailyLimit,
            UpdateShopLimitsPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpdateShopLimitsPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!MarketplaceManager.get().canMutate(player)) {
                return;
            }
            if (!(player.containerMenu instanceof SingleOfferShopMenu menu) || !menu.stillValid(player)) {
                return;
            }
            SingleOfferShopBlockEntity blockEntity = menu.getBlockEntity();
            if (!blockEntity.getBlockPos().equals(packet.pos()) || !blockEntity.isAdminShopEnabled()) {
                return;
            }
            blockEntity.updateEconomyLimits(packet.limit(), packet.globalDailyLimit());
            menu.broadcastChanges();
        });
    }
}
