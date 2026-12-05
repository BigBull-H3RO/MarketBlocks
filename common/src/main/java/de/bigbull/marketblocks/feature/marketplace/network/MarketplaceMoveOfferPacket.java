package de.bigbull.marketblocks.feature.marketplace.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record MarketplaceMoveOfferPacket(UUID offerId, String targetPage, int direction) implements CustomPacketPayload {
    public static final Type<MarketplaceMoveOfferPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "marketplace_move_offer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarketplaceMoveOfferPacket> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC,
            MarketplaceMoveOfferPacket::offerId,
            ByteBufCodecs.stringUtf8(MarketplaceManager.MAX_PAGE_NAME_LENGTH),
            MarketplaceMoveOfferPacket::targetPage,
            ByteBufCodecs.VAR_INT,
            MarketplaceMoveOfferPacket::direction,
            MarketplaceMoveOfferPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MarketplaceMoveOfferPacket packet, PacketContext context) {
        if (packet.direction() != -1 && packet.direction() != 1) {
            return;
        }
        MarketplacePacketHelper.handleBooleanMutation(context, player ->
                MarketplaceManager.get().moveOffer(packet.offerId(), packet.targetPage(), packet.direction()));
    }
}
