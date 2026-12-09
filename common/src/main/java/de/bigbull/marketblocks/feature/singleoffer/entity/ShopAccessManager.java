package de.bigbull.marketblocks.feature.singleoffer.entity;

import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessMode;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Handles ownership, buyer access rules, and menu permission flags for a shop.
 */
public class ShopAccessManager {
    private final SingleOfferShopBlockEntity shop;
    @Nullable
    public Player purchaseContextPlayer;
    public UUID purchaseContextBuyerId;
    public String purchaseContextBuyerName = "";

    public ShopAccessManager(SingleOfferShopBlockEntity shop) {
        this.shop = shop;
    }

    public void setOwner(Player player) {
        shop.getSettingsManager().setAccessSettings(
                shop.getSettingsManager().getAccessSettings().withOwner(player.getUUID(), player.getName().getString()),
                true);
        if (shop.getLevel() != null && !shop.getLevel().isClientSide()) {
            shop.updateShopDirectory();
        }
    }

    public Set<UUID> getOwners() {
        Set<UUID> set = new HashSet<>();
        UUID ownerId = shop.getSettingsManager().getAccessSettings().ownerId();
        if (ownerId != null) {
            set.add(ownerId);
        }
        set.addAll(shop.getSettingsManager().getAccessSettings().additionalOwners().keySet());
        return set;
    }

    public Map<UUID, String> getAdditionalOwners() {
        return new HashMap<>(shop.getSettingsManager().getAccessSettings().additionalOwners());
    }

    private boolean isAdminEditMode(Player player) {
        return player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
                && MarketplaceManager.get().isEditModeEnabled(player);
    }

    public boolean isOwner(Player player) {
        if (player == null) {
            return false;
        }
        boolean adminEditMode = isAdminEditMode(player);
        if (shop.isAdminShopEnabled()) {
            return adminEditMode;
        }
        if (adminEditMode) {
            return true;
        }
        return isOwnerByUUID(player.getUUID());
    }

    public boolean isOwnerByUUID(UUID uuid) {
        AccessSettings acc = shop.getSettingsManager().getAccessSettings();
        return uuid.equals(acc.ownerId()) || acc.additionalOwners().containsKey(uuid);
    }

    public boolean canPlayerBuy(Player player) {
        if (player == null) {
            return !shop.getGeneralSettings().isClosed();
        }
        if (isAdminEditMode(player)) {
            return true;
        }
        return canPlayerBuyByUUID(player.getUUID());
    }

    public boolean canPlayerBuyByUUID(UUID uuid) {
        if (shop.getGeneralSettings().isClosed()) {
            return false;
        }
        if (uuid == null || isOwnerByUUID(uuid)) {
            return true;
        }
        AccessSettings acc = shop.getAccessSettings();
        if (acc.accessMode() == AccessMode.WHITELIST) {
            return acc.accessList().isEmpty() || acc.accessList().containsKey(uuid);
        }
        if (acc.accessMode() == AccessMode.BLACKLIST) {
            return !acc.accessList().containsKey(uuid);
        }
        return true;
    }

    public boolean isPrimaryOwner(Player player) {
        if (player == null) {
            return false;
        }
        boolean adminEditMode = isAdminEditMode(player);
        if (shop.isAdminShopEnabled()) {
            return adminEditMode;
        }
        if (adminEditMode) {
            return true;
        }
        return player.getUUID().equals(shop.getSettingsManager().getAccessSettings().ownerId());
    }

    public UUID getOwnerId() {
        return shop.getSettingsManager().getAccessSettings().ownerId();
    }

    public String getOwnerName() {
        return shop.getSettingsManager().getAccessSettings().ownerName();
    }

    public void beginPurchaseContext(@Nullable Player player) {
        if (player == null || player.level().isClientSide()) {
            return;
        }
        purchaseContextPlayer = player;
        purchaseContextBuyerId = player.getUUID();
        purchaseContextBuyerName = player.getGameProfile().name();
    }

    public void clearPurchaseContext() {
        purchaseContextPlayer = null;
        purchaseContextBuyerId = null;
        purchaseContextBuyerName = "";
    }

    public boolean canManageOffer(Player player) {
        if (!shop.isAdminShopEnabled() && shop.getOwnerId() == null) {
            return true;
        }
        return isOwner(player);
    }

    public ContainerData createMenuFlags(Player player) {
        return new ContainerData() {
            private int clientSyncedFlags = 0;

            @Override
            public int get(int index) {
                if (index != 0) {
                    return 0;
                }
                if (shop.getLevel() != null && shop.getLevel().isClientSide()) {
                    return clientSyncedFlags;
                }
                int flags = 0;
                if (isOwner(player))
                    flags |= SingleOfferShopBlockEntity.OWNER_FLAG;
                if (isPrimaryOwner(player))
                    flags |= SingleOfferShopBlockEntity.PRIMARY_OWNER_FLAG;
                if (player != null && player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                    flags |= SingleOfferShopBlockEntity.OPERATOR_FLAG;
                if (player != null && isAdminEditMode(player))
                    flags |= SingleOfferShopBlockEntity.GLOBAL_ADMIN_MODE_FLAG;
                if (canPlayerBuy(player))
                    flags |= SingleOfferShopBlockEntity.CAN_BUY_FLAG;
                if (shop.getGeneralSettings().isClosed())
                    flags |= SingleOfferShopBlockEntity.CLOSED_FLAG;
                if (canManageOffer(player))
                    flags |= SingleOfferShopBlockEntity.CAN_MANAGE_OFFER_FLAG;
                if (!shop.hasOffer() && player != null && !player.isCreative() && !isAdminEditMode(player)) {
                    int maxShops = SingleOfferConfig.MAX_SHOPS_PER_PLAYER.get();
                    if (maxShops >= 0 && shop.getLevel() instanceof ServerLevel serverLevel) {
                        long activeShops = ShopDirectorySavedData.get(serverLevel).getShops().stream()
                                .filter(s -> player.getUUID().equals(s.ownerUUID()) && !s.result().isEmpty())
                                .count();
                        if (activeShops >= maxShops) {
                            flags |= SingleOfferShopBlockEntity.SHOP_LIMIT_REACHED_FLAG;
                        }
                    }
                }
                return flags;
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) {
                    this.clientSyncedFlags = value;
                }
            }

            @Override
            public int getCount() {
                return 1;
            }
        };
    }
}
