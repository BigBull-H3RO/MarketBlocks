package de.bigbull.marketblocks.feature.marketplace.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.OfferLimit;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record MarketplaceUpdateOfferLimitsPacket(UUID offerId, OfferLimit limit) implements CustomPacketPayload {
    public static final Type<MarketplaceUpdateOfferLimitsPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "marketplace_update_limits"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarketplaceUpdateOfferLimitsPacket> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, MarketplaceUpdateOfferLimitsPacket::offerId,
            OfferLimit.STREAM_CODEC, MarketplaceUpdateOfferLimitsPacket::limit,
            MarketplaceUpdateOfferLimitsPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MarketplaceUpdateOfferLimitsPacket packet, PacketContext context) {
        MarketplacePacketHelper.handleBooleanMutation(context, player ->
                MarketplaceManager.get().updateOfferLimits(packet.offerId(), packet.limit()));
    }
}
