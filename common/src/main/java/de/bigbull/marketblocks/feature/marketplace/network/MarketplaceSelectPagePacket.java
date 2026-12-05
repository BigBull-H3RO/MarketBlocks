package de.bigbull.marketblocks.feature.marketplace.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenu;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Switches the selected marketplace page on the server.
 */
public record MarketplaceSelectPagePacket(int pageIndex) implements CustomPacketPayload {
    public static final Type<MarketplaceSelectPagePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "marketplace_select_page"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarketplaceSelectPagePacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            MarketplaceSelectPagePacket::pageIndex,
            MarketplaceSelectPagePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MarketplaceSelectPagePacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !(player.containerMenu instanceof MarketplaceMenu menu)) {
                return;
            }
            int pageCount = MarketplaceManager.get().pageCount();
            if (packet.pageIndex() < 0 || packet.pageIndex() >= pageCount) {
                return;
            }
            menu.setSelectedPageServer(packet.pageIndex());
            menu.setCurrentTradingOffer(null);
        });
    }
}
