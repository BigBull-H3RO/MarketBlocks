package de.bigbull.marketblocks.feature.singleoffer.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.singleoffer.entity.OfferManager;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.platform.network.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Client-to-server packet that creates a trade offer in a single-offer shop.
 */
public record CreateOfferPacket(BlockPos pos, ItemStack payment1, ItemStack payment2, ItemStack result)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CreateOfferPacket> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "create_offer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CreateOfferPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            CreateOfferPacket::pos,
            ItemStack.OPTIONAL_STREAM_CODEC,
            CreateOfferPacket::payment1,
            ItemStack.OPTIONAL_STREAM_CODEC,
            CreateOfferPacket::payment2,
            ItemStack.STREAM_CODEC,
            CreateOfferPacket::result,
            CreateOfferPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CreateOfferPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Level level = player.level();
            if (!(player.containerMenu instanceof SingleOfferShopMenu menu)) {
                return;
            }
            SingleOfferShopBlockEntity shopEntity = menu.getBlockEntity();
            if (shopEntity != level.getBlockEntity(packet.pos()) || !menu.stillValid(player)) {
                return;
            }
            if (!((!shopEntity.isAdminShopEnabled() && shopEntity.getOwnerId() == null) || shopEntity.isOwner(player))) {
                return;
            }

            if (!shopEntity.hasOffer() && !player.isCreative()
                    && !(player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
                            && MarketplaceManager.get().isEditModeEnabled(player))) {
                int maxShops = SingleOfferConfig.MAX_SHOPS_PER_PLAYER.get();
                if (maxShops >= 0 && level instanceof ServerLevel serverLevel) {
                    long activeShops = ShopDirectorySavedData.get(serverLevel).getShops().stream()
                            .filter(s -> player.getUUID().equals(s.ownerUUID()) && !s.result().isEmpty())
                            .count();
                    if (activeShops >= maxShops) {
                        player.displayClientMessage(
                                Component.translatable("gui.marketblocks.error.shop_limit_reached", maxShops),
                                true);
                        return;
                    }
                }
            }

            OfferManager manager = shopEntity.getOfferManager();
            if (!manager.applyOffer(player, packet.payment1(), packet.payment2(), packet.result())) {
                Constants.LOG.warn("Invalid offer creation attempt by player {}", player.getName().getString());
            }
        });
    }
}
