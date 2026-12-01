package de.bigbull.marketblocks.feature.marketplace.data;

import de.bigbull.marketblocks.platform.Services;

import java.util.concurrent.TimeUnit;

import com.google.gson.*;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.MarketplaceConfig;
import de.bigbull.marketblocks.network.NetworkHandler;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceSyncPacket;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenu;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenuProvider;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.AtomicMoveNotSupportedException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Central management instance for the blockless marketplace.
 */
public final class MarketplaceManager {
    private static final Logger LOGGER = Constants.LOG;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
        private static final String FILE_NAME = "marketplace.json";
    private static final String EDIT_MODE_FLAG_FILE = "edit_mode.flag";
    private static final String BACKUP_FILE_SUFFIX = ".bak";
    private static final String TEMP_FILE_SUFFIX = ".tmp";
    private static final int AUTO_SAVE_TICKS = 20 * 60;
    private static final int RUNTIME_UPKEEP_INTERVAL_TICKS = 20;
    public static final int MAX_PAGE_NAME_LENGTH = 64;
    public static final int MAX_PAGES = 100;
    public static final int MAX_OFFERS_PER_PAGE = 50;

    private static final MarketplaceManager INSTANCE = new MarketplaceManager();

    public static MarketplaceManager get() {
        return INSTANCE;
    }

    private final Object lock = new Object();
    private ExecutorService ioExecutor;
    private MarketplaceData data = MarketplaceData.empty();
    private RegistryAccess registryAccess;
    private MinecraftServer server;
    private Path configFile;
    private Path editModeFile;
    private boolean dirty;
    private boolean initialized;
    private volatile boolean globalEditModeEnabled = false;
    private final java.util.Set<UUID> activeEditModePlayers = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private int ticksSinceSave;
    private int ticksSinceRuntimeUpkeep;
    private long lastRuntimeUpkeepGameTime = Long.MIN_VALUE;
    private long lastRuntimeUpkeepDay = Long.MIN_VALUE;

    private static final int BUYER_BATCH_WINDOW_TICKS = 40; // 2 seconds delay
    private static final int BUYER_MAX_BATCH_TICKS = 100;   // 5 seconds max window

    private static class PendingMarketplacePurchase {
        private final UUID playerId;
        private final Component playerDisplayName;
        private final ItemStack resultItem;
        private int totalCount;
        private int remainingTicks;
        private int totalElapsedTicks;

        public PendingMarketplacePurchase(UUID playerId, Component playerDisplayName, ItemStack resultItem, int totalCount) {
            this.playerId = playerId;
            this.playerDisplayName = playerDisplayName;
            this.resultItem = resultItem.copy();
            this.totalCount = totalCount;
            this.remainingTicks = BUYER_BATCH_WINDOW_TICKS;
            this.totalElapsedTicks = 0;
        }

        public boolean canMerge(UUID otherPlayerId, ItemStack otherItem) {
            if (!this.playerId.equals(otherPlayerId)) return false;
            return ItemStack.isSameItemSameComponents(this.resultItem, otherItem);
        }

        public void merge(int additionalCount) {
            this.totalCount += additionalCount;
            this.remainingTicks = BUYER_BATCH_WINDOW_TICKS;
        }
    }

    private final Map<UUID, PendingMarketplacePurchase> pendingBuyerPurchases = new HashMap<>();

    private MarketplaceManager() {
    }

    public void initialize(MinecraftServer server) {
        synchronized (lock) {
            if (initialized) {
                LOGGER.warn("MarketplaceManager was already initialized! Shutting down previous instance safely.");
                shutdown();
            }
            if (ioExecutor == null || ioExecutor.isShutdown()) {
                ioExecutor = Executors.newSingleThreadExecutor();
            }
            this.server = server;
            this.registryAccess = server.registryAccess();
            Path dir = server.getWorldPath(LevelResource.ROOT).resolve("marketblocks");
            this.configFile = dir.resolve(FILE_NAME);
            this.editModeFile = dir.resolve(EDIT_MODE_FLAG_FILE);
            if (!Files.exists(dir)) {
                try {
                    Files.createDirectories(dir);
                } catch (IOException e) {
                    LOGGER.error("Could not create directory {}", dir, e);
                }
            }
            if (Files.exists(this.editModeFile)) {
                try {
                    String content = Files.readString(this.editModeFile).trim();
                    this.globalEditModeEnabled = Boolean.parseBoolean(content);
                } catch (IOException e) {
                    LOGGER.error("Could not read edit mode flag file {}", this.editModeFile, e);
                }
            }
            loadFromDisk();
            initialized = true;
            ticksSinceSave = 0;
            ticksSinceRuntimeUpkeep = 0;
            resetRuntimeUpkeepMarkers();
        }
    }

    public void shutdown() {
        List<PendingMarketplacePurchase> pendingToFlush = null;
        synchronized (lock) {
            if (initialized) {
                if (!pendingBuyerPurchases.isEmpty()) {
                    pendingToFlush = new ArrayList<>(pendingBuyerPurchases.values());
                    pendingBuyerPurchases.clear();
                }
                saveNow();
                if (ioExecutor != null) {
                    ioExecutor.shutdown();
                    try {
                        if (!ioExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                            Constants.LOG.warn("Marketplace ioExecutor did not terminate in time.");
                        }
                    } catch (InterruptedException e) {
                        Constants.LOG.error("Interrupted while waiting for ioExecutor shutdown", e);
                        Thread.currentThread().interrupt();
                    }
                }
                data = MarketplaceData.empty();
                registryAccess = null;
                server = null;
                configFile = null;
                editModeFile = null;
                initialized = false;
                globalEditModeEnabled = false;
                ticksSinceRuntimeUpkeep = 0;
                resetRuntimeUpkeepMarkers();
            }
        }
        if (pendingToFlush != null) {
            for (PendingMarketplacePurchase p : pendingToFlush) {
                flushPendingBuyerPurchase(p);
            }
        }
    }

    public void tick() {
        ViewerSyncBatch viewerSyncBatch = ViewerSyncBatch.empty();
        List<PendingMarketplacePurchase> toFlush = null;
        synchronized (lock) {
            if (!initialized) {
                return;
            }

            ticksSinceRuntimeUpkeep++;
            if (ticksSinceRuntimeUpkeep >= RUNTIME_UPKEEP_INTERVAL_TICKS) {
                ticksSinceRuntimeUpkeep = 0;
                long gameTime = currentGameTime();
                boolean runtimeChanged = applyRuntimeUpkeepIfNeeded(gameTime, currentDay());
                if (runtimeChanged) {
                    markDirty();
                    viewerSyncBatch = collectOpenViewerSyncBatchLocked(gameTime);
                }
            }

            if (dirty) {
                ticksSinceSave++;
                if (ticksSinceSave >= AUTO_SAVE_TICKS) {
                    saveNow();
                }
            }

            if (!pendingBuyerPurchases.isEmpty()) {
                Iterator<Map.Entry<UUID, PendingMarketplacePurchase>> it = pendingBuyerPurchases.entrySet().iterator();
                while (it.hasNext()) {
                    PendingMarketplacePurchase p = it.next().getValue();
                    p.remainingTicks--;
                    p.totalElapsedTicks++;
                    if (p.remainingTicks <= 0 || p.totalElapsedTicks >= BUYER_MAX_BATCH_TICKS) {
                        if (toFlush == null) toFlush = new ArrayList<>();
                        toFlush.add(p);
                        it.remove();
                    }
                }
            }
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
        if (toFlush != null) {
            for (PendingMarketplacePurchase p : toFlush) {
                flushPendingBuyerPurchase(p);
            }
        }
    }

    public MarketplaceData snapshot() {
        synchronized (lock) {
            return data.copy();
        }
    }

    /**
     * Variant for GUI-based purchases (items are in slots, not in the player inventory).
     * Checks limits, restock and price state; payment must be deducted by the caller (Menu).
     */
    public boolean processPurchaseTransactionSlotBased(ServerPlayer player, UUID offerId, int amount) {
        boolean shouldSyncViewers = false;
        synchronized (lock) {
            ensureInitialized();
            MarketplaceOffer offer = findOffer(offerId);
            if (offer == null || amount <= 0 || player == null) {
                return false;
            }

            long gameTime = currentGameTime();
            long day = currentDay();
            boolean runtimeChanged = applyRuntimeUpkeep(offer, gameTime, day);

            int maxPurchasable = getMaximumPurchasableFromLimits(offer, player.getUUID());
            if (amount > maxPurchasable) {
                if (runtimeChanged) {
                    markDirty();
                }
                if (!offer.limits().isUnlimited() && offer.limits().dailyLimit().isPresent()
                        && getPurchasedToday(offer.runtimeState(), player.getUUID()) >= offer.limits().dailyLimit().get()) {
                    player.sendSystemMessage(Component.translatable("message.marketblocks.marketplace.daily_limit_reached"));
                } else {
                    player.sendSystemMessage(Component.translatable("gui.marketblocks.out_of_stock"));
                }
                return false;
            }

            MarketplaceOfferRuntimeState state = offer.runtimeState();
            OfferLimit limit = offer.limits();
            MarketplaceOfferRuntimeState.Builder stateBuilder = state.toBuilder();

            if (!limit.isUnlimited()) {
                if (limit.stockLimit().isPresent()) {
                    int remainingStock = state.stockRemaining().orElse(limit.stockLimit().get()) - amount;
                    stateBuilder.stockRemaining(Math.max(0, remainingStock));
                    if (limit.restockSeconds().isPresent()) {
                        stateBuilder.lastRestockGameTime(gameTime);
                    }
                }
                if (limit.dailyLimit().isPresent()) {
                    if (isGlobalDailyLimit()) {
                        stateBuilder.purchasedTodayGlobal(state.purchasedTodayGlobal() + amount);
                    } else {
                        Map<UUID, Integer> updated = new java.util.HashMap<>(state.purchasedTodayByPlayer());
                        updated.put(player.getUUID(), state.purchasedTodayForPlayer(player.getUUID()) + amount);
                        stateBuilder.purchasedTodayByPlayer(updated);
                    }
                    stateBuilder.lastDailyResetDay(day);
                }
            }

            if (offer.pricing().enabled()) {
                long currentTimeMs = System.currentTimeMillis();
                double heated = MarketplaceRuntimeMath.addPurchaseHeat(state.temperature(), offer.pricing().volatility(), amount);
                stateBuilder.temperature(heated).lastTemperatureUpdateGameTime(currentTimeMs);
            }

            stateBuilder.lifetimePurchases(state.lifetimePurchases() + amount);

            offer.setRuntimeState(stateBuilder.build());
            markDirty();
            shouldSyncViewers = true;

            RegistriesInit.MARKETPLACE_BUY_TRIGGER.get().trigger(player);
        }
        if (shouldSyncViewers) {
            if (MarketplaceConfig.BUYER_CHAT_MESSAGE.get()) {
                MarketplaceOffer offer = findOffer(offerId);
                if (offer != null) {
                    int totalItemsBought = amount * offer.result().getCount();
                    queuePendingBuyerPurchase(player, offer.result(), totalItemsBought);
                }
            }
            syncOpenViewers(player);
        }
        return shouldSyncViewers;
    }

    public int getMaximumPurchasableNow(UUID offerId, UUID playerId) {
        synchronized (lock) {
            ensureInitialized();
            MarketplaceOffer offer = findOffer(offerId);
            if (offer == null) {
                return 0;
            }
            if (applyRuntimeUpkeep(offer, currentGameTime(), currentDay())) {
                markDirty();
            }
            return getMaximumPurchasableFromLimits(offer, playerId);
        }
    }

    public record MutationResult<T>(T value, Component errorMessage) {
        public static <T> MutationResult<T> success(T value) {
            return new MutationResult<>(value, null);
        }

        public static <T> MutationResult<T> failure(Component errorMessage) {
            return new MutationResult<>(null, Objects.requireNonNull(errorMessage, "errorMessage"));
        }

        public boolean isSuccess() {
            return errorMessage == null;
        }
    }

    private record ViewerSyncTarget(ServerPlayer player, boolean requireOpenMenu, boolean canEdit, CompoundTag encodedOfferViewStates) {
    }

    private record ViewerSyncBatch(CompoundTag encodedSnapshot, int pageCount, boolean globalEditModeEnabled, List<ViewerSyncTarget> targets) {
        private static ViewerSyncBatch empty() {
            return new ViewerSyncBatch(null, 0, false, List.of());
        }
    }

    public MutationResult<Void> renamePage(String oldName, String newName) {
        synchronized (lock) {
            ensureInitialized();
            MarketplacePage page = getPage(oldName);
            if (page == null) {
                return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_not_found"));
            }

            MutationResult<String> validation = validatePageName(newName, page.name());
            if (!validation.isSuccess()) {
                return MutationResult.failure(validation.errorMessage());
            }

            String normalizedNewName = validation.value();
            if (!page.name().equals(normalizedNewName)) {
                page.rename(normalizedNewName);
                markDirty();
            }
            return MutationResult.success(null);
        }
    }

    public boolean canEdit(ServerPlayer player) {
        return player != null && player.hasPermissions(2);
    }

    public boolean isGlobalEditModeEnabled() {
        return !activeEditModePlayers.isEmpty() || globalEditModeEnabled;
    }

    public boolean isEditModeEnabled(UUID playerId) {
        if (playerId == null) return false;
        if (server != null && server.getPlayerList().getPlayer(playerId) == null) {
            activeEditModePlayers.remove(playerId);
            return false;
        }
        return activeEditModePlayers.contains(playerId);
    }

    public boolean isEditModeEnabled(net.minecraft.world.entity.player.Player player) {
        if (player == null || !player.hasPermissions(2)) {
            return false;
        }
        return isEditModeEnabled(player.getUUID());
    }

    public boolean toggleEditMode(ServerPlayer player) {
        boolean next = !isEditModeEnabled(player);
        setEditMode(player, next);
        return next;
    }

    public void setEditMode(ServerPlayer player, boolean enabled) {
        if (player == null) return;
        if (enabled) {
            activeEditModePlayers.add(player.getUUID());
        } else {
            activeEditModePlayers.remove(player.getUUID());
        }
        onPlayerEditModeChanged(player, enabled);
    }

    public void clearPlayerEditMode(UUID playerId) {
        if (playerId != null) {
            activeEditModePlayers.remove(playerId);
        }
    }

    private void onPlayerEditModeChanged(ServerPlayer player, boolean enabled) {
        if (player.containerMenu instanceof de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu singleOfferMenu) {
            singleOfferMenu.broadcastChanges();
        }
        if (player.containerMenu instanceof MarketplaceMenu marketplaceMenu) {
            if (!enabled && marketplaceMenu.isEditor()) {
                marketplaceMenu.setEditMode(false);
            }
            marketplaceMenu.broadcastChanges();
        }
    }

    public void setGlobalEditModeEnabled(boolean enabled) {
        ViewerSyncBatch viewerSyncBatch = ViewerSyncBatch.empty();
        synchronized (lock) {
            boolean changed = this.globalEditModeEnabled != enabled;
            this.globalEditModeEnabled = enabled;

            if (this.editModeFile != null && changed) {
                Path flagFile = this.editModeFile;
                if (ioExecutor != null && !ioExecutor.isShutdown()) {
                    ioExecutor.execute(() -> {
                        try {
                            Files.writeString(flagFile, String.valueOf(enabled));
                        } catch (IOException e) {
                            LOGGER.error("Could not write edit mode flag file {}", flagFile, e);
                        }
                    });
                } else {
                    try {
                        Files.writeString(flagFile, String.valueOf(enabled));
                    } catch (IOException e) {
                        LOGGER.error("Could not write edit mode flag file {}", flagFile, e);
                    }
                }
            }

            if (!initialized || !changed) {
                return;
            }

            if (!enabled && server != null) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (player.containerMenu instanceof MarketplaceMenu menu && menu.isEditor()) {
                        menu.setEditMode(false);
                    }
                }
            }
            viewerSyncBatch = collectOpenViewerSyncBatchLocked(currentGameTime());
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
    }

    public boolean isOfferOnPage(UUID offerId, int pageIndex) {
        synchronized (lock) {
            ensureInitialized();
            if (offerId == null || pageIndex < 0 || pageIndex >= data.internalPages().size()) {
                return false;
            }
            return data.internalPages().get(pageIndex).findOfferIndex(offerId) >= 0;
        }
    }

    public MutationResult<MarketplacePage> createPage(String name) {
        synchronized (lock) {
            ensureInitialized();
            if (data.internalPages().size() >= MAX_PAGES) {
                return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_limit_reached", MAX_PAGES));
            }
            MutationResult<String> validation = validatePageName(name, null);
            if (!validation.isSuccess()) {
                return MutationResult.failure(validation.errorMessage());
            }

            MarketplacePage page = new MarketplacePage(validation.value(), Optional.empty(), Collections.emptyList());
            data.internalPages().add(page);
            markDirty();
            return MutationResult.success(page.copy());
        }
    }

    public MutationResult<Void> removePage(String name) {
        synchronized (lock) {
            ensureInitialized();
            int index = findPageIndex(name);
            if (index < 0) {
                return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_not_found"));
            }
            data.internalPages().remove(index);
            markDirty();
            return MutationResult.success(null);
        }
    }

    public MutationResult<MarketplaceOffer> addOffer(String pageName, MarketplaceOffer offer) {
        synchronized (lock) {
            ensureInitialized();
            String normalizedPageName = normalizePageName(pageName);
            if (normalizedPageName.isEmpty()) {
                return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_name_blank"));
            }

            MarketplacePage page = getPage(normalizedPageName);
            if (page == null) {
                return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_not_found"));
            }

            if (page.internalOffers().size() >= MAX_OFFERS_PER_PAGE) {
                return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.offer_limit_reached", MAX_OFFERS_PER_PAGE));
            }

            if (offer == null) {
                return MutationResult.failure(Component.translatable("gui.marketblocks.error.invalid_offer"));
            }

            DataResult<Void> validation = offer.validate();
            if (validation.error().isPresent()) {
                LOGGER.warn("Invalid offer: {}", validation.error().get().message());
                return MutationResult.failure(Component.translatable("gui.marketblocks.error.invalid_offer"));
            }
            page.internalOffers().add(offer.copy());
            markDirty();
            return MutationResult.success(offer.copy());
        }
    }

    public boolean moveOffer(UUID offerId, String targetPageName, int direction) {
        synchronized (lock) {
            ensureInitialized();
            if (offerId == null) return false;

            MarketplacePage sourcePage = null;
            MarketplaceOffer offer = null;
            int oldIndex = -1;

            for (MarketplacePage page : data.internalPages()) {
                int idx = page.findOfferIndex(offerId);
                if (idx >= 0) {
                    sourcePage = page;
                    oldIndex = idx;
                    offer = page.internalOffers().get(idx);
                    break;
                }
            }

            if (offer == null) return false;
            if (targetPageName != null && !sourcePage.name().equalsIgnoreCase(targetPageName)) {
                return false;
            }

            int newIndex = oldIndex + direction;
            if (newIndex < 0 || newIndex >= sourcePage.internalOffers().size()) {
                return false;
            }

            Collections.swap(sourcePage.internalOffers(), oldIndex, newIndex);
            markDirty();
            return true;
        }
    }

    public boolean deleteOffer(UUID offerId) {
        synchronized (lock) {
            ensureInitialized();
            if (offerId == null) return false;
            for (MarketplacePage page : data.internalPages()) {
                int idx = page.findOfferIndex(offerId);
                if (idx >= 0) {
                    page.internalOffers().remove(idx);
                    markDirty();
                    return true;
                }
            }
            return false;
        }
    }

    public boolean updateOfferLimits(UUID offerId, OfferLimit limit) {
        synchronized (lock) {
            ensureInitialized();
            MarketplaceOffer offer = findOffer(offerId);
            if (offer == null) return false;
            offer.setLimits(limit);
            applyRuntimeUpkeep(offer, currentGameTime(), currentDay());
            markDirty();
            return true;
        }
    }

    public boolean updateOfferPricing(UUID offerId, DemandPricing pricing) {
        synchronized (lock) {
            ensureInitialized();
            MarketplaceOffer offer = findOffer(offerId);
            if (offer == null) return false;
            offer.setPricing(pricing);
            markDirty();
            return true;
        }
    }

    public boolean setOfferSale(UUID offerId, Double salePercent, long durationMillis) {
        ViewerSyncBatch viewerSyncBatch;
        synchronized (lock) {
            ensureInitialized();
            MarketplaceOffer offer = findOffer(offerId);
            if (offer == null) return false;
            long endTimestamp = durationMillis > 0 ? System.currentTimeMillis() + durationMillis : 0L;
            MarketplaceOfferRuntimeState state = offer.runtimeState().withSale(salePercent, endTimestamp);
            offer.setRuntimeState(state);
            markDirty();
            viewerSyncBatch = collectOpenViewerSyncBatchLocked(currentGameTime());
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
        return true;
    }

    public boolean clearOfferSale(UUID offerId) {
        return setOfferSale(offerId, null, 0L);
    }

    public boolean resetLimitsForPlayer(UUID playerId) {
        synchronized (lock) {
            ensureInitialized();
            boolean changed = false;
            for (MarketplacePage page : data.internalPages()) {
                for (MarketplaceOffer offer : page.internalOffers()) {
                    MarketplaceOfferRuntimeState state = offer.runtimeState();
                    if (state.purchasedTodayForPlayer(playerId) > 0) {
                        offer.setRuntimeState(state.withPurchasedTodayForPlayer(playerId, 0));
                        changed = true;
                    }
                }
            }
            if (changed) {
                markDirty();
            }
            return changed;
        }
    }

    public MarketplaceOffer findOffer(UUID offerId) {
        if (offerId == null) return null;
        synchronized (lock) {
            for (MarketplacePage page : data.internalPages()) {
                int idx = page.findOfferIndex(offerId);
                if (idx >= 0) {
                    return page.internalOffers().get(idx);
                }
            }
            return null;
        }
    }

    private MarketplacePage getPage(String name) {
        String normalizedName = normalizePageName(name);
        if (normalizedName.isEmpty()) {
            return null;
        }
        for (MarketplacePage page : data.internalPages()) {
            if (page.name().equalsIgnoreCase(normalizedName)) {
                return page;
            }
        }
        return null;
    }

    public void openShop(ServerPlayer player) {
        if (player == null) return;
        if (!MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
            player.sendSystemMessage(Component.translatable("message.marketblocks.marketplace.disabled")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        MarketplaceData snapshot;
        CompoundTag encodedSnapshot;
        Map<UUID, MarketplaceOfferViewState> offerViewStates;
        boolean playerCanEdit;
        boolean globalEditModeEnabled;
        synchronized (lock) {
            ensureInitialized();
            long gameTime = currentGameTime();
            long day = currentDay();
            if (applyRuntimeUpkeepIfNeeded(gameTime, day)) {
                markDirty();
            }
            snapshot = data.copy();
            encodedSnapshot = encodeSnapshot(snapshot);
            offerViewStates = isGlobalDailyLimit()
                    ? buildOfferViewStates(null, gameTime)
                    : buildOfferViewStates(player, gameTime);
            globalEditModeEnabled = isEditModeEnabled(player);
            playerCanEdit = canEdit(player);
        }
        MarketplaceMenuProvider provider = new MarketplaceMenuProvider(playerCanEdit, globalEditModeEnabled);
        Services.PLATFORM.openMenu(player, provider, (RegistryFriendlyByteBuf buf) -> {
            buf.writeBoolean(playerCanEdit);
            buf.writeBoolean(globalEditModeEnabled);
        });
        sendSnapshot(player, encodedSnapshot, offerViewStates, playerCanEdit, globalEditModeEnabled);
    }

    public void onPlayerLogin(ServerPlayer player) {
        if (player == null) return;
        if (!player.getTags().contains("marketblocks.seen_marketplace_hint")) {
            player.addTag("marketblocks.seen_marketplace_hint");
            if (MarketplaceConfig.ENABLE_MARKETPLACE.get() && MarketplaceConfig.SHOW_FIRST_JOIN_HINT.get()) {
                MutableComponent keyComponent = Component.keybind("key.marketblocks.open_marketplace")
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
                MutableComponent hint = Component.translatable("message.marketblocks.marketplace.first_join_hint", keyComponent)
                        .withStyle(style -> style.withColor(ChatFormatting.GRAY)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/marketblocks marketplace"))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                        Component.translatable("message.marketblocks.marketplace.first_join_hint.tooltip"))));
                player.sendSystemMessage(hint);
            }
        }
    }

    private void queuePendingBuyerPurchase(ServerPlayer player, ItemStack result, int totalItems) {
        PendingMarketplacePurchase flushed = null;
        synchronized (lock) {
            UUID uuid = player.getUUID();
            PendingMarketplacePurchase pending = pendingBuyerPurchases.get(uuid);
            if (pending != null) {
                if (pending.canMerge(uuid, result)) {
                    pending.merge(totalItems);
                    return;
                }
                flushed = pending;
                pendingBuyerPurchases.remove(uuid);
            }
            pendingBuyerPurchases.put(uuid, new PendingMarketplacePurchase(uuid, player.getDisplayName(), result, totalItems));
        }
        if (flushed != null) {
            flushPendingBuyerPurchase(flushed);
        }
    }

    private void flushPendingBuyerPurchase(PendingMarketplacePurchase pending) {
        if (server == null || pending.totalCount <= 0 || !MarketplaceConfig.BUYER_CHAT_MESSAGE.get()) {
            return;
        }
        if (MarketplaceConfig.BROADCAST_PURCHASE_TO_ALL.get()) {
            Component msg = Component.translatable("message.marketblocks.purchase_success.global",
                    pending.playerDisplayName, pending.totalCount, pending.resultItem.getHoverName())
                    .withStyle(ChatFormatting.GREEN);
            server.getPlayerList().broadcastSystemMessage(msg, false);
        } else {
            ServerPlayer target = server.getPlayerList().getPlayer(pending.playerId);
            if (target != null) {
                Component msg = Component.translatable("message.marketblocks.purchase_success",
                        pending.totalCount, pending.resultItem.getHoverName())
                        .withStyle(ChatFormatting.GREEN);
                target.sendSystemMessage(msg);
            }
        }
    }

    public void syncOpenViewers(ServerPlayer source) {
        if (source == null) return;
        ViewerSyncBatch viewerSyncBatch;
        synchronized (lock) {
            long gameTime = currentGameTime();
            long day = currentDay();
            if (applyRuntimeUpkeepIfNeeded(gameTime, day)) {
                markDirty();
            }
            viewerSyncBatch = collectSyncBatchForSourceLocked(source, gameTime);
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
    }

    private CompoundTag encodeSnapshot(MarketplaceData snapshot) {
        if (snapshot == null || registryAccess == null) {
            return null;
        }
        DataResult<CompoundTag> encoded = MarketplaceSerialization.encodeData(snapshot, registryAccess);
        if (encoded.error().isPresent()) {
            LOGGER.error("Error serializing: {}", encoded.error().get().message());
            return null;
        }
        return encoded.result().orElseGet(CompoundTag::new);
    }

    private void sendSnapshot(ServerPlayer player, CompoundTag encodedSnapshot, Map<UUID, MarketplaceOfferViewState> offerViewStates,
                              boolean canEditFlag, boolean globalEditModeEnabled) {
        sendSnapshot(player, encodedSnapshot, MarketplaceSyncPacket.encodeOfferViewStates(offerViewStates), canEditFlag, globalEditModeEnabled);
    }

    private void sendSnapshot(ServerPlayer player, CompoundTag encodedSnapshot, CompoundTag encodedOfferViewStates,
                              boolean canEditFlag, boolean globalEditModeEnabled) {
        if (player == null || encodedSnapshot == null) {
            return;
        }
        NetworkHandler.sendToPlayer(player, new MarketplaceSyncPacket(
                encodedSnapshot,
                encodedOfferViewStates == null ? new CompoundTag() : encodedOfferViewStates,
                canEditFlag,
                globalEditModeEnabled));
    }

    private ViewerSyncBatch collectSyncBatchForSourceLocked(ServerPlayer source, long gameTime) {
        if (source == null || source.server == null || registryAccess == null) {
            return ViewerSyncBatch.empty();
        }

        List<ServerPlayer> otherOpenViewers = new ArrayList<>();
        for (ServerPlayer player : source.server.getPlayerList().getPlayers()) {
            if (player == source) {
                continue;
            }
            if (player.containerMenu instanceof MarketplaceMenu) {
                otherOpenViewers.add(player);
            }
        }

        return collectSyncBatchLocked(source, otherOpenViewers, gameTime);
    }

    private ViewerSyncBatch collectOpenViewerSyncBatchLocked(long gameTime) {
        if (server == null || registryAccess == null) {
            return ViewerSyncBatch.empty();
        }

        List<ServerPlayer> openViewers = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof MarketplaceMenu) {
                openViewers.add(player);
            }
        }
        if (openViewers.isEmpty()) {
            return ViewerSyncBatch.empty();
        }

        return collectSyncBatchLocked(null, openViewers, gameTime);
    }

    /**
     * Shared sync-batch builder. When {@code source} is non-null, it is added as a non-full-sync
     * target and {@code otherViewers} receive full syncs. When {@code source} is null, all
     * {@code otherViewers} receive full syncs.
     */
    private ViewerSyncBatch collectSyncBatchLocked(ServerPlayer source, List<ServerPlayer> otherViewers, long gameTime) {
        MarketplaceData snapshot = data.copy();
        CompoundTag encodedSnapshot = encodeSnapshot(snapshot);
        if (encodedSnapshot == null) {
            return ViewerSyncBatch.empty();
        }

        int pageCount = snapshot.size();
        boolean globalEditModeEnabled = isGlobalEditModeEnabled();
        Map<UUID, MarketplaceOfferViewState> sharedStates = isGlobalDailyLimit()
                ? buildOfferViewStates(null, gameTime)
                : null;
        CompoundTag sharedEncodedStates = sharedStates != null
                ? MarketplaceSyncPacket.encodeOfferViewStates(sharedStates)
                : null;

        int capacity = otherViewers.size() + (source != null ? 1 : 0);
        List<ViewerSyncTarget> targets = new ArrayList<>(capacity);

        if (source != null) {
            targets.add(new ViewerSyncTarget(
                    source,
                    false,
                    canEdit(source),
                    sharedEncodedStates != null
                            ? sharedEncodedStates
                            : MarketplaceSyncPacket.encodeOfferViewStates(buildOfferViewStates(source, gameTime))
            ));
        }

        for (ServerPlayer viewer : otherViewers) {
            targets.add(new ViewerSyncTarget(
                    viewer,
                    true,
                    canEdit(viewer),
                    sharedEncodedStates != null
                            ? sharedEncodedStates
                            : MarketplaceSyncPacket.encodeOfferViewStates(buildOfferViewStates(viewer, gameTime))
            ));
        }

        return new ViewerSyncBatch(encodedSnapshot, pageCount, globalEditModeEnabled, targets);
    }

    private void dispatchViewerSyncBatch(ViewerSyncBatch batch) {
        if (batch == null || batch.targets().isEmpty() || batch.encodedSnapshot() == null) {
            return;
        }
        for (ViewerSyncTarget target : batch.targets()) {
            ServerPlayer player = target.player();
            if (player == null) {
                continue;
            }
            MarketplaceMenu menu = player.containerMenu instanceof MarketplaceMenu marketplaceMenu
                    ? marketplaceMenu
                    : null;
            if (target.requireOpenMenu() && menu == null) {
                continue;
            }
            if (menu != null) {
                menu.clampSelectedPage(batch.pageCount());
                menu.slotsChanged(menu.templateContainer());
            }
            sendSnapshot(player, batch.encodedSnapshot(), target.encodedOfferViewStates(), target.canEdit(), isEditModeEnabled(player));
        }
    }

    private int findPageIndex(String name) {
        String normalizedName = normalizePageName(name);
        if (normalizedName.isEmpty()) {
            return -1;
        }
        List<MarketplacePage> pages = data.internalPages();
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i).name().equalsIgnoreCase(normalizedName)) {
                return i;
            }
        }
        return -1;
    }

    public void reload() {
        ViewerSyncBatch viewerSyncBatch;
        synchronized (lock) {
            loadFromDisk();
            viewerSyncBatch = collectOpenViewerSyncBatchLocked(currentGameTime());
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
    }

    private void loadFromDisk() {
        if (configFile == null || registryAccess == null) {
            return;
        }
        resetRuntimeUpkeepMarkers();

        Path backupFile = backupFile();
        if (!Files.exists(configFile) && !Files.exists(backupFile)) {
            data = MarketplaceData.empty();
            return;
        }

        if (Files.exists(configFile)) {
            Optional<MarketplaceData> primary = parseDataFile(configFile);
            if (primary.isPresent()) {
                data = primary.get();
                dirty = false;
                return;
            }
        }

        if (Files.exists(backupFile)) {
            Optional<MarketplaceData> backup = parseDataFile(backupFile);
            if (backup.isPresent()) {
                LOGGER.warn("Primary marketplace file is invalid. Restoring from backup {}", backupFile);
                data = backup.get();
                dirty = false;
                try {
                    Files.copy(backupFile, configFile, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ex) {
                    LOGGER.error("Could not restore backup {} to {}", backupFile, configFile, ex);
                }
                return;
            }
        }

        LOGGER.error("No valid marketplace data found. Starting with empty data.");
        data = MarketplaceData.empty();
    }

    private void saveNow() {
        if (configFile == null || registryAccess == null) {
            return;
        }

        final MarketplaceData dataSnapshot;
        final RegistryAccess ra;
        final Path targetFile;
        final Path tempFile;
        final Path backupFile;

        synchronized (lock) {
            dataSnapshot = data.copy();
            ra = registryAccess;
            targetFile = configFile;
            tempFile = temporaryFile();
            backupFile = backupFile();
            dirty = false;
            ticksSinceSave = 0;
        }

        ioExecutor.submit(() -> {
            boolean success = false;
            try (BufferedWriter writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, ra);
                DataResult<JsonElement> result = MarketplaceData.CODEC.encodeStart(ops, dataSnapshot);
                if (result.error().isPresent()) {
                    LOGGER.error("Error serializing marketplace data: {}", result.error().get().message());
                } else {
                    JsonElement json = result.result().orElseGet(JsonObject::new);
                    GSON.toJson(json, writer);
                    writer.flush();
                    success = true;
                }
            } catch (IOException ex) {
                LOGGER.error("Could not write temporary marketplace file {}", tempFile, ex);
            }

            if (success) {
                try {
                    if (Files.exists(targetFile)) {
                        Files.copy(targetFile, backupFile, StandardCopyOption.REPLACE_EXISTING);
                    }
                    try {
                        Files.move(tempFile, targetFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                    } catch (AtomicMoveNotSupportedException ignored) {
                        Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException ex) {
                    LOGGER.error("Could not atomically save marketplace file {}", targetFile, ex);
                    success = false;
                }
            }

            if (!success) {
                safeDelete(tempFile);
                synchronized (lock) {
                    dirty = true;
                }
            }
        });
    }

    private Optional<MarketplaceData> parseDataFile(Path file) {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            DataResult<MarketplaceData> result = MarketplaceData.CODEC.parse(ops, element);
            if (result.result().isPresent()) {
                return result.result();
            }
            LOGGER.error("Error loading marketplace file {}: {}", file,
                    result.error().map(DataResult.Error::message).orElse("unknown parse error"));
            return Optional.empty();
        } catch (IOException ex) {
            LOGGER.error("Could not read marketplace file {}", file, ex);
            return Optional.empty();
        }
    }

    private Path backupFile() {
        return configFile.resolveSibling(FILE_NAME + BACKUP_FILE_SUFFIX);
    }

    private Path temporaryFile() {
        return configFile.resolveSibling(FILE_NAME + TEMP_FILE_SUFFIX + "." + System.currentTimeMillis());
    }

    private void safeDelete(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private void markDirty() {
        dirty = true;
        ticksSinceSave = 0;
    }

    private void ensureInitialized() {
        if (!initialized) {
            throw new IllegalStateException("Marketplace has not been initialized yet");
        }
    }

    private MutationResult<String> validatePageName(String name, String currentNameToIgnore) {
        String normalizedName = normalizePageName(name);
        if (normalizedName.isEmpty()) {
            return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_name_blank"));
        }
        if (normalizedName.length() > MAX_PAGE_NAME_LENGTH) {
            return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_name_too_long", MAX_PAGE_NAME_LENGTH));
        }
        if (currentNameToIgnore == null || !normalizedName.equalsIgnoreCase(normalizePageName(currentNameToIgnore))) {
            if (findPageIndex(normalizedName) >= 0) {
                return MutationResult.failure(Component.translatable("message.marketblocks.marketplace.page_name_duplicate", normalizedName));
            }
        }
        return MutationResult.success(normalizedName);
    }

    private String normalizePageName(String name) {
        return name == null ? "" : name.trim();
    }

    private long currentGameTime() {
        if (server == null) {
            return 0L;
        }
        return server.overworld().getGameTime();
    }

    private long currentDay() {
        return System.currentTimeMillis() / 86400000L;
    }

    private void resetRuntimeUpkeepMarkers() {
        lastRuntimeUpkeepGameTime = Long.MIN_VALUE;
        lastRuntimeUpkeepDay = Long.MIN_VALUE;
    }

    private boolean applyRuntimeUpkeepIfNeeded(long gameTime, long day) {
        if (lastRuntimeUpkeepGameTime == gameTime && lastRuntimeUpkeepDay == day) {
            return false;
        }
        lastRuntimeUpkeepGameTime = gameTime;
        lastRuntimeUpkeepDay = day;
        return applyRuntimeUpkeepToAllOffers(gameTime, day);
    }

    private boolean isGlobalDailyLimit() {
        return MarketplaceConfig.SHARED_DAILY_LIMITS.get();
    }

    private int getMaximumPurchasableFromLimits(MarketplaceOffer offer, UUID playerId) {
        if (offer == null) {
            return 0;
        }
        return MarketplaceRuntimeMath.computeRemainingPurchases(offer.limits(), offer.runtimeState(), playerId, isGlobalDailyLimit());
    }

    private int getPurchasedToday(MarketplaceOfferRuntimeState state, UUID playerId) {
        return isGlobalDailyLimit() ? state.purchasedTodayGlobal() : state.purchasedTodayForPlayer(playerId);
    }

    private boolean applyRuntimeUpkeepToAllOffers(long gameTime, long day) {
        boolean changed = false;
        for (MarketplacePage page : data.internalPages()) {
            for (MarketplaceOffer offer : page.internalOffers()) {
                changed |= applyRuntimeUpkeep(offer, gameTime, day);
            }
        }
        return changed;
    }

    /**
     * Updates an offer's runtime state by processing temporal upkeep mechanics such as
     * daily purchase limit resets, stock replenishment (restocks), and demand pricing decays.
     * This method evaluates changes strictly via timestamps/day counters and ensures
     * idempotency by returning whether changes were actually necessary.
     */
    private boolean applyRuntimeUpkeep(MarketplaceOffer offer, long gameTime, long day) {
        if (offer == null) {
            return false;
        }

        OfferLimit limit = offer.limits();
        MarketplaceOfferRuntimeState state = offer.runtimeState();
        MarketplaceOfferRuntimeState.Builder b = state.toBuilder();

        if (!limit.isUnlimited() && limit.dailyLimit().isPresent()) {
            if (state.lastDailyResetDay() != day) {
                b.purchasedTodayGlobal(0)
                        .purchasedTodayByPlayer(Collections.emptyMap())
                        .lastDailyResetDay(day);
            }
        } else if (state.purchasedTodayGlobal() != 0 || !state.purchasedTodayByPlayer().isEmpty() || state.lastDailyResetDay() != 0L) {
            b.purchasedTodayGlobal(0)
                    .purchasedTodayByPlayer(Collections.emptyMap())
                    .lastDailyResetDay(0L);
        }

        // Build an intermediate snapshot so stock logic reads the correct current values
        MarketplaceOfferRuntimeState intermediate = b.build();

        if (!limit.isUnlimited() && limit.stockLimit().isPresent()) {
            int maxStock = limit.stockLimit().get();
            int currentStock = intermediate.stockRemaining().orElse(maxStock);
            if (currentStock > maxStock) {
                b.stockRemaining(maxStock);
                currentStock = maxStock;
            } else if (intermediate.stockRemaining().isEmpty()) {
                b.stockRemaining(currentStock);
            }

            if (limit.restockSeconds().isPresent() && currentStock < maxStock) {
                MarketplaceRuntimeMath.RestockResult restockResult = MarketplaceRuntimeMath.applyRestock(
                        currentStock,
                        maxStock,
                        intermediate.lastRestockGameTime(),
                        gameTime,
                        limit.restockSeconds().get());
                if (restockResult.changed()) {
                    b.stockRemaining(restockResult.stockRemaining())
                            .lastRestockGameTime(restockResult.lastRestockGameTime());
                }
            }
        } else {
            if (intermediate.stockRemaining().isPresent()) {
                b.stockRemaining(null);
            }
            if (intermediate.lastRestockGameTime() != 0L) {
                b.lastRestockGameTime(0L);
            }
        }

        if (offer.pricing().enabled()) {
            long currentTimeMs = System.currentTimeMillis();
            double decayedTemp = MarketplaceRuntimeMath.computeTemperatureAfterTimeDecay(
                    intermediate.temperature(),
                    offer.pricing().volatility(),
                    intermediate.lastTemperatureUpdateGameTime() <= 0 ? currentTimeMs : intermediate.lastTemperatureUpdateGameTime(),
                    currentTimeMs);
            if (Double.compare(decayedTemp, intermediate.temperature()) != 0) {
                b.temperature(decayedTemp);
            }
            b.lastTemperatureUpdateGameTime(currentTimeMs);
        } else {
            if (Double.compare(intermediate.temperature(), 0.0) != 0) {
                b.temperature(0.0);
            }
            if (intermediate.lastTemperatureUpdateGameTime() != 0L) {
                b.lastTemperatureUpdateGameTime(0L);
            }
        }

        if (intermediate.salePercent().isPresent() && intermediate.saleEndTimestamp() > 0L && System.currentTimeMillis() >= intermediate.saleEndTimestamp()) {
            b.salePercent(null).saleEndTimestamp(0L);
        }

        MarketplaceOfferRuntimeState updated = b.build();
        if (!updated.equals(state)) {
            offer.setRuntimeState(updated);
            return true;
        }
        return false;
    }

    private Map<UUID, MarketplaceOfferViewState> buildOfferViewStates(ServerPlayer player, long gameTime) {
        int offerCount = getOfferCount();
        int initialCapacity = Math.max(16, (int) (offerCount / 0.75f) + 1);
        Map<UUID, MarketplaceOfferViewState> states = new HashMap<>(initialCapacity);
        UUID playerId = player == null ? null : player.getUUID();
        for (MarketplacePage page : data.internalPages()) {
            for (MarketplaceOffer offer : page.internalOffers()) {
                states.put(offer.id(), buildOfferViewState(offer, playerId, gameTime));
            }
        }
        return states;
    }

    private int getOfferCount() {
        int count = 0;
        for (MarketplacePage page : data.internalPages()) {
            count += page.internalOffers().size();
        }
        return count;
    }

    private MarketplaceOfferViewState buildOfferViewState(MarketplaceOffer offer, UUID playerId, long gameTime) {
        if (offer == null) {
            return MarketplaceOfferViewState.empty();
        }
        OfferLimit limit = offer.limits();
        MarketplaceOfferRuntimeState state = offer.runtimeState();
        Optional<Integer> remainingDaily = limit.isUnlimited() || limit.dailyLimit().isEmpty()
                ? Optional.empty()
                : Optional.of(MarketplaceRuntimeMath.computeRemainingDailyPurchases(limit, state, playerId, isGlobalDailyLimit()));
        Optional<Integer> remainingStock = limit.isUnlimited() || limit.stockLimit().isEmpty()
                ? Optional.empty()
                : Optional.of(state.stockRemaining().orElse(limit.stockLimit().get()));
        Optional<Integer> restockSecondsRemaining = MarketplaceRuntimeMath.computeSecondsUntilNextRestock(limit, state, gameTime);
        return new MarketplaceOfferViewState(
                getMaximumPurchasableFromLimits(offer, playerId),
                remainingDaily,
                remainingStock,
                restockSecondsRemaining,
                offer.currentPriceMultiplier());
    }

}
