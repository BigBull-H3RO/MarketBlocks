package de.bigbull.marketblocks.feature.singleoffer.entity;

import de.bigbull.marketblocks.compat.journeymap.JourneyMapCompat;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.data.DemandPricing;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceRuntimeMath;
import de.bigbull.marketblocks.feature.marketplace.data.OfferLimit;
import de.bigbull.marketblocks.feature.singleoffer.SideMode;
import de.bigbull.marketblocks.feature.singleoffer.block.BaseShopBlock;
import de.bigbull.marketblocks.feature.singleoffer.block.TradeStandBlock;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.GeneralSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoRedstoneControl;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.NotificationSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.OfferItemSettings;
import de.bigbull.marketblocks.feature.singleoffer.settings.VillagerSettings;
import de.bigbull.marketblocks.feature.visual.npc.IVisualShopNPC;
import de.bigbull.marketblocks.platform.Services;
import de.bigbull.marketblocks.platform.inventory.CommonItemStackHandler;
import de.bigbull.marketblocks.platform.inventory.ICommonItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Block entity backing single-offer shop blocks (Trade Stand and Market Crate).
 */
public class SingleOfferShopBlockEntity extends BlockEntity implements MenuProvider, IVisualShopNPC {
    private static final double MAX_PLAYER_DISTANCE_SQUARED = 64.0;
    private static final String NBT_HAS_OFFER = "HasOffer";
    private static final String KEY_PAYMENT1 = "OfferPayment1";
    private static final String KEY_PAYMENT2 = "OfferPayment2";
    private static final String KEY_RESULT = "OfferResult";
    private static final String NBT_TOTAL_SALES = "TotalSales";
    private static final String NBT_SALE_PERCENT = "SalePercent";
    private static final String NBT_SALE_END_TIMESTAMP = "SaleEndTimestamp";
    private static final String NBT_SALE_ACTIVE = "SaleActive";
    private static final String NBT_SHOP_ID = "ShopId";

    private static final String HANDLER_INPUT = "InputInventory";
    private static final String HANDLER_OUTPUT = "OutputInventory";
    private static final String HANDLER_PAYMENT = "PaymentSlots";
    private static final String HANDLER_OFFER = "OfferSlot";

    public static final int OWNER_FLAG = 4;
    public static final int PRIMARY_OWNER_FLAG = 8;
    public static final int OPERATOR_FLAG = 16;
    public static final int GLOBAL_ADMIN_MODE_FLAG = 32;
    public static final int CAN_BUY_FLAG = 64;
    public static final int CLOSED_FLAG = 128;
    public static final int CAN_MANAGE_OFFER_FLAG = 256;
    public static final int SHOP_LIMIT_REACHED_FLAG = 512;

    public static final int ECONOMY_DATA_COUNT = 8;
    public static final int ECONOMY_FLAG_BLOCKED = 1;
    public static final int ECONOMY_FLAG_DAILY_EMPTY = 2;
    public static final int ECONOMY_FLAG_STOCK_EMPTY = 4;
    public static final int ECONOMY_FLAG_HAS_RESTOCK = 8;
    public static final int ECONOMY_FLAG_SYNCED = 16;

    private ItemStack offerPayment1 = ItemStack.EMPTY;
    private ItemStack offerPayment2 = ItemStack.EMPTY;
    private ItemStack offerResult = ItemStack.EMPTY;
    private boolean hasOffer = false;
    private int totalSales = 0;
    private Double salePercent = null;
    private long saleEndGameTick = 0L;
    private boolean saleActiveClient = false;
    private String shopId = "";

    private transient boolean lastDirectoryOutOfStock = false;

    private final ShopInventoryManager inventoryManager = new ShopInventoryManager(this);
    private final ShopSettingsManager settingsManager = new ShopSettingsManager(this);
    private final ShopVisualManager visualManager = new ShopVisualManager(this);
    private final ShopAccessManager accessManager = new ShopAccessManager(this);
    private final ShopRedstoneManager redstoneManager = new ShopRedstoneManager(this);
    private final ShopEconomyManager economyManager = new ShopEconomyManager(this);

    public ShopInventoryManager getInventoryManager() {
        return inventoryManager;
    }

    public ShopAccessManager getAccessManager() {
        return accessManager;
    }

    public ShopSettingsManager getSettingsManager() {
        return settingsManager;
    }

    public ShopEconomyManager getEconomyManager() {
        return economyManager;
    }

    private class TrackedCommonItemStackHandler extends CommonItemStackHandler {
        TrackedCommonItemStackHandler(int size) {
            super(size);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (isAdminShopEnabled()) {
                return false;
            }
            if (!hasOffer) {
                return false;
            }
            ItemStack expectedItem = getOfferResult();
            if (expectedItem.isEmpty()) {
                return false;
            }
            return ItemStack.isSameItemSameComponents(stack, expectedItem);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            boolean wasAvailable = hasOffer && !offerHandler.getStackInSlot(0).isEmpty();
            updateOfferSlot();
            boolean isAvailable = hasOffer && !offerHandler.getStackInSlot(0).isEmpty();
            if (wasAvailable != isAvailable) {
                sync();
            }
            needsOfferRefresh = true;
        }
    }

    private final CommonItemStackHandler inputHandler = new TrackedCommonItemStackHandler(12);

    private final CommonItemStackHandler outputHandler = new CommonItemStackHandler(12) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            updateOfferSlot();
            needsOfferRefresh = true;
        }
    };

    private final CommonItemStackHandler paymentHandler = new CommonItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            boolean wasAvailable = hasOffer && !offerHandler.getStackInSlot(0).isEmpty();
            updateOfferSlot();
            boolean isAvailable = hasOffer && !offerHandler.getStackInSlot(0).isEmpty();
            if (wasAvailable != isAvailable) {
                sync();
            }
            needsOfferRefresh = true;
            visualManager.handlePaymentFeedbackChange(slot, paymentHandler);
        }
    };

    private final CommonItemStackHandler offerHandler = new CommonItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            boolean offerActive = hasOffer();

            if (offerActive) {
                ItemStack currentOffer = getOfferResult();
                if (currentOffer.isEmpty())
                    return ItemStack.EMPTY;

                if (amount < currentOffer.getCount()) {
                    return ItemStack.EMPTY;
                }
            }

            if (simulate) {
                return super.extractItem(slot, amount, true);
            }

            if (offerActive) {
                if (!isReadyToPurchase()) {
                    updateOfferSlot();
                    return ItemStack.EMPTY;
                }
            }

            ItemStack result = super.extractItem(slot, amount, false);

            if (offerActive && !result.isEmpty()) {
                processPurchase();
            }

            return result;
        }
    };

    private final Map<String, CommonItemStackHandler> handlerMap = Map.of(
            HANDLER_INPUT, inputHandler,
            HANDLER_OUTPUT, outputHandler,
            HANDLER_PAYMENT, paymentHandler,
            HANDLER_OFFER, offerHandler);

    private final ICommonItemHandler inputOnly = new SidedWrapper(inputHandler, false,
            () -> this.canProcessIo(SideMode.INPUT));
    private final ICommonItemHandler outputOnly = new SidedWrapper(outputHandler, true,
            () -> this.canProcessIo(SideMode.OUTPUT));

    public boolean canProcessIo(SideMode mode) {
        IoSettings io = getIoSettings();
        if (!io.allowIo())
            return false;

        IoRedstoneControl rc = io.redstoneControl();
        if (rc == IoRedstoneControl.REQUIRE_SIGNAL)
            return redstoneManager.isPoweredByRedstone();
        if (rc == IoRedstoneControl.REQUIRE_NO_SIGNAL)
            return !redstoneManager.isPoweredByRedstone();
        return true;
    }

    private final OfferManager offerManager = new OfferManager(this);

    private int tickCounter = 0;
    private boolean needsPostLoadInit = true;
    private boolean needsOfferRefresh = false;

    private long lastOutOfStockNotifyTime = -1;
    private long lastOutputFullNotifyTime = -1;

    public SingleOfferShopBlockEntity(BlockPos pos, BlockState state) {
        super(RegistriesInit.SINGLE_OFFER_SHOP_BLOCK_ENTITY.get(), pos, state);
    }

    record SidedWrapper(ICommonItemHandler backing, boolean extractOnly, Supplier<Boolean> isActive) implements ICommonItemHandler {
        @Override
        public int getSlots() {
            return backing.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return backing.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (extractOnly || !isActive.get()) {
                return stack;
            }
            return backing.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!extractOnly || !isActive.get()) {
                return ItemStack.EMPTY;
            }
            return backing.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return backing.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !extractOnly && isActive.get() && backing.isItemValid(slot, stack);
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (!extractOnly && isActive.get()) {
                backing.setStackInSlot(slot, stack);
            }
        }
    }

    public void updateShopDirectory() {
        if (level instanceof ServerLevel serverLevel) {
            ShopDirectorySavedData data = ShopDirectorySavedData.get(serverLevel);
            GlobalPos globalPos = GlobalPos.of(serverLevel.dimension(), getBlockPos());

            boolean currentOutOfStock = hasOffer()
                    && (isAdminShopEnabled() ? !hasAdminVirtualStock() : !offerManager.hasResultItemInInput(false));
            boolean currentOutputFull = !isAdminShopEnabled() && settingsManager.isOutputFull();
            this.lastDirectoryOutOfStock = currentOutOfStock;

            String oldId = this.shopId;
            UUID dirOwnerUUID = isAdminShopEnabled() ? null : getOwnerId();
            String dirOwnerName = isAdminShopEnabled() ? "" : getOwnerName();
            boolean saleActive = isSaleActive();
            Double dirSalePercent = saleActive ? this.salePercent : null;
            long dirSaleEndTick = saleActive ? this.saleEndGameTick : 0L;
            this.shopId = data.registerOrUpdateShop(globalPos, dirOwnerUUID, dirOwnerName, getShopName(),
                    getGeneralSettings().isClosed(), settingsManager.getShopCategory(), getOfferPayment1(),
                    getOfferPayment2(), getBaseOfferPayment1(), getBaseOfferPayment2(), getOfferResult(),
                    totalSales, isAdminShopEnabled(), currentOutOfStock, currentOutputFull, this.shopId,
                    dirSalePercent, dirSaleEndTick);
            if (!Objects.equals(oldId, this.shopId)) {
                setChanged();
                sync();
            }
        }
    }

    public String getShopId() {
        if ((shopId == null || shopId.isEmpty()) && level instanceof ServerLevel) {
            updateShopDirectory();
        }
        return shopId != null ? shopId : "";
    }

    public void setShopId(String shopId) {
        this.shopId = shopId != null ? shopId : "";
    }

    @Override
    public Component getDisplayName() {
        String customName = getShopName();
        if (customName != null && !customName.isEmpty()) {
            return Component.literal(customName);
        }
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        applyPendingEconomyResets();
        return new SingleOfferShopMenu(containerId, playerInventory, this);
    }

    public CommonItemStackHandler getInputHandler() {
        return inputHandler;
    }

    public CommonItemStackHandler getOutputHandler() {
        return outputHandler;
    }

    public CommonItemStackHandler getPaymentHandler() {
        return paymentHandler;
    }

    public CommonItemStackHandler getOfferHandler() {
        return offerHandler;
    }

    public OfferManager getOfferManager() {
        return offerManager;
    }

    public ICommonItemHandler getInputOnly() {
        return inputOnly;
    }

    public ICommonItemHandler getOutputOnly() {
        return outputOnly;
    }

    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
            level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        }
    }

    public void updateNeighborCache() {
        inventoryManager.updateNeighborCache();
    }

    public boolean stillValid(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(
                worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5) <= MAX_PLAYER_DISTANCE_SQUARED;
    }

    public void setOwner(Player player) {
        accessManager.setOwner(player);
    }

    public Set<UUID> getOwners() {
        return accessManager.getOwners();
    }

    public Map<UUID, String> getAdditionalOwners() {
        return accessManager.getAdditionalOwners();
    }

    public boolean isOwner(Player player) {
        return accessManager.isOwner(player);
    }

    public boolean canPlayerBuy(Player player) {
        return accessManager.canPlayerBuy(player);
    }

    public boolean canPlayerBuyByUUID(UUID uuid) {
        return accessManager.canPlayerBuyByUUID(uuid);
    }

    public boolean isPrimaryOwner(Player player) {
        return accessManager.isPrimaryOwner(player);
    }

    public UUID getOwnerId() {
        return accessManager.getOwnerId();
    }

    public String getOwnerName() {
        return accessManager.getOwnerName();
    }

    public void beginPurchaseContext(@Nullable Player player) {
        accessManager.beginPurchaseContext(player);
    }

    public void clearPurchaseContext() {
        accessManager.clearPurchaseContext();
    }

    public NotificationSettings getNotificationSettings() {
        return settingsManager.getNotificationSettings();
    }

    public void setNotificationSettings(NotificationSettings settings, boolean sync) {
        settingsManager.setNotificationSettings(settings, sync);
    }

    public boolean isAdminShopEnabled() {
        return settingsManager.isAdminShopEnabled();
    }

    public AccessSettings getAccessSettings() {
        return settingsManager.getAccessSettings();
    }

    public void setAccessSettings(AccessSettings accessSettings, boolean sync) {
        boolean oldAdminShop = isAdminShopEnabled();
        settingsManager.setAccessSettings(accessSettings, sync);
        if (oldAdminShop != accessSettings.adminShopEnabled()) {
            runEconomyUpkeepIfServer();
            needsOfferRefresh = true;
            updateOfferSlot(false);
        }
    }

    public IoSettings getIoSettings() {
        return settingsManager.getIoSettings();
    }

    public void setIoSettings(IoSettings ioSettings, boolean sync) {
        settingsManager.setIoSettings(ioSettings, sync);
    }

    public SideMode getMode(Direction absoluteDir) {
        return settingsManager.getIoSettings().getMode(absoluteDir, getBlockState().getValue(BaseShopBlock.FACING));
    }

    public void updateSettingsBatch(IoSettings io,
            GeneralSettings general,
            VillagerSettings villager,
            OfferItemSettings offerItem,
            AccessSettings access,
            NotificationSettings notifications) {

        boolean oldAdminShop = isAdminShopEnabled();

        settingsManager.setIoSettings(io, false);
        settingsManager.setGeneralSettings(general, false);
        settingsManager.setVillagerSettings(villager, false);
        settingsManager.setOfferItemSettings(offerItem, false);
        settingsManager.setAccessSettings(access, false);
        settingsManager.setNotificationSettings(notifications, false);

        if (oldAdminShop != access.adminShopEnabled()) {
            runEconomyUpkeepIfServer();
            needsOfferRefresh = true;
            updateOfferSlot(false);
        }

        setChanged();
        sync();
        updateNeighborCache();

        if (level != null && !level.isClientSide()) {
            updateShopDirectory();
        }
    }

    public long getLastOutOfStockNotifyTime() {
        return lastOutOfStockNotifyTime;
    }

    public void setLastOutOfStockNotifyTime(long time) {
        this.lastOutOfStockNotifyTime = time;
    }

    public long getLastOutputFullNotifyTime() {
        return lastOutputFullNotifyTime;
    }

    public void setLastOutputFullNotifyTime(long time) {
        this.lastOutputFullNotifyTime = time;
    }

    public boolean isClosed() {
        return getGeneralSettings().isClosed();
    }

    public GeneralSettings getGeneralSettings() {
        return settingsManager.getGeneralSettings();
    }

    public void setGeneralSettings(GeneralSettings settings, boolean sync) {
        settingsManager.setGeneralSettings(settings, sync);
    }

    public String getShopName() {
        return settingsManager.getShopName();
    }

    public boolean isEmitRedstone() {
        return settingsManager.isEmitRedstone();
    }

    public boolean isPurchaseXpFeedbackSound() {
        return settingsManager.isPurchaseXpFeedbackSound();
    }

    public VillagerSettings getVillagerSettings() {
        return settingsManager.getVillagerSettings();
    }

    public void setVillagerSettings(VillagerSettings settings, boolean sync) {
        settingsManager.setVillagerSettings(settings, sync);
    }

    public OfferItemSettings getOfferItemSettings() {
        return settingsManager.getOfferItemSettings();
    }

    public void setOfferItemSettings(OfferItemSettings settings, boolean sync) {
        settingsManager.setOfferItemSettings(settings, sync);
    }

    public int getSettingsVersion() {
        return settingsManager.getSettingsVersion();
    }

    @ApiStatus.Internal
    public void triggerNpcAnimationEvent(byte event) {
        visualManager.triggerNpcAnimationEvent(event);
    }

    public void invalidateCapabilitiesAndNeighbor(Direction dir) {
        redstoneManager.invalidateCapabilitiesAndNeighbor(dir);
    }

    public void createOffer(ItemStack payment1, ItemStack payment2, ItemStack result) {
        ItemStack normalizedPayment1 = payment1 == null ? ItemStack.EMPTY : payment1.copy();
        ItemStack normalizedPayment2 = payment2 == null ? ItemStack.EMPTY : payment2.copy();
        if (normalizedPayment1.isEmpty() && !normalizedPayment2.isEmpty()) {
            normalizedPayment1 = normalizedPayment2;
            normalizedPayment2 = ItemStack.EMPTY;
        }

        this.offerPayment1 = normalizedPayment1;
        this.offerPayment2 = normalizedPayment2;
        this.offerResult = result == null ? ItemStack.EMPTY : result.copy();
        this.hasOffer = true;
        economyManager.resetRuntimeState();
        runEconomyUpkeepIfServer();
        sync();
        needsOfferRefresh = true;
    }

    public void clearOffer() {
        offerPayment1 = ItemStack.EMPTY;
        offerPayment2 = ItemStack.EMPTY;
        offerResult = ItemStack.EMPTY;
        this.hasOffer = false;
        this.offerHandler.setStackInSlot(0, ItemStack.EMPTY);
        economyManager.resetRuntimeState();
        sync();
        needsOfferRefresh = true;
    }

    public boolean hasOffer() {
        return hasOffer;
    }

    public void setHasOfferClient(boolean hasOffer) {
        this.hasOffer = hasOffer;
    }

    public @Nullable Double getSalePercent() {
        return salePercent;
    }

    public long getSaleEndGameTick() {
        return saleEndGameTick;
    }

    public OfferLimit getOfferLimit() {
        return economyManager.getOfferLimit();
    }

    public boolean isGlobalDailyLimit() {
        return economyManager.isGlobalDailyLimit();
    }

    public DemandPricing getDemandPricing() {
        return economyManager.getDemandPricing();
    }

    public boolean hasAdminVirtualStock() {
        return economyManager.hasVirtualStock();
    }

    public boolean runEconomyUpkeepIfServer() {
        if (level == null || level.isClientSide() || !isAdminShopEnabled() || !hasOffer) {
            return false;
        }
        boolean resetChanged = applyPendingEconomyResets();
        boolean changed = economyManager.applyRuntimeUpkeep(level.getGameTime(), ShopEconomyManager.currentDay(level), false);
        if (changed) {
            setChanged();
        }
        return resetChanged || changed;
    }

    public boolean applyPendingEconomyResets() {
        if (!(level instanceof ServerLevel serverLevel) || !isAdminShopEnabled()) {
            return false;
        }
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(serverLevel);
        boolean changed = economyManager.applyPendingResets(
                directory, ShopEconomyManager.currentDay(serverLevel), GlobalPos.of(serverLevel.dimension(), worldPosition));
        if (changed) {
            setChanged();
            updateOfferSlot(false);
            sync();
            updateShopDirectory();
        }
        return changed;
    }

    public void resetAdminDailyLimits(long dailySeq) {
        if (!(level instanceof ServerLevel serverLevel) || !isAdminShopEnabled()) {
            return;
        }
        economyManager.resetDailyLimits(dailySeq, ShopEconomyManager.currentDay(serverLevel));
        setChanged();
        updateOfferSlot(false);
        sync();
        updateShopDirectory();
    }

    public void resetAdminDailyLimitsForPlayer(UUID playerId, long playerSeq) {
        if (!(level instanceof ServerLevel) || !isAdminShopEnabled()) {
            return;
        }
        economyManager.resetDailyLimitsForPlayer(playerId, playerSeq);
        setChanged();
        updateOfferSlot(false);
        sync();
        updateShopDirectory();
    }

    public void resetAdminStockLimits(long stockSeq) {
        if (!(level instanceof ServerLevel) || !isAdminShopEnabled()) {
            return;
        }
        economyManager.resetStockLimits(stockSeq);
        setChanged();
        updateOfferSlot(false);
        sync();
        updateShopDirectory();
    }

    public void resetAllAdminLimits(long dailySeq, long stockSeq) {
        if (!(level instanceof ServerLevel serverLevel) || !isAdminShopEnabled()) {
            return;
        }
        economyManager.resetDailyLimits(dailySeq, ShopEconomyManager.currentDay(serverLevel));
        economyManager.resetStockLimits(stockSeq);
        setChanged();
        updateOfferSlot(false);
        sync();
        updateShopDirectory();
    }

    public void updateEconomyLimits(OfferLimit limit, boolean globalDailyLimit) {
        long gameTime = level != null ? level.getGameTime() : 0L;
        economyManager.updateLimits(limit, globalDailyLimit, gameTime, ShopEconomyManager.currentDay(level));
        setChanged();
        updateOfferSlot(false);
        if (level != null && !level.isClientSide()) {
            sync();
            updateShopDirectory();
        }
    }

    public void updateEconomyPricing(DemandPricing pricing) {
        long gameTime = level != null ? level.getGameTime() : 0L;
        economyManager.updatePricing(pricing, gameTime, ShopEconomyManager.currentDay(level));
        setChanged();
        updateOfferSlot(false);
        if (level != null && !level.isClientSide()) {
            sync();
            updateShopDirectory();
        }
    }

    public void recordEconomyPurchase(@Nullable UUID buyerId, int amount, boolean isPlayer) {
        long gameTime = level != null ? level.getGameTime() : 0L;
        economyManager.recordPurchase(buyerId, amount, gameTime, ShopEconomyManager.currentDay(level), isPlayer);
        setChanged();
    }

    public boolean isSaleActive() {
        if (!Config.ENABLE_SALES.get() || !isAdminShopEnabled() || salePercent == null) {
            return false;
        }
        if (level != null && level.isClientSide()) {
            return saleActiveClient;
        }
        if (saleEndGameTick > 0L && level != null && level.getGameTime() >= saleEndGameTick) {
            long expiredEndTick = saleEndGameTick;
            salePercent = null;
            saleEndGameTick = 0L;
            economyManager.onSaleEnded(level.getGameTime(), ShopEconomyManager.currentDay(level), expiredEndTick);
            economyManager.markDemandMultiplierSynced();
            updateOfferSlot(false);
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            updateShopDirectory();
            return false;
        }
        return true;
    }

    public void setSale(Double salePercent, long durationTicks) {
        long gameTime = level != null ? level.getGameTime() : 0L;
        long day = ShopEconomyManager.currentDay(level);
        boolean wasSaleActive = this.salePercent != null
                && (this.saleEndGameTick <= 0L || level == null || gameTime < this.saleEndGameTick);
        if (this.salePercent != null && this.saleEndGameTick > 0L && level != null && gameTime >= this.saleEndGameTick) {
            long expiredEndTick = this.saleEndGameTick;
            this.salePercent = null;
            this.saleEndGameTick = 0L;
            economyManager.onSaleEnded(gameTime, day, expiredEndTick);
            wasSaleActive = false;
        }

        if (salePercent != null) {
            economyManager.onSaleStarted(gameTime, day, wasSaleActive);
            this.salePercent = MarketplaceRuntimeMath.clampSalePercent(salePercent);
            this.saleEndGameTick = durationTicks > 0 && level != null ? gameTime + durationTicks : 0L;
        } else {
            this.salePercent = null;
            this.saleEndGameTick = 0L;
            if (wasSaleActive) {
                economyManager.onSaleEnded(gameTime, day, gameTime);
            }
        }
        economyManager.markDemandMultiplierSynced();
        updateOfferSlot(false);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        updateShopDirectory();
    }

    public void clearSale() {
        setSale(null, 0L);
    }

    public ItemStack getBaseOfferPayment1() {
        return offerPayment1;
    }

    public ItemStack getBaseOfferPayment2() {
        return offerPayment2;
    }

    public ItemStack getOfferPayment1() {
        return applyPriceModifiersToPayment(offerPayment1);
    }

    public ItemStack getOfferPayment2() {
        return applyPriceModifiersToPayment(offerPayment2);
    }

    private ItemStack applyPriceModifiersToPayment(ItemStack payment) {
        if (!isAdminShopEnabled() || payment.isEmpty()) {
            return payment;
        }
        double multiplier = economyManager.getEffectivePriceMultiplier();
        if (Math.abs(multiplier - 1.0d) < 0.0001d) {
            return payment;
        }
        ItemStack adjusted = payment.copy();
        adjusted.setCount(MarketplaceRuntimeMath.scalePaymentCount(payment.getCount(), multiplier));
        return adjusted;
    }

    public ItemStack getOfferResult() {
        return offerResult;
    }

    public void incrementVisualPurchaseCounter(int amount) {
        visualManager.incrementVisualPurchaseCounter(amount);
    }

    public void playPurchaseXpSound(int actualAmount) {
        visualManager.playPurchaseXpSound(actualAmount);
    }

    public void triggerRedstonePulse() {
        redstoneManager.triggerRedstonePulse();
    }

    public void updateOfferSlot() {
        updateOfferSlot(false);
    }

    public void updateOfferSlot(boolean checkNeighbors) {
        if (!hasOffer) {
            return;
        }

        boolean wasOutOfStock = this.lastDirectoryOutOfStock;

        ItemStack p1 = getOfferPayment1();
        ItemStack p2 = getOfferPayment2();
        boolean stockAvailable = isAdminShopEnabled()
                ? hasAdminVirtualStock()
                : offerManager.hasResultItemInInput(checkNeighbors);
        boolean outputReady = isAdminShopEnabled() || (!isOutputFull() && inventoryManager.hasOutputSpace(p1, p2));
        if (offerManager.canAfford() && stockAvailable && outputReady) {
            if (offerHandler.getStackInSlot(0).isEmpty()) {
                offerHandler.setStackInSlot(0, getOfferResult().copy());
            }
        } else {
            offerHandler.setStackInSlot(0, ItemStack.EMPTY);
        }

        boolean currentOutOfStock = isAdminShopEnabled()
                ? !hasAdminVirtualStock()
                : !offerManager.hasResultItemInInput(false);
        if (currentOutOfStock != wasOutOfStock) {
            if (level != null && !level.isClientSide()) {
                updateShopDirectory();
            }
        }
    }

    public boolean hasResultItemInInput(boolean checkNeighbors) {
        return offerManager.hasResultItemInInput(checkNeighbors);
    }

    private boolean isReadyToPurchase() {
        if (getGeneralSettings().isClosed())
            return false;
        if (accessManager.purchaseContextBuyerId != null) {
            if (!canPlayerBuyByUUID(accessManager.purchaseContextBuyerId))
                return false;
        }
        if (isAdminShopEnabled()) {
            runEconomyUpkeepIfServer();
        }
        ItemStack p1 = getOfferPayment1();
        ItemStack p2 = getOfferPayment2();
        boolean stockReady = isAdminShopEnabled()
                ? economyManager.getRemainingPurchases(accessManager.purchaseContextBuyerId) > 0
                : offerManager.hasResultItemInInput(false);
        boolean outputReady = isAdminShopEnabled() || (!isOutputFull() && inventoryManager.hasOutputSpace(p1, p2));
        return hasOffer && offerManager.canAfford() && stockReady && outputReady;
    }

    public int getAnalogSignal(Direction readSide) {
        return redstoneManager.getAnalogSignal(readSide);
    }

    public void processPurchase() {
        offerManager.processBulkPurchase(1, accessManager.purchaseContextPlayer, false);
    }

    public int processBulkPurchase(int maxAmount, @Nullable Player buyer, boolean shiftPurchase) {
        return offerManager.processBulkPurchase(maxAmount, buyer, shiftPurchase);
    }

    public boolean isOutputAlmostFull() {
        return settingsManager.isOutputAlmostFull();
    }

    public boolean isOutputFull() {
        return settingsManager.isOutputFull();
    }

    public boolean isOutputSpaceMissing() {
        if (isAdminShopEnabled()) {
            return false;
        }
        if (!offerManager.hasResultItemInInput(false)) {
            return false;
        }
        ItemStack p1 = getOfferPayment1();
        ItemStack p2 = getOfferPayment2();
        return !inventoryManager.hasOutputSpace(p1, p2);
    }

    public void updateOutputFullness() {
        inventoryManager.updateOutputFullness();
    }

    public boolean isOfferAvailable() {
        return hasOffer && !offerHandler.getStackInSlot(0).isEmpty();
    }

    public ContainerData createMenuFlags(Player player) {
        return accessManager.createMenuFlags(player);
    }

    public ContainerData createEconomyViewData(Player player) {
        if (level == null || level.isClientSide()) {
            return new SimpleContainerData(ECONOMY_DATA_COUNT);
        }
        final UUID playerId = player != null ? player.getUUID() : null;
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (!isAdminShopEnabled() || !hasOffer) {
                    return switch (index) {
                        case 0, 1, 2, 3, 4, 5 -> 0xFFFF;
                        case 6 -> 100;
                        case 7 -> ECONOMY_FLAG_SYNCED;
                        default -> 0;
                    };
                }
                runEconomyUpkeepIfServer();
                long gameTime = level != null ? level.getGameTime() : 0L;
                return switch (index) {
                    case 0 -> economyManager.getRemainingDaily(playerId) & 0xFFFF;
                    case 1 -> (economyManager.getRemainingDaily(playerId) >>> 16) & 0xFFFF;
                    case 2 -> economyManager.getRemainingStock() & 0xFFFF;
                    case 3 -> (economyManager.getRemainingStock() >>> 16) & 0xFFFF;
                    case 4 -> economyManager.getSecondsUntilRestock(gameTime) & 0xFFFF;
                    case 5 -> (economyManager.getSecondsUntilRestock(gameTime) >>> 16) & 0xFFFF;
                    case 6 -> Mth.clamp((int) Math.round(economyManager.getEffectivePriceMultiplier() * 100.0d), 1, 32767);
                    case 7 -> {
                        int flags = ECONOMY_FLAG_SYNCED;
                        int remainingDaily = economyManager.getRemainingDaily(playerId);
                        int remainingStock = economyManager.getRemainingStock();
                        int restockSeconds = economyManager.getSecondsUntilRestock(gameTime);
                        if (economyManager.getRemainingPurchases(playerId) <= 0) {
                            flags |= ECONOMY_FLAG_BLOCKED;
                        }
                        if (remainingDaily == 0) {
                            flags |= ECONOMY_FLAG_DAILY_EMPTY;
                        }
                        if (remainingStock == 0) {
                            flags |= ECONOMY_FLAG_STOCK_EMPTY;
                        }
                        if (restockSeconds >= 0) {
                            flags |= ECONOMY_FLAG_HAS_RESTOCK;
                        }
                        yield flags;
                    }
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return ECONOMY_DATA_COUNT;
            }
        };
    }

    private void dropItems(Level level, BlockPos pos, CommonItemStackHandler handler) {
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
    }
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.dropContents(this.level, pos);
            if (this.level instanceof ServerLevel serverLevel) {
                ShopDirectorySavedData data = ShopDirectorySavedData.get(serverLevel);
                GlobalPos globalPos = GlobalPos.of(serverLevel.dimension(), pos);
                data.unregisterShop(globalPos);
            }
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        dropItems(level, pos, inputHandler);
        dropItems(level, pos, outputHandler);
        dropItems(level, pos, paymentHandler);
        if (!hasOffer) {
            dropItems(level, pos, offerHandler);
        }
    }

    public void invalidateAdjacentCapabilities() {
        redstoneManager.invalidateAdjacentCapabilities();
    }

    public void invalidateActiveIoNeighbors() {
        redstoneManager.invalidateActiveIoNeighbors();
    }

    private static final int OFFER_UPDATE_INTERVAL = 5;

    public static void tick(Level level, BlockPos pos, BlockState state, SingleOfferShopBlockEntity be) {
        if (be.needsPostLoadInit) {
            be.needsPostLoadInit = false;
            if (level.isClientSide()) {
                JourneyMapCompat.addShopMarker(be);
                return;
            } else {
                if (state.is(RegistriesInit.TRADE_STAND_BLOCK.get())) {
                    TradeStandBlock.ensureTopBlock(level, pos);
                }
                be.updateNeighborCache();
                be.invalidateActiveIoNeighbors();
                Services.PLATFORM.invalidateCapabilities(level, pos);
                be.runEconomyUpkeepIfServer();
                be.updateOfferSlot(false);
                be.updateShopDirectory();
                be.sync();
            }
        }

        if (level.isClientSide()) {
            return;
        }

        be.tickCounter++;
        boolean chestExtensionEnabled = SingleOfferConfig.ENABLE_CHEST_EXTENSION.get();

        if (be.tickCounter % OFFER_UPDATE_INTERVAL == 0) {
            if (be.needsOfferRefresh) {
                be.updateOfferSlot(false);
                be.needsOfferRefresh = false;
                be.sync();
            }
            be.updateOutputFullness();
        }

        if (be.tickCounter % 20 == 0 && be.isAdminShopEnabled() && be.hasOffer) {
            be.applyPendingEconomyResets();
            boolean prevStock = be.hasAdminVirtualStock();
            int prevP1 = be.getOfferPayment1().getCount();
            int prevP2 = be.getOfferPayment2().getCount();
            double lastSyncedMult = be.economyManager.getSyncedDemandMultiplier();
            long prevResetDay = be.economyManager.getLastDailyResetDay();
            be.isSaleActive();
            boolean changed = be.economyManager.applyRuntimeUpkeep(level.getGameTime(), ShopEconomyManager.currentDay(level), false);
            if (changed) {
                be.setChanged();
            }
            boolean stockChanged = be.hasAdminVirtualStock() != prevStock;
            boolean dailyReset = be.economyManager.getLastDailyResetDay() != prevResetDay;
            boolean priceChanged = be.getOfferPayment1().getCount() != prevP1
                    || be.getOfferPayment2().getCount() != prevP2
                    || (be.economyManager.hasActivePricing()
                            && Math.abs(be.economyManager.getDemandMultiplier() - lastSyncedMult) >= 0.005d);
            if (stockChanged || priceChanged || dailyReset) {
                be.economyManager.markDemandMultiplierSynced();
                be.updateOfferSlot(false);
                be.sync();
                be.updateShopDirectory();
            }
        }

        int chestInterval = SingleOfferConfig.CHEST_IO_INTERVAL.get();
        if (chestExtensionEnabled && chestInterval > 0 && be.tickCounter % chestInterval == 0) {
            if (be.getIoSettings().autoIo()) {
                if (be.canProcessIo(SideMode.INPUT)) {
                    be.inventoryManager.pullFromInputChest(be.inputHandler);
                }
                if (be.canProcessIo(SideMode.OUTPUT)) {
                    be.inventoryManager.pushToOutputChest(be.outputHandler);
                }
            }
        }

        be.offerManager.tick();
    }



    @Override
    public void setRemoved() {
        offerManager.flushPendingPurchaseNotification();
        if (level != null && level.isClientSide()) {
            JourneyMapCompat.removeShopMarker(GlobalPos.of(level.dimension(), worldPosition));
        }
        super.setRemoved();
        invalidateAdjacentCapabilities();
        if (level != null) {
            Services.PLATFORM.invalidateCapabilities(level, worldPosition);
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        this.needsPostLoadInit = true;
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        HolderLookup.Provider registries = input.lookup();
        loadOffer(input);
        loadHandlers(input, registries);
        settingsManager.load(input);
        visualManager.load(input);
        economyManager.load(input);

        totalSales = input.getIntOr(NBT_TOTAL_SALES, 0);
        shopId = input.getStringOr(NBT_SHOP_ID, "");

        salePercent = input.read(NBT_SALE_PERCENT, com.mojang.serialization.Codec.DOUBLE)
                .filter(Double::isFinite)
                .map(MarketplaceRuntimeMath::clampSalePercent)
                .orElse(null);
        saleEndGameTick = input.getLongOr(NBT_SALE_END_TIMESTAMP, 0L);
        saleActiveClient = salePercent != null && input.getBooleanOr(NBT_SALE_ACTIVE, false);

        tickCounter = 0;

        // On Fabric, ClientboundBlockEntityDataPacket routes through loadAdditional
        if (level != null && level.isClientSide()) {
            updateOfferSlot();
            visualManager.refreshPaymentFeedbackSnapshot(paymentHandler);
            JourneyMapCompat.addShopMarker(this);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        HolderLookup.Provider registries = this.level != null ? this.level.registryAccess() : null;
        if (registries != null) {
            saveHandlers(output, registries);
        }
        saveOffer(output);
        settingsManager.save(output);
        visualManager.save(output);
        economyManager.save(output);

        output.putInt(NBT_TOTAL_SALES, totalSales);

        if (shopId != null && !shopId.isEmpty()) {
            output.putString(NBT_SHOP_ID, shopId);
        }

        if (salePercent != null) {
            output.putDouble(NBT_SALE_PERCENT, salePercent);
            output.putLong(NBT_SALE_END_TIMESTAMP, saleEndGameTick);
        }
    }

    private void loadHandlers(ValueInput input, HolderLookup.Provider registries) {
        handlerMap.forEach((name, handler) -> {
            input.read(name, CompoundTag.CODEC).ifPresent(c -> handler.deserializeNBT(registries, c));
        });
    }

    private void saveHandlers(ValueOutput output, HolderLookup.Provider registries) {
        handlerMap.forEach((name, handler) -> output.store(name, CompoundTag.CODEC, handler.serializeNBT(registries)));
    }

    private void loadOffer(ValueInput input) {
        offerPayment1 = input.read(KEY_PAYMENT1, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        offerPayment2 = input.read(KEY_PAYMENT2, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        offerResult = input.read(KEY_RESULT, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        hasOffer = input.getBooleanOr(NBT_HAS_OFFER, false);
    }

    private void saveOffer(ValueOutput output) {
        if (!offerPayment1.isEmpty())
            output.store(KEY_PAYMENT1, ItemStack.OPTIONAL_CODEC, offerPayment1);
        if (!offerPayment2.isEmpty())
            output.store(KEY_PAYMENT2, ItemStack.OPTIONAL_CODEC, offerPayment2);
        if (!offerResult.isEmpty())
            output.store(KEY_RESULT, ItemStack.OPTIONAL_CODEC, offerResult);
        output.putBoolean(NBT_HAS_OFFER, hasOffer);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag, lookupProvider);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();

        tag.putBoolean(NBT_HAS_OFFER, hasOffer);
        if (hasOffer) {
            if (!offerPayment1.isEmpty())
                tag.store(KEY_PAYMENT1, ItemStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE), offerPayment1);
            if (!offerPayment2.isEmpty())
                tag.store(KEY_PAYMENT2, ItemStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE), offerPayment2);
            if (!offerResult.isEmpty())
                tag.store(KEY_RESULT, ItemStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE), offerResult);
        }

        settingsManager.save(tag);
        visualManager.save(tag);
        economyManager.saveUpdateTag(tag);

        if (salePercent != null) {
            tag.putDouble(NBT_SALE_PERCENT, salePercent);
            tag.putLong(NBT_SALE_END_TIMESTAMP, saleEndGameTick);
            tag.putBoolean(NBT_SALE_ACTIVE, isSaleActive());
        }

        if (shopId != null && !shopId.isEmpty()) {
            tag.putString(NBT_SHOP_ID, shopId);
        }

        return tag;
    }

    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        offerPayment1 = tag.read(KEY_PAYMENT1, ItemStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);
        offerPayment2 = tag.read(KEY_PAYMENT2, ItemStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);
        offerResult = tag.read(KEY_RESULT, ItemStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);
        hasOffer = tag.getBooleanOr(NBT_HAS_OFFER, false);

        salePercent = tag.read(NBT_SALE_PERCENT, com.mojang.serialization.Codec.DOUBLE)
                .filter(Double::isFinite)
                .map(MarketplaceRuntimeMath::clampSalePercent)
                .orElse(null);
        saleEndGameTick = tag.getLongOr(NBT_SALE_END_TIMESTAMP, 0L);
        saleActiveClient = salePercent != null && tag.getBooleanOr(NBT_SALE_ACTIVE, false);

        settingsManager.load(tag);
        visualManager.load(tag);
        economyManager.load(tag);

        shopId = tag.getStringOr(NBT_SHOP_ID, "");

        updateOfferSlot();
        visualManager.refreshPaymentFeedbackSnapshot(paymentHandler);
        if (level != null && level.isClientSide()) {
            JourneyMapCompat.addShopMarker(this);
        }
    }

    @Override
    public BlockPos getVisualShopPos() {
        return worldPosition;
    }

    @Override
    public Level getVisualLevel() {
        return level;
    }

    @Override
    public Direction getVisualFacing() {
        return getBlockState().hasProperty(BaseShopBlock.FACING)
                ? getBlockState().getValue(BaseShopBlock.FACING)
                : Direction.NORTH;
    }

    @Override
    public int getVisualAnimationNonce() {
        return visualManager.getVisualAnimationNonce();
    }

    @Override
    public byte getVisualAnimationEvent() {
        return visualManager.getVisualAnimationEvent();
    }

    @Override
    public int getVisualPurchaseCounter() {
        return visualManager.getVisualPurchaseCounter();
    }

    @Override
    public int getVisualPaymentSuccessCounter() {
        return visualManager.getVisualPaymentSuccessCounter();
    }

    @Override
    public int getVisualPaymentFailCounter() {
        return visualManager.getVisualPaymentFailCounter();
    }

    public void incrementTotalSales(int amount) {
        this.totalSales += amount;
        setChanged();
        if (level != null && !level.isClientSide()) {
            updateShopDirectory();
        }
    }
}
