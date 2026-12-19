package de.bigbull.marketblocks.feature.trader.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.trader.client.TradeBookClientHandler;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import de.bigbull.marketblocks.platform.network.PacketContext;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/**
 * Packet sent from server to client to open the custom Trade Book screen with dynamic pages.
 */
public record TradeBookOpenPacket(List<Component> pages, Map<String, ShopOfferData> offers) implements CustomPacketPayload {

    public record ShopOfferData(
            ItemStack payment1,
            ItemStack payment2,
            ItemStack result,
            ItemStack originalPayment1,
            ItemStack originalPayment2) {
        public ShopOfferData(ItemStack payment1, ItemStack payment2, ItemStack result) {
            this(payment1, payment2, result, ItemStack.EMPTY, ItemStack.EMPTY);
        }

        public static final StreamCodec<RegistryFriendlyByteBuf, ShopOfferData> CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, ShopOfferData::payment1,
                ItemStack.OPTIONAL_STREAM_CODEC, ShopOfferData::payment2,
                ItemStack.OPTIONAL_STREAM_CODEC, ShopOfferData::result,
                ItemStack.OPTIONAL_STREAM_CODEC, ShopOfferData::originalPayment1,
                ItemStack.OPTIONAL_STREAM_CODEC, ShopOfferData::originalPayment2,
                ShopOfferData::new
        );
    }

    public static final CustomPacketPayload.Type<TradeBookOpenPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "trade_book_open"));

    private static final int MAX_PAGES = 256;
    private static final int MAX_OFFERS = 512;

    public static final StreamCodec<RegistryFriendlyByteBuf, TradeBookOpenPacket> CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PAGES)), TradeBookOpenPacket::pages,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.stringUtf8(64), ShopOfferData.CODEC, MAX_OFFERS), TradeBookOpenPacket::offers,
            TradeBookOpenPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TradeBookOpenPacket packet, PacketContext context) {
        context.enqueueWork(() -> TradeBookClientHandler.openScreen(packet.pages(), packet.offers()));
    }
}
