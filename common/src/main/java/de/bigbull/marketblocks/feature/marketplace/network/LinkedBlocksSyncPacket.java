package de.bigbull.marketblocks.feature.marketplace.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.compat.journeymap.JourneyMapCompat;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Synchronizes marketplace-linked block positions to the client.
 */
public record LinkedBlocksSyncPacket(List<GlobalPos> linkedBlocks) implements CustomPacketPayload {
    public static final Type<LinkedBlocksSyncPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "linked_blocks_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LinkedBlocksSyncPacket> CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list()),
            packet -> packet.linkedBlocks() == null ? List.of() : packet.linkedBlocks(),
            LinkedBlocksSyncPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LinkedBlocksSyncPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            MarketplaceClientState.setLinkedBlocks(packet.linkedBlocks());
            JourneyMapCompat.updateMarketplaceMarkers(packet.linkedBlocks());
        });
    }
}
