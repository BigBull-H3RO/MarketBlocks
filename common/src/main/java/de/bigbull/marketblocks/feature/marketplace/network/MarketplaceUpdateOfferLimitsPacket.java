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

    private static final StreamCodec<RegistryFriendlyByteBuf, OfferLimit> LIMIT_STREAM_CODEC = new StreamCodec<>() {
        @Override
        public OfferLimit decode(RegistryFriendlyByteBuf buf) {
            boolean unlimited = buf.readBoolean();
            Integer daily = buf.readBoolean() ? buf.readInt() : null;
            Integer stock = buf.readBoolean() ? buf.readInt() : null;
            Integer restock = buf.readBoolean() ? buf.readInt() : null;
            Boolean globalDaily = buf.readBoolean() ? buf.readBoolean() : null;
            return new OfferLimit(unlimited, daily, stock, restock, globalDaily);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, OfferLimit value) {
            buf.writeBoolean(value.isUnlimited());
            buf.writeBoolean(value.dailyLimit().isPresent());
            value.dailyLimit().ifPresent(buf::writeInt);
            buf.writeBoolean(value.stockLimit().isPresent());
            value.stockLimit().ifPresent(buf::writeInt);
            buf.writeBoolean(value.restockSeconds().isPresent());
            value.restockSeconds().ifPresent(buf::writeInt);
            buf.writeBoolean(value.globalDailyLimit().isPresent());
            value.globalDailyLimit().ifPresent(buf::writeBoolean);
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, MarketplaceUpdateOfferLimitsPacket> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, MarketplaceUpdateOfferLimitsPacket::offerId,
            LIMIT_STREAM_CODEC, MarketplaceUpdateOfferLimitsPacket::limit,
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
