package de.bigbull.marketblocks.feature.singleoffer.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.marketplace.data.DemandPricing;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;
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
 * Client-to-server packet updating demand pricing settings for a single-offer admin shop.
 */
public record UpdateShopPricingPacket(BlockPos pos, DemandPricing pricing) implements CustomPacketPayload {

    public static final Type<UpdateShopPricingPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "update_shop_pricing"));

    private static final StreamCodec<RegistryFriendlyByteBuf, DemandPricing> PRICING_STREAM_CODEC = new StreamCodec<>() {
        @Override
        public DemandPricing decode(RegistryFriendlyByteBuf buf) {
            boolean enabled = buf.readBoolean();
            double baseMultiplier = buf.readDouble();
            Volatility volatility;
            try {
                volatility = Volatility.valueOf(ByteBufCodecs.stringUtf8(16).decode(buf));
            } catch (IllegalArgumentException e) {
                volatility = Volatility.NORMAL;
            }
            double minMultiplier = buf.readDouble();
            double maxMultiplier = buf.readDouble();
            return new DemandPricing(enabled, baseMultiplier, volatility, minMultiplier, maxMultiplier);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, DemandPricing value) {
            DemandPricing safe = value != null ? value : DemandPricing.disabled();
            buf.writeBoolean(safe.enabled());
            buf.writeDouble(safe.baseMultiplier());
            ByteBufCodecs.stringUtf8(16).encode(buf, safe.volatility().name());
            buf.writeDouble(safe.minMultiplier());
            buf.writeDouble(safe.maxMultiplier());
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateShopPricingPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, UpdateShopPricingPacket::pos,
            PRICING_STREAM_CODEC, UpdateShopPricingPacket::pricing,
            UpdateShopPricingPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpdateShopPricingPacket packet, PacketContext context) {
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
            DemandPricing pricing = packet.pricing();
            if (pricing == null
                    || !Double.isFinite(pricing.baseMultiplier())
                    || !Double.isFinite(pricing.minMultiplier())
                    || !Double.isFinite(pricing.maxMultiplier())
                    || pricing.minMultiplier() > pricing.maxMultiplier()) {
                return;
            }
            blockEntity.updateEconomyPricing(pricing);
            menu.broadcastChanges();
        });
    }
}
