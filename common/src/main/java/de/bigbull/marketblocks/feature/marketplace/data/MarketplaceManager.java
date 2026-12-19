package de.bigbull.marketblocks.feature.marketplace.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.config.MarketplaceConfig;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenu;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenuProvider;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceSyncPacket;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import de.bigbull.marketblocks.network.NetworkHandler;
import de.bigbull.marketblocks.platform.Services;
import de.bigbull.marketblocks.util.NameValidator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Central server-side manager for marketplace data, purchases, and viewer synchronization.
 */
public final class MarketplaceManager {
    private static final Logger LOGGER = Constants.LOG;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "marketplace.json";
    private static final String DEFAULT_TEMPLATE_FILE_NAME = "marketplace_default.json";
    private static final String BACKUP_FILE_SUFFIX = ".bak";
    private static final String TEMP_FILE_SUFFIX = ".tmp";
    private static final String CORRUPT_FILE_SUFFIX = ".corrupt";
    private static final int AUTO_SAVE_TICKS = 20 * 60;
    private static final int RUNTIME_UPKEEP_INTERVAL_TICKS = 20;
    private static final double MIN_DECAY_DELTA = 1e-4;
    private static final String EDIT_MODE_TAG = "marketblocks.edit_mode";
    public static final int MAX_PAGE_NAME_LENGTH = NameValidator.MAX_PAGE_NAME_LENGTH;
    public static final int MAX_PAGES = 100;
    public static final int MAX_OFFERS_PER_PAGE = 50;

    private static final MarketplaceManager INSTANCE = new MarketplaceManager();

    public static MarketplaceManager get() {
        return INSTANCE;
    }

    private final Object lock = new Object();
    private ExecutorService ioExecutor;
    private volatile Future<?> lastSaveFuture;
    private MarketplaceData data = MarketplaceData.empty();
    private RegistryAccess registryAccess;
    private volatile MinecraftServer server;
    private Path configFile;
    private boolean dirty;
    private boolean initialized;
    private final Set<UUID> activeEditModePlayers = Collections.synchronizedSet(new HashSet<>());
    private int ticksSinceSave;
    private int ticksSinceRuntimeUpkeep;
    private long lastRuntimeUpkeepGameTime = Long.MIN_VALUE;
    private long lastRuntimeUpkeepDay = Long.MIN_VALUE;

    private static final int BUYER_BATCH_WINDOW_TICKS = 40;
    private static final int BUYER_MAX_BATCH_TICKS = 100;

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
            if (!this.playerId.equals(otherPlayerId)) {
                return false;
            }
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

    public record ReloadResult(boolean success, int skippedPages, int skippedOffers, String errorMessage) {
        public boolean hasWarnings() {
            return skippedPages > 0 || skippedOffers > 0;
        }
    }

    private record ParseOutcome(MarketplaceData data, int skippedPages, int skippedOffers, String errorMessage) {
        boolean success() {
            return data != null;
        }

        static ParseOutcome success(MarketplaceData data, int skippedPages, int skippedOffers) {
            return new ParseOutcome(data, skippedPages, skippedOffers, null);
        }

        static ParseOutcome failure(String errorMessage) {
            return new ParseOutcome(null, 0, 0, errorMessage);
        }
    }

    public void initialize(MinecraftServer server) {
        synchronized (lock) {
            if (initialized) {
                LOGGER.warn("MarketplaceManager was already initialized; shutting down previous instance.");
                shutdown();
            }
            if (ioExecutor == null || ioExecutor.isShutdown()) {
                ioExecutor = Executors.newSingleThreadExecutor();
            }
            this.server = server;
            this.registryAccess = server.registryAccess();
            Path dir = server.getWorldPath(LevelResource.ROOT).resolve("marketblocks");
            this.configFile = dir.resolve(FILE_NAME);
            initialized = true;
            ticksSinceSave = 0;
            ticksSinceRuntimeUpkeep = 0;
            resetRuntimeUpkeepMarkers();
            if (MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
                ensureStorageDirectory();
                loadFromDisk(true);
            } else {
                data = MarketplaceData.empty();
                dirty = false;
            }
        }
    }

    public void shutdown() {
        List<PendingMarketplacePurchase> pendingToFlush = null;
        MinecraftServer serverRef = null;
        synchronized (lock) {
            if (initialized) {
                serverRef = this.server;
                if (!pendingBuyerPurchases.isEmpty()) {
                    pendingToFlush = new ArrayList<>(pendingBuyerPurchases.values());
                    pendingBuyerPurchases.clear();
                }
                if (dirty) {
                    saveNow();
                }
                if (ioExecutor != null) {
                    ioExecutor.shutdown();
                    try {
                        if (!ioExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                            LOGGER.warn("Marketplace ioExecutor did not terminate in time.");
                        }
                    } catch (InterruptedException e) {
                        LOGGER.error("Interrupted while waiting for ioExecutor shutdown", e);
                        Thread.currentThread().interrupt();
                    }
                }
                lastSaveFuture = null;
                data = MarketplaceData.empty();
                registryAccess = null;
                server = null;
                configFile = null;
                initialized = false;
                dirty = false;
                ticksSinceSave = 0;
                ticksSinceRuntimeUpkeep = 0;
                activeEditModePlayers.clear();
                resetRuntimeUpkeepMarkers();
            }
        }
        if (pendingToFlush != null) {
            for (PendingMarketplacePurchase p : pendingToFlush) {
                flushPendingBuyerPurchase(p, serverRef);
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

            if (MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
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
            }

            if (!pendingBuyerPurchases.isEmpty()) {
                Iterator<Map.Entry<UUID, PendingMarketplacePurchase>> it = pendingBuyerPurchases.entrySet().iterator();
                while (it.hasNext()) {
                    PendingMarketplacePurchase p = it.next().getValue();
                    p.remainingTicks--;
                    p.totalElapsedTicks++;
                    if (p.remainingTicks <= 0 || p.totalElapsedTicks >= BUYER_MAX_BATCH_TICKS) {
                        if (toFlush == null) {
                            toFlush = new ArrayList<>();
                        }
                        toFlush.add(p);
                        it.remove();
                    }
                }
            }
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
        if (toFlush != null) {
            MinecraftServer serverRef = this.server;
            for (PendingMarketplacePurchase p : toFlush) {
                flushPendingBuyerPurchase(p, serverRef);
            }
        }
    }

    public MarketplaceData snapshot() {
        synchronized (lock) {
            return data.copy();
        }
    }

    public int pageCount() {
        synchronized (lock) {
            return data.internalPages().size();
        }
    }

    // Validates limits and applies runtime updates; payment items are deducted by MarketplaceMenu.
    public boolean processPurchaseTransactionSlotBased(ServerPlayer player, UUID offerId, int amount) {
        ItemStack purchasedResult = null;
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
                        && getPurchasedToday(offer, player.getUUID()) >= offer.limits().dailyLimit().get()) {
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
                    int maxStock = limit.stockLimit().get();
                    int previousStock = state.stockRemaining().orElse(maxStock);
                    stateBuilder.stockRemaining(Math.max(0, previousStock - amount));
                    if (limit.restockSeconds().isPresent() && (previousStock >= maxStock || state.lastRestockGameTime() <= 0L)) {
                        stateBuilder.lastRestockGameTime(gameTime);
                    }
                }
                if (limit.dailyLimit().isPresent()) {
                    if (isGlobalDailyLimit(limit)) {
                        stateBuilder.purchasedTodayGlobal(state.purchasedTodayGlobal() + amount);
                    } else {
                        Map<UUID, Integer> updated = new HashMap<>(state.purchasedTodayByPlayer());
                        updated.put(player.getUUID(), state.purchasedTodayForPlayer(player.getUUID()) + amount);
                        stateBuilder.purchasedTodayByPlayer(updated);
                    }
                    if (day > 0L) {
                        stateBuilder.lastDailyResetDay(day);
                    }
                }
            }

            if (offer.pricing().enabled() && !offer.runtimeState().isSaleActive()) {
                Volatility volatility = offer.pricing().volatility();
                long lastDemandUpdate = state.lastDemandUpdateGameTime();
                double currentDemand = (lastDemandUpdate > 0L && gameTime > lastDemandUpdate)
                        ? MarketplaceRuntimeMath.computeDemandLevelAfterTimeDecay(
                                state.demandLevel(), lastDemandUpdate, gameTime,
                                MarketplaceConfig.getDaysToMin(volatility))
                        : state.demandLevel();

                long lastTempUpdate = state.lastTemperatureUpdateGameTime();
                double currentTemp = (lastTempUpdate > 0L && gameTime > lastTempUpdate)
                        ? MarketplaceRuntimeMath.computeTemperatureAfterTimeDecay(
                                state.temperature(), lastTempUpdate, gameTime,
                                MarketplaceConfig.getTemperatureCooldownSeconds())
                        : state.temperature();

                MarketplaceRuntimeMath.PurchasePricingResult pricingResult = MarketplaceRuntimeMath.applyPurchasePricing(
                        currentDemand,
                        currentTemp,
                        amount,
                        MarketplaceConfig.getTradesToMax(volatility),
                        MarketplaceConfig.getTemperatureTradesToMax(volatility),
                        MarketplaceConfig.getTemperatureMaxBoost());
                double nextLocked = MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(
                        offer.pricing(), pricingResult.demandLevel(), state.lockedMultiplier().orElse(null));
                stateBuilder.demandLevel(pricingResult.demandLevel())
                        .lastDemandUpdateGameTime(gameTime)
                        .temperature(pricingResult.temperature())
                        .lastTemperatureUpdateGameTime(pricingResult.temperature() > 0.0 ? gameTime : 0L)
                        .lockedMultiplier(nextLocked);
            }

            stateBuilder.lifetimePurchases(state.lifetimePurchases() + amount);

            offer.setRuntimeState(stateBuilder.build());
            purchasedResult = offer.result();
            markDirty();

            RegistriesInit.MARKETPLACE_BUY_TRIGGER.get().trigger(player);
        }

        if (MarketplaceConfig.BUYER_CHAT_MESSAGE.get() && purchasedResult != null && !purchasedResult.isEmpty()) {
            queuePendingBuyerPurchase(player, purchasedResult, amount * purchasedResult.getCount());
        }
        syncOpenViewers(player);
        return true;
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

    private record ViewerSyncBatch(CompoundTag encodedSnapshot, int pageCount, List<ViewerSyncTarget> targets) {
        private static ViewerSyncBatch empty() {
            return new ViewerSyncBatch(null, 0, List.of());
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
                markDirtyAndSaveNow();
            }
            return MutationResult.success(null);
        }
    }

    public boolean canEdit(ServerPlayer player) {
        return player != null && player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    public boolean canMutate(ServerPlayer player) {
        return canEdit(player) && isEditModeEnabled(player);
    }

    public boolean isEditModeEnabled(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        MinecraftServer currentServer = this.server;
        if (currentServer != null && currentServer.getPlayerList().getPlayer(playerId) == null) {
            activeEditModePlayers.remove(playerId);
            return false;
        }
        return activeEditModePlayers.contains(playerId);
    }

    public boolean isEditModeEnabled(net.minecraft.world.entity.player.Player player) {
        if (player == null || !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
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
        if (player == null) {
            return;
        }
        boolean effective = enabled && canEdit(player);
        if (effective) {
            activeEditModePlayers.add(player.getUUID());
            player.addTag(EDIT_MODE_TAG);
        } else {
            activeEditModePlayers.remove(player.getUUID());
            player.removeTag(EDIT_MODE_TAG);
        }
        onPlayerEditModeChanged(player, effective);
    }

    private void onPlayerEditModeChanged(ServerPlayer player, boolean enabled) {
        if (player.containerMenu instanceof SingleOfferShopMenu singleOfferMenu) {
            singleOfferMenu.broadcastChanges();
        }
        if (player.containerMenu instanceof MarketplaceMenu marketplaceMenu) {
            marketplaceMenu.updateEditPermissions(canEdit(player), enabled);
            marketplaceMenu.broadcastChanges();
            syncOpenViewers(player);
        }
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

            MarketplacePage page = new MarketplacePage(validation.value(), Collections.emptyList());
            data.internalPages().add(page);
            markDirtyAndSaveNow();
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
            markDirtyAndSaveNow();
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
            markDirtyAndSaveNow();
            return MutationResult.success(offer.copy());
        }
    }

    public boolean moveOffer(UUID offerId, String targetPageName, int direction) {
        if (offerId == null || (direction != -1 && direction != 1)) {
            return false;
        }
        synchronized (lock) {
            ensureInitialized();

            MarketplacePage sourcePage = null;
            int oldIndex = -1;

            for (MarketplacePage page : data.internalPages()) {
                int idx = page.findOfferIndex(offerId);
                if (idx >= 0) {
                    sourcePage = page;
                    oldIndex = idx;
                    break;
                }
            }

            if (sourcePage == null) {
                return false;
            }
            if (targetPageName != null && !sourcePage.name().equalsIgnoreCase(targetPageName)) {
                return false;
            }

            int newIndex = oldIndex + direction;
            if (newIndex < 0 || newIndex >= sourcePage.internalOffers().size()) {
                return false;
            }

            Collections.swap(sourcePage.internalOffers(), oldIndex, newIndex);
            markDirtyAndSaveNow();
            return true;
        }
    }

    public boolean deleteOffer(UUID offerId) {
        synchronized (lock) {
            ensureInitialized();
            if (offerId == null) {
                return false;
            }
            for (MarketplacePage page : data.internalPages()) {
                int idx = page.findOfferIndex(offerId);
                if (idx >= 0) {
                    page.internalOffers().remove(idx);
                    markDirtyAndSaveNow();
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
            if (offer == null) {
                return false;
            }
            offer.setLimits(limit);
            applyRuntimeUpkeep(offer, currentGameTime(), currentDay());
            markDirtyAndSaveNow();
            return true;
        }
    }

    public boolean updateOfferPricing(UUID offerId, DemandPricing pricing) {
        synchronized (lock) {
            ensureInitialized();
            MarketplaceOffer offer = findOffer(offerId);
            if (offer == null) {
                return false;
            }
            offer.setPricing(pricing);
            offer.setRuntimeState(offer.runtimeState().toBuilder().lockedMultiplier(null).build());
            applyRuntimeUpkeep(offer, currentGameTime(), currentDay());
            markDirtyAndSaveNow();
            return true;
        }
    }

    public boolean setOfferSale(UUID offerId, Double salePercent, long durationMillis) {
        ViewerSyncBatch viewerSyncBatch;
        synchronized (lock) {
            ensureInitialized();
            MarketplaceOffer offer = findOffer(offerId);
            if (offer == null) {
                return false;
            }
            long gameTime = currentGameTime();
            long day = currentDay();
            boolean wasSaleActive = offer.runtimeState().isSaleActive();
            long endTimestamp = durationMillis > 0 ? System.currentTimeMillis() + durationMillis : 0L;
            boolean freezePricing = Config.FREEZE_DYNAMIC_PRICING_DURING_SALE.get();

            if (salePercent != null) {
                if (offer.pricing().enabled() && freezePricing && !wasSaleActive) {
                    applyRuntimeUpkeep(offer, gameTime, day);
                }
                MarketplaceOfferRuntimeState state = offer.runtimeState();
                MarketplaceOfferRuntimeState.Builder builder = state.toBuilder()
                        .salePercent(salePercent)
                        .saleEndTimestamp(endTimestamp);
                if (offer.pricing().enabled()) {
                    if (freezePricing) {
                        builder.lastDemandUpdateGameTime(gameTime)
                                .lastTemperatureUpdateGameTime(state.temperature() > 0.0 ? gameTime : 0L);
                    } else {
                        builder.demandLevel(0.0)
                                .temperature(0.0)
                                .lockedMultiplier(null)
                                .lastDemandUpdateGameTime(gameTime)
                                .lastTemperatureUpdateGameTime(0L);
                    }
                }
                offer.setRuntimeState(builder.build());
            } else {
                MarketplaceOfferRuntimeState state = offer.runtimeState();
                MarketplaceOfferRuntimeState.Builder builder = state.toBuilder()
                        .salePercent(null)
                        .saleEndTimestamp(0L);
                if (wasSaleActive && offer.pricing().enabled()) {
                    if (freezePricing) {
                        builder.lastDemandUpdateGameTime(gameTime)
                                .lastTemperatureUpdateGameTime(state.temperature() > 0.0 ? gameTime : 0L);
                    } else {
                        builder.demandLevel(0.0)
                                .temperature(0.0)
                                .lockedMultiplier(null)
                                .lastDemandUpdateGameTime(gameTime)
                                .lastTemperatureUpdateGameTime(0L);
                    }
                }
                offer.setRuntimeState(builder.build());
                applyRuntimeUpkeep(offer, gameTime, day);
            }

            markDirtyAndSaveNow();
            viewerSyncBatch = collectOpenViewerSyncBatchLocked(gameTime);
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
        return true;
    }

    public boolean clearOfferSale(UUID offerId) {
        return setOfferSale(offerId, null, 0L);
    }

    public boolean resetLimitsForPlayer(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        ViewerSyncBatch viewerSyncBatch = ViewerSyncBatch.empty();
        boolean changed = false;
        synchronized (lock) {
            ensureInitialized();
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
                markDirtyAndSaveNow();
                viewerSyncBatch = collectOpenViewerSyncBatchLocked(currentGameTime());
            }
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
        return changed;
    }

    public boolean resetAllDailyLimits() {
        return resetLimitsInternal(true, false);
    }

    public boolean resetAllStockLimits() {
        return resetLimitsInternal(false, true);
    }

    public boolean resetAllLimits() {
        return resetLimitsInternal(true, true);
    }

    private boolean resetLimitsInternal(boolean resetDaily, boolean resetStock) {
        ViewerSyncBatch viewerSyncBatch = ViewerSyncBatch.empty();
        boolean changed = false;
        synchronized (lock) {
            ensureInitialized();
            long day = currentDay();
            for (MarketplacePage page : data.internalPages()) {
                for (MarketplaceOffer offer : page.internalOffers()) {
                    MarketplaceOfferRuntimeState state = offer.runtimeState();
                    MarketplaceOfferRuntimeState.Builder builder = state.toBuilder();
                    boolean offerChanged = false;

                    OfferLimit limit = offer.limits();
                    if (resetDaily && (state.purchasedTodayGlobal() > 0 || !state.purchasedTodayByPlayer().isEmpty())) {
                        builder.purchasedTodayGlobal(0)
                                .purchasedTodayByPlayer(Collections.emptyMap());
                        if (day > 0L && !limit.isUnlimited() && limit.dailyLimit().isPresent()) {
                            builder.lastDailyResetDay(day);
                        }
                        offerChanged = true;
                    }

                    if (resetStock && !limit.isUnlimited() && limit.stockLimit().isPresent()) {
                        int maxStock = limit.stockLimit().get();
                        if (state.stockRemaining().isEmpty()
                                || state.stockRemaining().get() != maxStock
                                || state.lastRestockGameTime() != 0L) {
                            builder.stockRemaining(maxStock)
                                    .lastRestockGameTime(0L);
                            offerChanged = true;
                        }
                    }

                    if (offerChanged) {
                        offer.setRuntimeState(builder.build());
                        changed = true;
                    }
                }
            }
            if (changed) {
                markDirtyAndSaveNow();
                viewerSyncBatch = collectOpenViewerSyncBatchLocked(currentGameTime());
            }
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
        return changed;
    }

    public MarketplaceOffer findOffer(UUID offerId) {
        if (offerId == null) {
            return null;
        }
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
        if (player == null) {
            return;
        }
        if (!MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
            player.sendSystemMessage(Component.translatable("message.marketblocks.marketplace.disabled")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        CompoundTag encodedSnapshot;
        Map<UUID, MarketplaceOfferViewState> offerViewStates;
        boolean playerCanEdit;
        boolean editModeEnabled;
        synchronized (lock) {
            ensureInitialized();
            long gameTime = currentGameTime();
            long day = currentDay();
            if (applyRuntimeUpkeepIfNeeded(gameTime, day)) {
                markDirty();
            }
            encodedSnapshot = encodeSnapshot(data.copy());
            offerViewStates = hasAnyPerPlayerDailyLimit()
                    ? buildOfferViewStates(player, gameTime)
                    : buildOfferViewStates(null, gameTime);
            editModeEnabled = isEditModeEnabled(player);
            playerCanEdit = canEdit(player);
        }
        MarketplaceMenuProvider provider = new MarketplaceMenuProvider(playerCanEdit, editModeEnabled);
        Services.PLATFORM.openMenu(player, provider, (RegistryFriendlyByteBuf buf) -> {
            buf.writeBoolean(playerCanEdit);
            buf.writeBoolean(editModeEnabled);
        });
        sendSnapshot(player, encodedSnapshot, offerViewStates, playerCanEdit, editModeEnabled);
        RegistriesInit.MARKETPLACE_OPEN_TRIGGER.get().trigger(player);
    }

    public void onPlayerLogin(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (player.entityTags().contains(EDIT_MODE_TAG)) {
            if (canEdit(player)) {
                activeEditModePlayers.add(player.getUUID());
            } else {
                player.removeTag(EDIT_MODE_TAG);
            }
        }
        if (MarketplaceConfig.ENABLE_MARKETPLACE.get()
                && MarketplaceConfig.SHOW_FIRST_JOIN_HINT.get()
                && !player.entityTags().contains("marketblocks.seen_marketplace_hint")) {
            player.addTag("marketblocks.seen_marketplace_hint");
            MutableComponent keyComponent = Component.keybind("key.marketblocks.open_marketplace")
                    .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
            MutableComponent hint = Component.translatable("message.marketblocks.marketplace.first_join_hint", keyComponent)
                    .withStyle(style -> style.withColor(ChatFormatting.GRAY)
                            .withClickEvent(new ClickEvent.RunCommand("/marketblocks marketplace"))
                            .withHoverEvent(new HoverEvent.ShowText(
                                    Component.translatable("message.marketblocks.marketplace.first_join_hint.tooltip"))));
            player.sendSystemMessage(hint);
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
            flushPendingBuyerPurchase(flushed, this.server);
        }
    }

    private void flushPendingBuyerPurchase(PendingMarketplacePurchase pending, MinecraftServer serverRef) {
        if (serverRef == null || pending.totalCount <= 0 || !MarketplaceConfig.BUYER_CHAT_MESSAGE.get()) {
            return;
        }
        if (MarketplaceConfig.BROADCAST_PURCHASE_TO_ALL.get()) {
            Component msg = Component.translatable("message.marketblocks.purchase_success.global",
                    pending.playerDisplayName, pending.totalCount, pending.resultItem.getHoverName())
                    .withStyle(ChatFormatting.GREEN);
            serverRef.getPlayerList().broadcastSystemMessage(msg, false);
        } else {
            ServerPlayer target = serverRef.getPlayerList().getPlayer(pending.playerId);
            if (target != null) {
                Component msg = Component.translatable("message.marketblocks.purchase_success",
                        pending.totalCount, pending.resultItem.getHoverName())
                        .withStyle(ChatFormatting.GREEN);
                target.sendSystemMessage(msg);
            }
        }
    }

    public void syncOpenViewers(ServerPlayer source) {
        if (source == null) {
            return;
        }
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
                              boolean canEditFlag, boolean editModeEnabled) {
        sendSnapshot(player, encodedSnapshot, MarketplaceSyncPacket.encodeOfferViewStates(offerViewStates), canEditFlag, editModeEnabled);
    }

    private void sendSnapshot(ServerPlayer player, CompoundTag encodedSnapshot, CompoundTag encodedOfferViewStates,
                              boolean canEditFlag, boolean editModeEnabled) {
        if (player == null || encodedSnapshot == null) {
            return;
        }
        NetworkHandler.sendToPlayer(player, new MarketplaceSyncPacket(
                encodedSnapshot,
                encodedOfferViewStates == null ? new CompoundTag() : encodedOfferViewStates,
                canEditFlag,
                editModeEnabled));
    }

    private ViewerSyncBatch collectSyncBatchForSourceLocked(ServerPlayer source, long gameTime) {
        if (source == null || source.level() == null || source.level().getServer() == null || registryAccess == null) {
            return ViewerSyncBatch.empty();
        }

        List<ServerPlayer> otherOpenViewers = new ArrayList<>();
        for (ServerPlayer player : source.level().getServer().getPlayerList().getPlayers()) {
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

    private ViewerSyncBatch collectSyncBatchLocked(ServerPlayer source, List<ServerPlayer> otherViewers, long gameTime) {
        MarketplaceData snapshot = data.copy();
        CompoundTag encodedSnapshot = encodeSnapshot(snapshot);
        if (encodedSnapshot == null) {
            return ViewerSyncBatch.empty();
        }

        int pageCount = snapshot.size();
        Map<UUID, MarketplaceOfferViewState> sharedStates = !hasAnyPerPlayerDailyLimit()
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

        return new ViewerSyncBatch(encodedSnapshot, pageCount, targets);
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
                menu.refreshCurrentTradingOffer();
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

    private void awaitPendingSave() {
        Future<?> pending = this.lastSaveFuture;
        if (pending == null || pending.isDone()) {
            return;
        }
        try {
            pending.get(5, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException ex) {
            LOGGER.warn("Timed out waiting for pending marketplace save", ex);
        }
    }

    public void onDatapackReload() {
        synchronized (lock) {
            if (!initialized || !MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
                return;
            }
            if (dirty) {
                saveNow();
            }
        }
        awaitPendingSave();
        reload();
    }

    public ReloadResult reload() {
        awaitPendingSave();
        ViewerSyncBatch viewerSyncBatch = ViewerSyncBatch.empty();
        List<ServerPlayer> viewersToClose = Collections.emptyList();
        ReloadResult result;
        synchronized (lock) {
            if (!initialized) {
                return new ReloadResult(true, 0, 0, null);
            }
            if (!MarketplaceConfig.ENABLE_MARKETPLACE.get()) {
                data = MarketplaceData.empty();
                dirty = false;
                resetRuntimeUpkeepMarkers();
                if (this.server != null) {
                    List<ServerPlayer> openViewers = new ArrayList<>();
                    for (ServerPlayer player : this.server.getPlayerList().getPlayers()) {
                        if (player.containerMenu instanceof MarketplaceMenu) {
                            openViewers.add(player);
                        }
                    }
                    viewersToClose = openViewers;
                }
                result = new ReloadResult(true, 0, 0, null);
            } else {
                ensureStorageDirectory();
                result = loadFromDisk(false);
                if (result.success()) {
                    long gameTime = currentGameTime();
                    if (applyRuntimeUpkeepIfNeeded(gameTime, currentDay())) {
                        markDirty();
                    }
                    viewerSyncBatch = collectOpenViewerSyncBatchLocked(gameTime);
                }
            }
        }
        for (ServerPlayer player : viewersToClose) {
            player.closeContainer();
            player.sendSystemMessage(Component.translatable("message.marketblocks.marketplace.disabled")
                    .withStyle(ChatFormatting.RED));
        }
        dispatchViewerSyncBatch(viewerSyncBatch);
        return result;
    }

    private ReloadResult loadFromDisk(boolean initialLoad) {
        if (configFile == null || registryAccess == null) {
            return new ReloadResult(false, 0, 0, "Marketplace storage not initialized");
        }
        resetRuntimeUpkeepMarkers();

        Path backupFile = backupFile();
        if (!Files.exists(configFile) && !Files.exists(backupFile)) {
            return initializeMissingMarketplaceFile(initialLoad);
        }

        if (Files.exists(configFile)) {
            ParseOutcome primary = parseDataFile(configFile);
            if (primary.success()) {
                data = primary.data();
                dirty = false;
                return new ReloadResult(true, primary.skippedPages(), primary.skippedOffers(), null);
            }
            // Never overwrite a manually edited file with .bak on /mb admin reload.
            if (!initialLoad) {
                return new ReloadResult(false, 0, 0, primary.errorMessage());
            }
            preserveCorruptPrimaryFile();
        }

        if (Files.exists(backupFile)) {
            ParseOutcome backup = parseDataFile(backupFile);
            if (backup.success()) {
                LOGGER.warn("Primary marketplace file is invalid. Restoring from backup {}", backupFile);
                data = backup.data();
                dirty = false;
                try {
                    Files.copy(backupFile, configFile, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ex) {
                    LOGGER.error("Could not restore backup {} to {}", backupFile, configFile, ex);
                }
                return new ReloadResult(true, backup.skippedPages(), backup.skippedOffers(), null);
            }
        }

        LOGGER.error("No valid marketplace data found. Starting with empty data.");
        data = MarketplaceData.empty();
        dirty = false;
        return new ReloadResult(false, 0, 0, "No valid marketplace data found");
    }

    private ReloadResult initializeMissingMarketplaceFile(boolean initialLoad) {
        Path templateFile = defaultTemplateFile();
        if (templateFile != null && Files.exists(templateFile)) {
            ParseOutcome template = parseDataFile(templateFile);
            if (template.success()) {
                data = template.data();
                LOGGER.info("Initialized marketplace from default template {}", templateFile);
                markDirtyAndSaveNow();
                return new ReloadResult(true, template.skippedPages(), template.skippedOffers(), null);
            }
            LOGGER.error("Default marketplace template {} could not be loaded: {}", templateFile, template.errorMessage());
            // Keep world file absent so fixing the template allows re-import on next start or reload.
            data = MarketplaceData.empty();
            dirty = false;
            return new ReloadResult(initialLoad, 0, 0, template.errorMessage());
        }
        data = MarketplaceData.empty();
        markDirtyAndSaveNow();
        return new ReloadResult(true, 0, 0, null);
    }

    private void preserveCorruptPrimaryFile() {
        if (configFile == null || !Files.exists(configFile)) {
            return;
        }
        Path corruptFile = configFile.resolveSibling(FILE_NAME + CORRUPT_FILE_SUFFIX);
        try {
            Files.copy(configFile, corruptFile, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.warn("Copied invalid marketplace file to {} before attempting backup restore", corruptFile);
        } catch (IOException ex) {
            LOGGER.error("Could not preserve invalid marketplace file {}", configFile, ex);
        }
    }

    private void ensureStorageDirectory() {
        if (configFile == null) {
            return;
        }
        Path dir = configFile.getParent();
        if (dir != null && !Files.exists(dir)) {
            try {
                Files.createDirectories(dir);
            } catch (IOException e) {
                LOGGER.error("Could not create directory {}", dir, e);
            }
        }
    }

    private Path defaultTemplateFile() {
        Path configDir = Services.PLATFORM.getConfigDirectory();
        if (configDir == null) {
            return null;
        }
        return configDir.resolve("marketblocks").resolve(DEFAULT_TEMPLATE_FILE_NAME);
    }

    private Future<?> saveNow() {
        if (configFile == null || registryAccess == null || ioExecutor == null || ioExecutor.isShutdown()) {
            return null;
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

        Future<?> submitted = ioExecutor.submit(() -> {
            boolean success = false;
            try {
                Path parentDir = targetFile.getParent();
                if (parentDir != null) {
                    Files.createDirectories(parentDir);
                }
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
        this.lastSaveFuture = submitted;
        return submitted;
    }

    private ParseOutcome parseDataFile(Path file) {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement rootElement = JsonParser.parseReader(reader);
            if (rootElement == null || !rootElement.isJsonObject()) {
                String message = "Root element must be a JSON object";
                LOGGER.error("Error loading marketplace file {}: {}", file, message);
                return ParseOutcome.failure(message);
            }

            JsonObject root = rootElement.getAsJsonObject();
            JsonElement pagesElement = root.get("pages");
            if (pagesElement == null || pagesElement.isJsonNull()) {
                return ParseOutcome.success(MarketplaceData.empty(), 0, 0);
            }
            if (!pagesElement.isJsonArray()) {
                String message = "'pages' must be a JSON array";
                LOGGER.error("Error loading marketplace file {}: {}", file, message);
                return ParseOutcome.failure(message);
            }

            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registryAccess);
            JsonArray pagesArray = pagesElement.getAsJsonArray();
            List<MarketplacePage> parsedPages = new ArrayList<>();
            Set<String> seenPageNames = new HashSet<>();
            Set<UUID> seenOfferIds = new HashSet<>();
            int skippedPages = 0;
            int skippedOffers = 0;

            for (int pageIndex = 0; pageIndex < pagesArray.size(); pageIndex++) {
                if (parsedPages.size() >= MAX_PAGES) {
                    skippedPages += pagesArray.size() - pageIndex;
                    LOGGER.warn("Skipping remaining pages in {}: page limit {} reached", file.getFileName(), MAX_PAGES);
                    break;
                }

                JsonElement pageElement = pagesArray.get(pageIndex);
                if (pageElement == null || !pageElement.isJsonObject()) {
                    skippedPages++;
                    LOGGER.warn("Skipping invalid page #{} in {}: expected JSON object", pageIndex + 1, file.getFileName());
                    continue;
                }

                JsonObject pageObject = pageElement.getAsJsonObject();
                JsonElement nameElement = pageObject.get("name");
                if (nameElement == null || !nameElement.isJsonPrimitive() || !nameElement.getAsJsonPrimitive().isString()) {
                    skippedPages++;
                    LOGGER.warn("Skipping page #{} in {}: missing string 'name'", pageIndex + 1, file.getFileName());
                    continue;
                }

                String pageName = normalizePageName(nameElement.getAsString());
                if (pageName.isEmpty() || pageName.length() > MAX_PAGE_NAME_LENGTH) {
                    skippedPages++;
                    LOGGER.warn("Skipping page #{} in {}: invalid name '{}' (must be 1..{} chars)",
                            pageIndex + 1, file.getFileName(), pageName, MAX_PAGE_NAME_LENGTH);
                    continue;
                }
                if (!seenPageNames.add(pageName.toLowerCase(Locale.ROOT))) {
                    skippedPages++;
                    LOGGER.warn("Skipping duplicate page '{}' in {}", pageName, file.getFileName());
                    continue;
                }

                List<MarketplaceOffer> parsedOffers = new ArrayList<>();
                JsonElement offersElement = pageObject.get("offers");
                if (offersElement != null && !offersElement.isJsonNull()) {
                    if (!offersElement.isJsonArray()) {
                        skippedPages++;
                        LOGGER.warn("Skipping page '{}' in {}: 'offers' must be a JSON array", pageName, file.getFileName());
                        continue;
                    }
                    JsonArray offersArray = offersElement.getAsJsonArray();
                    for (int offerIndex = 0; offerIndex < offersArray.size(); offerIndex++) {
                        if (parsedOffers.size() >= MAX_OFFERS_PER_PAGE) {
                            skippedOffers += offersArray.size() - offerIndex;
                            LOGGER.warn("Skipping remaining offers on page '{}' in {}: limit {} reached",
                                    pageName, file.getFileName(), MAX_OFFERS_PER_PAGE);
                            break;
                        }
                        JsonElement offerElement = offersArray.get(offerIndex);
                        DataResult<MarketplaceOffer> offerResult = MarketplaceOffer.CODEC.parse(ops, offerElement);
                        if (offerResult.result().isEmpty()) {
                            skippedOffers++;
                            String error = offerResult.error().map(DataResult.Error::message).orElse("unknown parse error");
                            LOGGER.warn("Skipping invalid offer #{} on page '{}' in {}: {}",
                                    offerIndex + 1, pageName, file.getFileName(), error);
                            continue;
                        }
                        MarketplaceOffer offer = offerResult.result().get();
                        DataResult<Void> validation = offer.validate();
                        if (validation.error().isPresent()) {
                            skippedOffers++;
                            LOGGER.warn("Skipping invalid offer #{} on page '{}' in {}: {}",
                                    offerIndex + 1, pageName, file.getFileName(), validation.error().get().message());
                            continue;
                        }
                        if (!seenOfferIds.add(offer.id())) {
                            UUID replacementId = UUID.randomUUID();
                            seenOfferIds.add(replacementId);
                            LOGGER.warn("Duplicate offer UUID {} on page '{}' in {}; assigned {}",
                                    offer.id(), pageName, file.getFileName(), replacementId);
                            offer = new MarketplaceOffer(replacementId, offer.result(), offer.originalPayments(),
                                    offer.limits(), offer.pricing(), offer.runtimeState());
                        }
                        parsedOffers.add(offer);
                    }
                }
                parsedPages.add(new MarketplacePage(pageName, parsedOffers));
            }

            return ParseOutcome.success(new MarketplaceData(parsedPages), skippedPages, skippedOffers);
        } catch (IOException | JsonParseException | IllegalArgumentException ex) {
            LOGGER.error("Could not read marketplace file {}", file, ex);
            return ParseOutcome.failure(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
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
        if (!dirty) {
            dirty = true;
            ticksSinceSave = 0;
        }
    }

    private void markDirtyAndSaveNow() {
        dirty = true;
        ticksSinceSave = 0;
        saveNow();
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
        MinecraftServer currentServer = this.server;
        if (currentServer == null) {
            return 0L;
        }
        return currentServer.overworld().getGameTime();
    }

    private long currentDay() {
        if (MarketplaceConfig.DAILY_RESET_MODE.get() == DailyResetMode.REAL_DAY) {
            return MarketplaceRuntimeMath.computeRealDay();
        }
        MinecraftServer currentServer = this.server;
        if (currentServer == null) {
            return 0L;
        }
        return MarketplaceRuntimeMath.computeMinecraftDay(currentServer.overworld().getDefaultClockTime());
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

    private boolean isGlobalDailyLimit(OfferLimit limit) {
        return limit != null && limit.isGlobalDailyLimit();
    }

    private boolean hasAnyPerPlayerDailyLimit() {
        for (MarketplacePage page : data.internalPages()) {
            for (MarketplaceOffer offer : page.internalOffers()) {
                OfferLimit limit = offer.limits();
                if (limit != null && !limit.isUnlimited() && limit.dailyLimit().isPresent() && !isGlobalDailyLimit(limit)) {
                    return true;
                }
            }
        }
        return false;
    }

    private int getMaximumPurchasableFromLimits(MarketplaceOffer offer, UUID playerId) {
        if (offer == null) {
            return 0;
        }
        return MarketplaceRuntimeMath.computeRemainingPurchases(
                offer.limits(), offer.runtimeState(), playerId, isGlobalDailyLimit(offer.limits()));
    }

    private int getPurchasedToday(MarketplaceOffer offer, UUID playerId) {
        MarketplaceOfferRuntimeState state = offer.runtimeState();
        return isGlobalDailyLimit(offer.limits()) ? state.purchasedTodayGlobal() : state.purchasedTodayForPlayer(playerId);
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

    private boolean applyRuntimeUpkeep(MarketplaceOffer offer, long gameTime, long day) {
        if (offer == null) {
            return false;
        }

        OfferLimit limit = offer.limits();
        MarketplaceOfferRuntimeState state = offer.runtimeState();
        MarketplaceOfferRuntimeState.Builder b = state.toBuilder();

        if (!limit.isUnlimited() && limit.dailyLimit().isPresent()) {
            if (day > 0L && state.lastDailyResetDay() != day) {
                b.purchasedTodayGlobal(0)
                        .purchasedTodayByPlayer(Collections.emptyMap())
                        .lastDailyResetDay(day);
            }
        } else if (state.purchasedTodayGlobal() != 0 || !state.purchasedTodayByPlayer().isEmpty() || state.lastDailyResetDay() != 0L) {
            b.purchasedTodayGlobal(0)
                    .purchasedTodayByPlayer(Collections.emptyMap())
                    .lastDailyResetDay(0L);
        }

        if (!limit.isUnlimited() && limit.stockLimit().isPresent()) {
            int maxStock = limit.stockLimit().get();
            int currentStock = state.stockRemaining().orElse(maxStock);
            if (currentStock > maxStock) {
                b.stockRemaining(maxStock);
                currentStock = maxStock;
            } else if (state.stockRemaining().isEmpty()) {
                b.stockRemaining(currentStock);
            }

            if (limit.restockSeconds().isPresent() && currentStock < maxStock) {
                MarketplaceRuntimeMath.RestockResult restockResult = MarketplaceRuntimeMath.applyRestock(
                        currentStock,
                        maxStock,
                        state.lastRestockGameTime(),
                        gameTime,
                        limit.restockSeconds().get(),
                        limit.effectiveRestockAmount(),
                        limit.isRestockFull());
                if (restockResult.changed()) {
                    b.stockRemaining(restockResult.stockRemaining())
                            .lastRestockGameTime(restockResult.lastRestockGameTime());
                }
            }
        } else {
            if (state.stockRemaining().isPresent()) {
                b.stockRemaining(null);
            }
            if (state.lastRestockGameTime() != 0L) {
                b.lastRestockGameTime(0L);
            }
        }

        boolean saleExpired = state.salePercent().isPresent()
                && state.saleEndTimestamp() > 0L
                && System.currentTimeMillis() >= state.saleEndTimestamp();
        long resumeGameTime = gameTime;
        if (saleExpired) {
            long ticksSinceSaleEnd = Math.max(0L, (System.currentTimeMillis() - state.saleEndTimestamp()) / 50L);
            resumeGameTime = Math.max(0L, gameTime - ticksSinceSaleEnd);
            b.salePercent(null).saleEndTimestamp(0L);
        }
        boolean saleActive = !saleExpired && state.isSaleActive();

        if (offer.pricing().enabled()) {
            if (saleActive) {
                if (!Config.FREEZE_DYNAMIC_PRICING_DURING_SALE.get()
                        && (Double.compare(state.demandLevel(), 0.0) != 0
                                || Double.compare(state.temperature(), 0.0) != 0
                                || state.lockedMultiplier().isPresent())) {
                    b.demandLevel(0.0)
                            .temperature(0.0)
                            .lockedMultiplier(null)
                            .lastDemandUpdateGameTime(gameTime)
                            .lastTemperatureUpdateGameTime(0L);
                }
            } else {
                double workingDemand = state.demandLevel();
                long workingLastDemandTime = state.lastDemandUpdateGameTime();
                double workingTemp = state.temperature();
                long workingLastTempTime = state.lastTemperatureUpdateGameTime();
                Double workingLocked = state.lockedMultiplier().orElse(null);

                if (saleExpired) {
                    if (Config.FREEZE_DYNAMIC_PRICING_DURING_SALE.get()) {
                        workingLastDemandTime = resumeGameTime;
                        workingLastTempTime = workingTemp > 0.0 ? resumeGameTime : 0L;
                        b.lastDemandUpdateGameTime(resumeGameTime)
                                .lastTemperatureUpdateGameTime(workingLastTempTime);
                    } else {
                        workingDemand = 0.0;
                        workingTemp = 0.0;
                        workingLocked = null;
                        workingLastDemandTime = resumeGameTime;
                        workingLastTempTime = 0L;
                        b.demandLevel(0.0)
                                .temperature(0.0)
                                .lockedMultiplier(null)
                                .lastDemandUpdateGameTime(resumeGameTime)
                                .lastTemperatureUpdateGameTime(0L);
                    }
                }

                double effectiveDemand = workingDemand;
                if (workingLastDemandTime <= 0L || workingLastDemandTime > gameTime) {
                    b.lastDemandUpdateGameTime(gameTime);
                } else {
                    double decayedDemand = MarketplaceRuntimeMath.computeDemandLevelAfterTimeDecay(
                            workingDemand,
                            workingLastDemandTime,
                            gameTime,
                            MarketplaceConfig.getDaysToMin(offer.pricing().volatility()));
                    // Only commit meaningful demand decay to avoid rewriting state and syncing viewers every second.
                    boolean meaningfulDecay = Math.abs(decayedDemand - workingDemand) >= MIN_DECAY_DELTA
                            || (decayedDemand == MarketplaceRuntimeMath.MIN_DEMAND_LEVEL
                                    && workingDemand > MarketplaceRuntimeMath.MIN_DEMAND_LEVEL);
                    if (meaningfulDecay) {
                        b.demandLevel(decayedDemand).lastDemandUpdateGameTime(gameTime);
                        effectiveDemand = decayedDemand;
                    }
                }

                if (workingTemp > 0.0) {
                    if (workingLastTempTime <= 0L || workingLastTempTime > gameTime) {
                        b.lastTemperatureUpdateGameTime(gameTime);
                    } else {
                        double decayedTemp = MarketplaceRuntimeMath.computeTemperatureAfterTimeDecay(
                                workingTemp,
                                workingLastTempTime,
                                gameTime,
                                MarketplaceConfig.getTemperatureCooldownSeconds());
                        if (decayedTemp <= MarketplaceRuntimeMath.MIN_TEMPERATURE) {
                            b.temperature(0.0).lastTemperatureUpdateGameTime(0L);
                        }
                    }
                } else if (workingLastTempTime != 0L) {
                    b.lastTemperatureUpdateGameTime(0L);
                }

                double nextLocked = MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(
                        offer.pricing(), effectiveDemand, workingLocked);
                if (workingLocked == null || Math.abs(nextLocked - workingLocked) >= 1e-6d) {
                    b.lockedMultiplier(nextLocked);
                }
            }
        } else {
            if (Double.compare(state.demandLevel(), 0.0) != 0) {
                b.demandLevel(0.0);
            }
            if (state.lastDemandUpdateGameTime() != 0L) {
                b.lastDemandUpdateGameTime(0L);
            }
            if (Double.compare(state.temperature(), 0.0) != 0) {
                b.temperature(0.0);
            }
            if (state.lastTemperatureUpdateGameTime() != 0L) {
                b.lastTemperatureUpdateGameTime(0L);
            }
            if (state.lockedMultiplier().isPresent()) {
                b.lockedMultiplier(null);
            }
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
        boolean globalDaily = isGlobalDailyLimit(limit);
        Optional<Integer> remainingDaily = limit.isUnlimited() || limit.dailyLimit().isEmpty()
                ? Optional.empty()
                : Optional.of(MarketplaceRuntimeMath.computeRemainingDailyPurchases(limit, state, playerId, globalDaily));
        Optional<Integer> remainingStock = limit.isUnlimited() || limit.stockLimit().isEmpty()
                ? Optional.empty()
                : Optional.of(state.stockRemaining().orElse(limit.stockLimit().get()));
        Optional<Integer> restockSecondsRemaining = MarketplaceRuntimeMath.computeSecondsUntilNextRestock(limit, state, gameTime);
        Optional<Double> activeSalePercent = state.isSaleActive() ? state.salePercent() : Optional.empty();
        Optional<Integer> saleSecondsRemaining = Optional.empty();
        if (activeSalePercent.isPresent() && state.saleEndTimestamp() > 0L) {
            long remMillis = Math.max(0L, state.saleEndTimestamp() - System.currentTimeMillis());
            saleSecondsRemaining = Optional.of((int) Math.min(Integer.MAX_VALUE, (remMillis + 999L) / 1000L));
        }
        return new MarketplaceOfferViewState(
                getMaximumPurchasableFromLimits(offer, playerId),
                remainingDaily,
                remainingStock,
                restockSecondsRemaining,
                offer.currentPriceMultiplier(),
                globalDaily,
                activeSalePercent,
                saleSecondsRemaining);
    }
}
