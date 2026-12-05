package de.bigbull.marketblocks.feature.singleoffer.network;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.singleoffer.block.BaseShopBlock;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessMode;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.GeneralSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoRedstoneControl;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.NotificationSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.OfferItemSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.VillagerSettings;
import de.bigbull.marketblocks.feature.visual.npc.ShopVisualPlacementValidator;
import de.bigbull.marketblocks.feature.visual.npc.VisualNpcPlacementResult;
import de.bigbull.marketblocks.platform.network.PacketContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Client-to-server packet that saves all single-offer shop settings.
 */
public record UpdateSettingsPacket(
        BlockPos pos,
        IoSettings ioSettings,
        GeneralSettings generalSettings,
        VillagerSettings villagerSettings,
        OfferItemSettings offerItemSettings,
        AccessSettings accessSettings,
        NotificationSettings notificationSettings) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<UpdateSettingsPacket> TYPE = new CustomPacketPayload.Type<>(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "update_side_config"));

    public static final StreamCodec<ByteBuf, UpdateSettingsPacket> CODEC = StreamCodec.of(
            (buf, packet) -> {
                BlockPos.STREAM_CODEC.encode(buf, packet.pos());
                IoSettings.STREAM_CODEC.encode(buf, packet.ioSettings());
                GeneralSettings.STREAM_CODEC.encode(buf, packet.generalSettings());
                VillagerSettings.STREAM_CODEC.encode(buf, packet.villagerSettings());
                OfferItemSettings.STREAM_CODEC.encode(buf, packet.offerItemSettings());
                AccessSettings.STREAM_CODEC.encode(buf, packet.accessSettings());
                NotificationSettings.STREAM_CODEC.encode(buf, packet.notificationSettings());
            },
            buf -> new UpdateSettingsPacket(
                    BlockPos.STREAM_CODEC.decode(buf),
                    IoSettings.STREAM_CODEC.decode(buf),
                    GeneralSettings.STREAM_CODEC.decode(buf),
                    VillagerSettings.STREAM_CODEC.decode(buf),
                    OfferItemSettings.STREAM_CODEC.decode(buf),
                    AccessSettings.STREAM_CODEC.decode(buf),
                    NotificationSettings.STREAM_CODEC.decode(buf)));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpdateSettingsPacket packet, PacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Level level = player.level();
            if (!(player.containerMenu instanceof SingleOfferShopMenu menu)) {
                return;
            }
            SingleOfferShopBlockEntity blockEntity = menu.getBlockEntity();
            if (blockEntity != level.getBlockEntity(packet.pos())
                    || !menu.stillValid(player)
                    || !blockEntity.isOwner(player)) {
                return;
            }

            Direction facing = blockEntity.getBlockState().getValue(BaseShopBlock.FACING);
            VillagerSettings villager = packet.villagerSettings();

            if (villager.npcEnabled()) {
                boolean isValid = ShopVisualPlacementValidator.validate(level, packet.pos(), facing)
                        .result() == VisualNpcPlacementResult.OK;
                if (!isValid) {
                    villager = villager.withNpcEnabled(false);
                    player.sendSystemMessage(Component.translatable("gui.marketblocks.visuals.error.space_blocked")
                            .withStyle(ChatFormatting.RED));
                }
            }

            AccessSettings incomingAccess = packet.accessSettings();
            AccessSettings existingAccess = blockEntity.getSettingsManager().getAccessSettings();
            boolean isPrimaryOwner = blockEntity.getAccessManager().isPrimaryOwner(player);
            boolean isAdminMode = player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
                    && MarketplaceManager.get().isEditModeEnabled(player);

            boolean newAdminShopEnabled = isAdminMode ? incomingAccess.adminShopEnabled() : existingAccess.adminShopEnabled();

            UUID newOwnerId;
            String newOwnerName;
            Map<UUID, String> newAdditionalOwners;
            AccessMode newAccessMode;
            Map<UUID, String> newAccessList;

            if (newAdminShopEnabled) {
                newOwnerId = null;
                newOwnerName = "";
                newAdditionalOwners = Map.of();
                newAccessMode = incomingAccess.accessMode();
                newAccessList = Map.of();
            } else if (existingAccess.adminShopEnabled()) {
                newOwnerId = player.getUUID();
                newOwnerName = player.getName().getString();
                newAdditionalOwners = Map.of();
                newAccessMode = incomingAccess.accessMode();
                newAccessList = incomingAccess.accessList();
            } else {
                newOwnerId = existingAccess.ownerId();
                newOwnerName = existingAccess.ownerName();
                newAdditionalOwners = existingAccess.additionalOwners();
                newAccessMode = existingAccess.accessMode();
                newAccessList = existingAccess.accessList();

                if (isPrimaryOwner) {
                    newAdditionalOwners = incomingAccess.additionalOwners();
                    newAccessMode = incomingAccess.accessMode();
                    newAccessList = incomingAccess.accessList();

                    int maxOwners = SingleOfferConfig.MAX_CO_OWNERS_PER_SHOP.get();
                    if (newAdditionalOwners.size() > maxOwners) {
                        Map<UUID, String> truncated = new HashMap<>();
                        int count = 0;
                        for (var entry : newAdditionalOwners.entrySet()) {
                            if (count >= maxOwners) {
                                break;
                            }
                            truncated.put(entry.getKey(), entry.getValue());
                            count++;
                        }
                        newAdditionalOwners = truncated;
                    }
                }
            }

            blockEntity.updateSettingsBatch(
                    packet.ioSettings(),
                    packet.generalSettings(),
                    villager,
                    packet.offerItemSettings(),
                    new AccessSettings(newAdminShopEnabled, newOwnerId, newOwnerName, newAdditionalOwners, newAccessMode, newAccessList),
                    packet.notificationSettings());

            if (newAdminShopEnabled) {
                RegistriesInit.SHOP_ADMIN_MODE_TRIGGER.get().trigger(player);
            }
            if (villager.npcEnabled()) {
                RegistriesInit.SHOP_NPC_TRIGGER.get().trigger(player);
            }
            if (!newAdditionalOwners.isEmpty()) {
                RegistriesInit.SHOP_CO_OWNER_TRIGGER.get().trigger(player);
            }
            if (villager.npcEnabled() && (!villager.npcName().isEmpty() || villager.usePlayerSkin())) {
                RegistriesInit.SHOP_NPC_CUSTOMIZE_TRIGGER.get().trigger(player);
            }
            if (packet.generalSettings().emitRedstone()
                    || packet.ioSettings().redstoneControl() != IoRedstoneControl.IGNORED) {
                RegistriesInit.SHOP_REDSTONE_TRIGGER.get().trigger(player);
            }
            if (packet.ioSettings().autoIo()) {
                RegistriesInit.SHOP_AUTO_IO_TRIGGER.get().trigger(player);
            }
        });
    }
}
