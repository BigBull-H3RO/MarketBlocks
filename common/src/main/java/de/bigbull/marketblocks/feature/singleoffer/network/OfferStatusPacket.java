package de.bigbull.marketblocks.feature.singleoffer.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.platform.network.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Server-to-client packet that updates a shop's offer-active flag.
 */
public record OfferStatusPacket(BlockPos pos, boolean hasOffer) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<OfferStatusPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "offer_status"));

    public static final StreamCodec<ByteBuf, OfferStatusPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            OfferStatusPacket::pos,
            ByteBufCodecs.BOOL,
            OfferStatusPacket::hasOffer,
            OfferStatusPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OfferStatusPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (context.player() == null || context.player().level() == null) {
                return;
            }
            Level level = context.player().level();
            if (level.getBlockEntity(packet.pos()) instanceof SingleOfferShopBlockEntity shopEntity) {
                shopEntity.setHasOfferClient(packet.hasOffer());
            }
        });
    }
}
