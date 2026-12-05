package de.bigbull.marketblocks.feature.marketplace.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.platform.network.PacketContext;
import de.bigbull.marketblocks.util.NameValidator;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record MarketplaceRenamePagePacket(String oldName, String newName) implements CustomPacketPayload {
    public static final Type<MarketplaceRenamePagePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "marketplace_rename_page"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarketplaceRenamePagePacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MarketplaceManager.MAX_PAGE_NAME_LENGTH),
            MarketplaceRenamePagePacket::oldName,
            ByteBufCodecs.stringUtf8(MarketplaceManager.MAX_PAGE_NAME_LENGTH),
            MarketplaceRenamePagePacket::newName,
            MarketplaceRenamePagePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MarketplaceRenamePagePacket packet, PacketContext context) {
        MarketplacePacketHelper.handleMutation(context, player ->
                MarketplaceManager.get().renamePage(packet.oldName(), NameValidator.sanitizePageName(packet.newName())));
    }
}
