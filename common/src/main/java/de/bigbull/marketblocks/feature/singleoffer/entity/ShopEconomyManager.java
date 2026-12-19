package de.bigbull.marketblocks.feature.singleoffer.entity;

import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.DailyResetMode;
import de.bigbull.marketblocks.feature.marketplace.data.DemandPricing;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOfferRuntimeState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceRuntimeMath;
import de.bigbull.marketblocks.feature.marketplace.data.OfferLimit;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages purchase limits, restocking timers, and demand pricing for single-offer admin shops.
 */
public class ShopEconomyManager {
    private static final String KEY_ROOT = "ShopEconomy";
    private static final String KEY_LIMIT = "OfferLimit";
    private static final String KEY_UNLIMITED = "Unlimited";
    private static final String KEY_DAILY_LIMIT = "DailyLimit";
    private static final String KEY_STOCK_LIMIT = "StockLimit";
    private static final String KEY_RESTOCK_SECONDS = "RestockSeconds";
    private static final String KEY_RESTOCK_AMOUNT = "RestockAmount";
    private static final String KEY_RESTOCK_FULL = "RestockFull";
    private static final String KEY_GLOBAL_DAILY = "GlobalDailyLimit";
    private static final String KEY_PRICING = "DemandPricing";
    private static final String KEY_PRICING_ENABLED = "Enabled";
    private static final String KEY_PRICING_BASE = "Base";
    private static final String KEY_PRICING_MIN = "Min";
    private static final String KEY_PRICING_MAX = "Max";
    private static final String KEY_PRICING_VOLATILITY = "Volatility";
    private static final String KEY_RUNTIME = "Runtime";
    private static final String KEY_STOCK_REMAINING = "StockRemaining";
    private static final String KEY_PURCHASED_GLOBAL = "PurchasedTodayGlobal";
    private static final String KEY_LAST_RESET_DAY = "LastDailyResetDay";
    private static final String KEY_LAST_RESTOCK_TIME = "LastRestockGameTime";
    private static final String KEY_DEMAND_LEVEL = "DemandLevel";
    private static final String KEY_LAST_DEMAND_GAME_TIME = "LastDemandUpdateGameTime";
    private static final String KEY_TEMPERATURE = "Temperature";
    private static final String KEY_LAST_TEMP_GAME_TIME = "LastTempUpdateGameTime";
    private static final String KEY_LIFETIME_PURCHASES = "LifetimePurchases";
    private static final String KEY_PLAYER_PURCHASES = "PurchasedTodayByPlayer";
    private static final String KEY_SYNCED_DEMAND_MULT = "SyncedDemandMultiplier";
    private static final String KEY_LOCKED_MULTIPLIER = "LockedMultiplier";
    private static final String KEY_APPLIED_DAILY_RESET_SEQ = "AppliedDailyResetSeq";
    private static final String KEY_APPLIED_STOCK_RESET_SEQ = "AppliedStockResetSeq";
    private static final String KEY_APPLIED_PLAYER_RESET_SEQ = "AppliedPlayerResetSeq";

    private static final double MIN_DECAY_DELTA = 1e-4;

    private final SingleOfferShopBlockEntity shopEntity;

    private OfferLimit offerLimit = OfferLimit.unlimited();
    private boolean globalDailyLimit = false;
    private DemandPricing demandPricing = DemandPricing.disabled();
    private MarketplaceOfferRuntimeState runtimeState = MarketplaceOfferRuntimeState.empty();
    private double syncedDemandMultiplier = 1.0d;
    private long lastUpkeepGameTime = Long.MIN_VALUE;
    private long lastUpkeepDay = Long.MIN_VALUE;
    private long appliedDailyResetSeq = 0L;
    private long appliedStockResetSeq = 0L;
    private long appliedPlayerDailyResetSeq = 0L;

    public ShopEconomyManager(SingleOfferShopBlockEntity shopEntity) {
        this.shopEntity = shopEntity;
    }

    public static long currentDay(@Nullable Level level) {
        if (SingleOfferConfig.DAILY_RESET_MODE.get() == DailyResetMode.REAL_DAY) {
            return MarketplaceRuntimeMath.computeRealDay();
        }
        if (level == null) {
            return 0L;
        }
        return MarketplaceRuntimeMath.computeMinecraftDay(level.getDefaultClockTime());
    }

    public long getLastDailyResetDay() {
        return runtimeState.lastDailyResetDay();
    }

    public OfferLimit getOfferLimit() {
        return offerLimit;
    }

    public boolean isGlobalDailyLimit() {
        return globalDailyLimit;
    }

    public DemandPricing getDemandPricing() {
        return demandPricing;
    }

    public boolean hasActiveLimits() {
        return shopEntity.isAdminShopEnabled() && !offerLimit.isUnlimited();
    }

    public boolean hasActivePricing() {
        return shopEntity.isAdminShopEnabled() && demandPricing.enabled();
    }

    public boolean hasVirtualStock() {
        return !hasActiveLimits() || offerLimit.stockLimit().isEmpty() || getRemainingStock() > 0;
    }

    public boolean applyRuntimeUpkeep(long gameTime, long day, boolean force) {
        if (!force && lastUpkeepGameTime == gameTime && lastUpkeepDay == day) {
            return false;
        }
        boolean saleActive = shopEntity.isSaleActive();
        lastUpkeepGameTime = gameTime;
        lastUpkeepDay = day;

        MarketplaceOfferRuntimeState state = runtimeState;
        MarketplaceOfferRuntimeState.Builder builder = state.toBuilder();

        if (!offerLimit.isUnlimited() && offerLimit.dailyLimit().isPresent()) {
            if (day > 0L && state.lastDailyResetDay() != day) {
                builder.purchasedTodayGlobal(0)
                        .purchasedTodayByPlayer(Collections.emptyMap())
                        .lastDailyResetDay(day);
            }
        } else if (state.purchasedTodayGlobal() != 0 || !state.purchasedTodayByPlayer().isEmpty()
                || state.lastDailyResetDay() != 0L) {
            builder.purchasedTodayGlobal(0)
                    .purchasedTodayByPlayer(Collections.emptyMap())
                    .lastDailyResetDay(0L);
        }

        if (!offerLimit.isUnlimited() && offerLimit.stockLimit().isPresent()) {
            int maxStock = offerLimit.stockLimit().get();
            int currentStock = state.stockRemaining().orElse(maxStock);
            if (currentStock > maxStock) {
                builder.stockRemaining(maxStock);
                currentStock = maxStock;
            } else if (state.stockRemaining().isEmpty()) {
                builder.stockRemaining(currentStock);
            }

            if (offerLimit.restockSeconds().isPresent() && currentStock < maxStock) {
                MarketplaceRuntimeMath.RestockResult restockResult = MarketplaceRuntimeMath.applyRestock(
                        currentStock, maxStock, state.lastRestockGameTime(), gameTime,
                        offerLimit.restockSeconds().get(),
                        offerLimit.effectiveRestockAmount(),
                        offerLimit.isRestockFull());
                if (restockResult.changed()) {
                    builder.stockRemaining(restockResult.stockRemaining())
                            .lastRestockGameTime(restockResult.lastRestockGameTime());
                }
            }
        } else {
            if (state.stockRemaining().isPresent()) {
                builder.stockRemaining(null);
            }
            if (state.lastRestockGameTime() != 0L) {
                builder.lastRestockGameTime(0L);
            }
        }

        if (demandPricing.enabled()) {
            if (saleActive) {
                if (!Config.FREEZE_DYNAMIC_PRICING_DURING_SALE.get()
                        && (Double.compare(state.demandLevel(), 0.0) != 0
                                || Double.compare(state.temperature(), 0.0) != 0
                                || state.lockedMultiplier().isPresent())) {
                    builder.demandLevel(0.0)
                            .temperature(0.0)
                            .lockedMultiplier(null)
                            .lastDemandUpdateGameTime(gameTime)
                            .lastTemperatureUpdateGameTime(0L);
                }
            } else {
                double effectiveDemand = state.demandLevel();
                if (state.lastDemandUpdateGameTime() <= 0L || state.lastDemandUpdateGameTime() > gameTime) {
                    builder.lastDemandUpdateGameTime(gameTime);
                } else {
                    double decayedDemand = MarketplaceRuntimeMath.computeDemandLevelAfterTimeDecay(
                            state.demandLevel(),
                            state.lastDemandUpdateGameTime(),
                            gameTime,
                            SingleOfferConfig.getDaysToMin(demandPricing.volatility()));
                    boolean meaningfulDecay = Math.abs(decayedDemand - state.demandLevel()) >= MIN_DECAY_DELTA
                            || (decayedDemand == MarketplaceRuntimeMath.MIN_DEMAND_LEVEL
                                    && state.demandLevel() > MarketplaceRuntimeMath.MIN_DEMAND_LEVEL);
                    if (meaningfulDecay) {
                        builder.demandLevel(decayedDemand).lastDemandUpdateGameTime(gameTime);
                        effectiveDemand = decayedDemand;
                    }
                }

                if (state.temperature() > 0.0) {
                    if (state.lastTemperatureUpdateGameTime() <= 0L || state.lastTemperatureUpdateGameTime() > gameTime) {
                        builder.lastTemperatureUpdateGameTime(gameTime);
                    } else {
                        double decayedTemp = MarketplaceRuntimeMath.computeTemperatureAfterTimeDecay(
                                state.temperature(),
                                state.lastTemperatureUpdateGameTime(),
                                gameTime,
                                SingleOfferConfig.getTemperatureCooldownSeconds());
                        if (decayedTemp <= MarketplaceRuntimeMath.MIN_TEMPERATURE) {
                            builder.temperature(0.0).lastTemperatureUpdateGameTime(0L);
                        }
                    }
                } else if (state.lastTemperatureUpdateGameTime() != 0L) {
                    builder.lastTemperatureUpdateGameTime(0L);
                }

                double nextLocked = MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(
                        demandPricing, effectiveDemand, state.lockedMultiplier().orElse(null));
                if (state.lockedMultiplier().isEmpty() || Math.abs(nextLocked - state.lockedMultiplier().get()) >= 1e-6d) {
                    builder.lockedMultiplier(nextLocked);
                }
            }
        } else {
            if (Double.compare(state.demandLevel(), 0.0) != 0) {
                builder.demandLevel(0.0);
            }
            if (state.lastDemandUpdateGameTime() != 0L) {
                builder.lastDemandUpdateGameTime(0L);
            }
            if (Double.compare(state.temperature(), 0.0) != 0) {
                builder.temperature(0.0);
            }
            if (state.lastTemperatureUpdateGameTime() != 0L) {
                builder.lastTemperatureUpdateGameTime(0L);
            }
            if (state.lockedMultiplier().isPresent()) {
                builder.lockedMultiplier(null);
            }
        }

        MarketplaceOfferRuntimeState updated = builder.build();
        if (!updated.equals(state)) {
            runtimeState = updated;
            return true;
        }
        return false;
    }

    public double getSyncedDemandMultiplier() {
        return syncedDemandMultiplier;
    }

    public void markDemandMultiplierSynced() {
        this.syncedDemandMultiplier = getDemandMultiplier();
    }

    public double getDemandMultiplier() {
        if (!hasActivePricing()) {
            return 1.0d;
        }
        if (shopEntity.getLevel() != null && shopEntity.getLevel().isClientSide()) {
            return syncedDemandMultiplier;
        }
        return computeServerDemandMultiplier();
    }

    private double computeServerDemandMultiplier() {
        if (!demandPricing.enabled()) {
            return 1.0d;
        }
        if (shopEntity.isSaleActive()) {
            if (!Config.FREEZE_DYNAMIC_PRICING_DURING_SALE.get()) {
                return MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(demandPricing, 0.0, null);
            }
            return runtimeState.lockedMultiplier().orElseGet(() ->
                    MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(demandPricing, runtimeState.demandLevel(), null));
        }
        long gameTime = shopEntity.getLevel() != null ? shopEntity.getLevel().getGameTime() : 0L;
        long lastUpdate = runtimeState.lastDemandUpdateGameTime();
        double currentDemand = (lastUpdate > 0L && gameTime > lastUpdate)
                ? MarketplaceRuntimeMath.computeDemandLevelAfterTimeDecay(
                        runtimeState.demandLevel(), lastUpdate, gameTime,
                        SingleOfferConfig.getDaysToMin(demandPricing.volatility()))
                : runtimeState.demandLevel();
        return MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(
                demandPricing, currentDemand, runtimeState.lockedMultiplier().orElse(null));
    }

    public double getEffectivePriceMultiplier() {
        if (!shopEntity.isAdminShopEnabled()) {
            return 1.0d;
        }
        Double salePercent = shopEntity.getSalePercent();
        if (shopEntity.isSaleActive() && salePercent != null) {
            return MarketplaceRuntimeMath.computeSaleMultiplier(salePercent);
        }
        return getDemandMultiplier();
    }

    public void onSaleStarted(long gameTime, long day, boolean wasSaleActive) {
        if (!demandPricing.enabled()) {
            return;
        }
        if (Config.FREEZE_DYNAMIC_PRICING_DURING_SALE.get()) {
            if (!wasSaleActive) {
                applyRuntimeUpkeep(gameTime, day, true);
            }
            runtimeState = runtimeState.toBuilder()
                    .lastDemandUpdateGameTime(gameTime)
                    .lastTemperatureUpdateGameTime(runtimeState.temperature() > 0.0 ? gameTime : 0L)
                    .build();
        } else {
            runtimeState = runtimeState.toBuilder()
                    .demandLevel(0.0)
                    .temperature(0.0)
                    .lockedMultiplier(null)
                    .lastDemandUpdateGameTime(gameTime)
                    .lastTemperatureUpdateGameTime(0L)
                    .build();
        }
        lastUpkeepGameTime = Long.MIN_VALUE;
        lastUpkeepDay = Long.MIN_VALUE;
    }

    public void onSaleEnded(long gameTime, long day, long saleEndGameTick) {
        if (!demandPricing.enabled()) {
            return;
        }
        long resumeGameTime = (saleEndGameTick > 0L && saleEndGameTick <= gameTime) ? saleEndGameTick : gameTime;
        if (Config.FREEZE_DYNAMIC_PRICING_DURING_SALE.get()) {
            runtimeState = runtimeState.toBuilder()
                    .lastDemandUpdateGameTime(resumeGameTime)
                    .lastTemperatureUpdateGameTime(runtimeState.temperature() > 0.0 ? resumeGameTime : 0L)
                    .build();
        } else {
            runtimeState = runtimeState.toBuilder()
                    .demandLevel(0.0)
                    .temperature(0.0)
                    .lockedMultiplier(null)
                    .lastDemandUpdateGameTime(resumeGameTime)
                    .lastTemperatureUpdateGameTime(0L)
                    .build();
        }
        lastUpkeepGameTime = Long.MIN_VALUE;
        lastUpkeepDay = Long.MIN_VALUE;
        applyRuntimeUpkeep(gameTime, day, true);
    }

    public int getRemainingPurchases(@Nullable UUID playerId) {
        if (!hasActiveLimits()) {
            return Integer.MAX_VALUE;
        }
        return MarketplaceRuntimeMath.computeRemainingPurchases(offerLimit, runtimeState, playerId, globalDailyLimit);
    }

    public int getRemainingPurchasesForNpc() {
        if (!hasActiveLimits()) {
            return Integer.MAX_VALUE;
        }
        int remaining = Integer.MAX_VALUE;
        if (offerLimit.stockLimit().isPresent()) {
            remaining = Math.min(remaining, Math.max(0, runtimeState.stockRemaining().orElse(offerLimit.stockLimit().get())));
        }
        if (globalDailyLimit && offerLimit.dailyLimit().isPresent()) {
            remaining = Math.min(remaining, Math.max(0, offerLimit.dailyLimit().get() - runtimeState.purchasedTodayGlobal()));
        }
        return remaining;
    }

    public int getRemainingDaily(@Nullable UUID playerId) {
        if (!hasActiveLimits() || offerLimit.dailyLimit().isEmpty()) {
            return -1;
        }
        int used = globalDailyLimit
                ? runtimeState.purchasedTodayGlobal()
                : (playerId != null ? runtimeState.purchasedTodayForPlayer(playerId) : 0);
        return Math.max(0, offerLimit.dailyLimit().get() - used);
    }

    public int getRemainingStock() {
        if (!hasActiveLimits() || offerLimit.stockLimit().isEmpty()) {
            return -1;
        }
        return Math.max(0, runtimeState.stockRemaining().orElse(offerLimit.stockLimit().get()));
    }

    public int getSecondsUntilRestock(long gameTime) {
        if (!hasActiveLimits()) {
            return -1;
        }
        return MarketplaceRuntimeMath.computeSecondsUntilNextRestock(offerLimit, runtimeState, gameTime).orElse(-1);
    }

    public void recordPurchase(@Nullable UUID buyerId, int amount, long gameTime, long day, boolean isPlayer) {
        if (!shopEntity.isAdminShopEnabled() || amount <= 0) {
            return;
        }
        boolean saleActive = shopEntity.isSaleActive();
        MarketplaceOfferRuntimeState state = runtimeState;
        MarketplaceOfferRuntimeState.Builder builder = state.toBuilder();

        if (!offerLimit.isUnlimited()) {
            if (offerLimit.stockLimit().isPresent()) {
                int maxStock = offerLimit.stockLimit().get();
                int previousStock = state.stockRemaining().orElse(maxStock);
                builder.stockRemaining(Math.max(0, previousStock - amount));
                if (offerLimit.restockSeconds().isPresent()
                        && (previousStock >= maxStock || state.lastRestockGameTime() <= 0L)) {
                    builder.lastRestockGameTime(gameTime);
                }
            }
            if (offerLimit.dailyLimit().isPresent()) {
                if (globalDailyLimit) {
                    builder.purchasedTodayGlobal(state.purchasedTodayGlobal() + amount);
                } else if (isPlayer && buyerId != null) {
                    Map<UUID, Integer> updated = new HashMap<>(state.purchasedTodayByPlayer());
                    updated.put(buyerId, state.purchasedTodayForPlayer(buyerId) + amount);
                    builder.purchasedTodayByPlayer(updated);
                }
                if (day > 0L) {
                    builder.lastDailyResetDay(day);
                }
            }
        }

        if (demandPricing.enabled() && !saleActive) {
            Volatility volatility = demandPricing.volatility();
            long lastDemandUpdate = state.lastDemandUpdateGameTime();
            double currentDemand = (lastDemandUpdate > 0L && gameTime > lastDemandUpdate)
                    ? MarketplaceRuntimeMath.computeDemandLevelAfterTimeDecay(
                            state.demandLevel(), lastDemandUpdate, gameTime,
                            SingleOfferConfig.getDaysToMin(volatility))
                    : state.demandLevel();

            long lastTempUpdate = state.lastTemperatureUpdateGameTime();
            double currentTemp = (lastTempUpdate > 0L && gameTime > lastTempUpdate)
                    ? MarketplaceRuntimeMath.computeTemperatureAfterTimeDecay(
                            state.temperature(), lastTempUpdate, gameTime,
                            SingleOfferConfig.getTemperatureCooldownSeconds())
                    : state.temperature();

            MarketplaceRuntimeMath.PurchasePricingResult pricingResult = MarketplaceRuntimeMath.applyPurchasePricing(
                    currentDemand,
                    currentTemp,
                    amount,
                    SingleOfferConfig.getTradesToMax(volatility),
                    SingleOfferConfig.getTemperatureTradesToMax(volatility),
                    SingleOfferConfig.getTemperatureMaxBoost());
            double nextLocked = MarketplaceRuntimeMath.resolveSteppedDemandMultiplier(
                    demandPricing, pricingResult.demandLevel(), state.lockedMultiplier().orElse(null));
            builder.demandLevel(pricingResult.demandLevel())
                    .lastDemandUpdateGameTime(gameTime)
                    .temperature(pricingResult.temperature())
                    .lastTemperatureUpdateGameTime(pricingResult.temperature() > 0.0 ? gameTime : 0L)
                    .lockedMultiplier(nextLocked);
        }

        builder.lifetimePurchases(state.lifetimePurchases() + amount);
        runtimeState = builder.build();
        lastUpkeepGameTime = Long.MIN_VALUE;
        lastUpkeepDay = Long.MIN_VALUE;
    }

    public void updateLimits(OfferLimit newLimit, boolean newGlobalDailyLimit, long gameTime, long day) {
        this.offerLimit = sanitizeOfferLimit(newLimit);
        this.globalDailyLimit = newGlobalDailyLimit;
        applyRuntimeUpkeep(gameTime, day, true);
    }

    public void updatePricing(DemandPricing newPricing, long gameTime, long day) {
        this.demandPricing = newPricing != null ? newPricing : DemandPricing.disabled();
        this.runtimeState = this.runtimeState.toBuilder().lockedMultiplier(null).build();
        applyRuntimeUpkeep(gameTime, day, true);
    }

    public void resetRuntimeState() {
        this.runtimeState = MarketplaceOfferRuntimeState.empty();
        this.syncedDemandMultiplier = demandPricing.enabled() ? demandPricing.baseMultiplier() : 1.0d;
        this.lastUpkeepGameTime = Long.MIN_VALUE;
        this.lastUpkeepDay = Long.MIN_VALUE;
    }

    public boolean resetDailyLimits(long dailySeq, long currentDay) {
        boolean changed = false;
        if (runtimeState.purchasedTodayGlobal() > 0 || !runtimeState.purchasedTodayByPlayer().isEmpty()) {
            MarketplaceOfferRuntimeState.Builder builder = runtimeState.toBuilder()
                    .purchasedTodayGlobal(0)
                    .purchasedTodayByPlayer(Collections.emptyMap());
            if (currentDay > 0L && !offerLimit.isUnlimited() && offerLimit.dailyLimit().isPresent()) {
                builder.lastDailyResetDay(currentDay);
            }
            runtimeState = builder.build();
            lastUpkeepGameTime = Long.MIN_VALUE;
            lastUpkeepDay = Long.MIN_VALUE;
            changed = true;
        }
        if (dailySeq > appliedDailyResetSeq) {
            appliedDailyResetSeq = dailySeq;
        }
        if (dailySeq > appliedPlayerDailyResetSeq) {
            appliedPlayerDailyResetSeq = dailySeq;
        }
        return changed;
    }

    public boolean resetDailyLimitsForPlayer(@Nullable UUID playerId, long playerSeq) {
        boolean changed = false;
        if (playerId != null && runtimeState.purchasedTodayForPlayer(playerId) > 0) {
            runtimeState = runtimeState.withPurchasedTodayForPlayer(playerId, 0);
            lastUpkeepGameTime = Long.MIN_VALUE;
            lastUpkeepDay = Long.MIN_VALUE;
            changed = true;
        }
        if (playerSeq > appliedPlayerDailyResetSeq) {
            appliedPlayerDailyResetSeq = playerSeq;
        }
        return changed;
    }

    public boolean resetStockLimits(long stockSeq) {
        boolean changed = false;
        if (!offerLimit.isUnlimited() && offerLimit.stockLimit().isPresent()) {
            int maxStock = offerLimit.stockLimit().get();
            if (runtimeState.stockRemaining().isEmpty()
                    || runtimeState.stockRemaining().get() != maxStock
                    || runtimeState.lastRestockGameTime() != 0L) {
                runtimeState = runtimeState.toBuilder()
                        .stockRemaining(maxStock)
                        .lastRestockGameTime(0L)
                        .build();
                lastUpkeepGameTime = Long.MIN_VALUE;
                lastUpkeepDay = Long.MIN_VALUE;
                changed = true;
            }
        }
        if (stockSeq > appliedStockResetSeq) {
            appliedStockResetSeq = stockSeq;
        }
        return changed;
    }

    public boolean applyPendingResets(ShopDirectorySavedData directory, long currentDay, GlobalPos pos) {
        boolean stateChanged = false;
        boolean seqChanged = false;

        long dailySeq = directory.getEffectiveDailyResetSeq(pos);
        if (appliedDailyResetSeq < dailySeq) {
            stateChanged |= resetDailyLimits(dailySeq, currentDay);
            seqChanged = true;
        }

        long maxPlayerSeq = appliedPlayerDailyResetSeq;
        for (Map.Entry<UUID, Long> entry : directory.getPlayerDailyResetSeq().entrySet()) {
            long seq = entry.getValue();
            if (seq > appliedPlayerDailyResetSeq) {
                if (runtimeState.purchasedTodayForPlayer(entry.getKey()) > 0) {
                    runtimeState = runtimeState.withPurchasedTodayForPlayer(entry.getKey(), 0);
                    lastUpkeepGameTime = Long.MIN_VALUE;
                    lastUpkeepDay = Long.MIN_VALUE;
                    stateChanged = true;
                }
                if (seq > maxPlayerSeq) {
                    maxPlayerSeq = seq;
                }
            }
        }
        if (maxPlayerSeq > appliedPlayerDailyResetSeq) {
            appliedPlayerDailyResetSeq = maxPlayerSeq;
            seqChanged = true;
        }

        long stockSeq = directory.getEffectiveStockResetSeq(pos);
        if (appliedStockResetSeq < stockSeq) {
            stateChanged |= resetStockLimits(stockSeq);
            seqChanged = true;
        }

        return stateChanged || seqChanged;
    }

    public static OfferLimit sanitizeOfferLimit(@Nullable OfferLimit limit) {
        if (limit == null || limit.isUnlimited()) {
            return OfferLimit.unlimited();
        }
        if (limit.dailyLimit().isEmpty() && limit.stockLimit().isEmpty() && limit.restockSeconds().isEmpty()) {
            return OfferLimit.unlimited();
        }
        return new OfferLimit(false, limit.dailyLimit().orElse(null), limit.stockLimit().orElse(null),
                limit.restockSeconds().orElse(null), null,
                limit.restockAmount().orElse(null), limit.restockFull().orElse(null));
    }

    private boolean isDefaultConfigAndState() {
        return offerLimit.isUnlimited()
                && !globalDailyLimit
                && !demandPricing.enabled()
                && Double.compare(demandPricing.baseMultiplier(), 1.0d) == 0
                && Double.compare(demandPricing.minMultiplier(), 0.25d) == 0
                && Double.compare(demandPricing.maxMultiplier(), 4.0d) == 0
                && demandPricing.volatility() == Volatility.NORMAL
                && runtimeState.equals(MarketplaceOfferRuntimeState.empty());
    }

    public void save(ValueOutput output) {
        CompoundTag root = buildFullSaveRoot();
        if (root != null) {
            output.store(KEY_ROOT, CompoundTag.CODEC, root);
        }
    }

    public void save(CompoundTag parentTag) {
        CompoundTag root = buildFullSaveRoot();
        if (root != null) {
            parentTag.put(KEY_ROOT, root);
        }
    }

    @Nullable
    private CompoundTag buildFullSaveRoot() {
        if (isDefaultConfigAndState()) {
            return null;
        }
        CompoundTag root = saveConfigTag();
        CompoundTag runtimeTag = new CompoundTag();
        runtimeState.stockRemaining().ifPresent(stock -> runtimeTag.putInt(KEY_STOCK_REMAINING, stock));
        runtimeTag.putInt(KEY_PURCHASED_GLOBAL, runtimeState.purchasedTodayGlobal());
        runtimeTag.putLong(KEY_LAST_RESET_DAY, runtimeState.lastDailyResetDay());
        runtimeTag.putLong(KEY_LAST_RESTOCK_TIME, runtimeState.lastRestockGameTime());
        runtimeTag.putDouble(KEY_DEMAND_LEVEL, runtimeState.demandLevel());
        runtimeTag.putLong(KEY_LAST_DEMAND_GAME_TIME, runtimeState.lastDemandUpdateGameTime());
        runtimeTag.putDouble(KEY_TEMPERATURE, runtimeState.temperature());
        runtimeTag.putLong(KEY_LAST_TEMP_GAME_TIME, runtimeState.lastTemperatureUpdateGameTime());
        runtimeTag.putInt(KEY_LIFETIME_PURCHASES, runtimeState.lifetimePurchases());
        runtimeState.lockedMultiplier().ifPresent(v -> runtimeTag.putDouble(KEY_LOCKED_MULTIPLIER, v));
        if (appliedDailyResetSeq > 0L) {
            runtimeTag.putLong(KEY_APPLIED_DAILY_RESET_SEQ, appliedDailyResetSeq);
        }
        if (appliedStockResetSeq > 0L) {
            runtimeTag.putLong(KEY_APPLIED_STOCK_RESET_SEQ, appliedStockResetSeq);
        }
        if (appliedPlayerDailyResetSeq > 0L) {
            runtimeTag.putLong(KEY_APPLIED_PLAYER_RESET_SEQ, appliedPlayerDailyResetSeq);
        }

        if (!runtimeState.purchasedTodayByPlayer().isEmpty()) {
            CompoundTag playersTag = new CompoundTag();
            runtimeState.purchasedTodayByPlayer().forEach((uuid, count) -> {
                if (uuid != null && count != null && count > 0) {
                    playersTag.putInt(uuid.toString(), count);
                }
            });
            runtimeTag.put(KEY_PLAYER_PURCHASES, playersTag);
        }

        root.put(KEY_RUNTIME, runtimeTag);
        return root;
    }

    public void saveUpdateTag(CompoundTag parentTag) {
        if (isDefaultConfigAndState()) {
            return;
        }
        CompoundTag root = saveConfigTag();
        double currentMult = getDemandMultiplier();
        syncedDemandMultiplier = currentMult;
        root.putDouble(KEY_SYNCED_DEMAND_MULT, currentMult);
        runtimeState.stockRemaining().ifPresent(stock -> root.putInt(KEY_STOCK_REMAINING, stock));
        parentTag.put(KEY_ROOT, root);
    }

    private CompoundTag saveConfigTag() {
        CompoundTag root = new CompoundTag();

        CompoundTag limitTag = new CompoundTag();
        limitTag.putBoolean(KEY_UNLIMITED, offerLimit.isUnlimited());
        offerLimit.dailyLimit().ifPresent(v -> limitTag.putInt(KEY_DAILY_LIMIT, v));
        offerLimit.stockLimit().ifPresent(v -> limitTag.putInt(KEY_STOCK_LIMIT, v));
        offerLimit.restockSeconds().ifPresent(v -> limitTag.putInt(KEY_RESTOCK_SECONDS, v));
        offerLimit.restockAmount().ifPresent(v -> limitTag.putInt(KEY_RESTOCK_AMOUNT, v));
        if (offerLimit.isRestockFull()) {
            limitTag.putBoolean(KEY_RESTOCK_FULL, true);
        }
        root.put(KEY_LIMIT, limitTag);
        root.putBoolean(KEY_GLOBAL_DAILY, globalDailyLimit);

        CompoundTag pricingTag = new CompoundTag();
        pricingTag.putBoolean(KEY_PRICING_ENABLED, demandPricing.enabled());
        pricingTag.putDouble(KEY_PRICING_BASE, demandPricing.baseMultiplier());
        pricingTag.putDouble(KEY_PRICING_MIN, demandPricing.minMultiplier());
        pricingTag.putDouble(KEY_PRICING_MAX, demandPricing.maxMultiplier());
        pricingTag.putString(KEY_PRICING_VOLATILITY, demandPricing.volatility().name());
        root.put(KEY_PRICING, pricingTag);

        return root;
    }

    public void load(ValueInput input) {
        loadFromRoot(input.read(KEY_ROOT, CompoundTag.CODEC).orElse(null));
    }

    public void load(CompoundTag parentTag) {
        loadFromRoot(parentTag.getCompound(KEY_ROOT).orElse(null));
    }

    private void loadFromRoot(@Nullable CompoundTag root) {
        lastUpkeepGameTime = Long.MIN_VALUE;
        lastUpkeepDay = Long.MIN_VALUE;

        if (root == null) {
            offerLimit = OfferLimit.unlimited();
            globalDailyLimit = false;
            demandPricing = DemandPricing.disabled();
            runtimeState = MarketplaceOfferRuntimeState.empty();
            syncedDemandMultiplier = 1.0d;
            appliedDailyResetSeq = 0L;
            appliedStockResetSeq = 0L;
            appliedPlayerDailyResetSeq = 0L;
            return;
        }

        CompoundTag limitTag = root.getCompound(KEY_LIMIT).orElse(null);
        if (limitTag != null) {
            boolean unlimited = limitTag.getBooleanOr(KEY_UNLIMITED, false);
            Integer daily = limitTag.getInt(KEY_DAILY_LIMIT).orElse(null);
            Integer stock = limitTag.getInt(KEY_STOCK_LIMIT).orElse(null);
            Integer restock = limitTag.getInt(KEY_RESTOCK_SECONDS).orElse(null);
            Integer restockAmount = limitTag.getInt(KEY_RESTOCK_AMOUNT).orElse(null);
            Boolean restockFull = limitTag.getBoolean(KEY_RESTOCK_FULL).orElse(null);
            offerLimit = sanitizeOfferLimit(new OfferLimit(unlimited, daily, stock, restock, null, restockAmount, restockFull));
        } else {
            offerLimit = OfferLimit.unlimited();
        }

        globalDailyLimit = root.getBooleanOr(KEY_GLOBAL_DAILY, false);

        CompoundTag pricingTag = root.getCompound(KEY_PRICING).orElse(null);
        if (pricingTag != null) {
            boolean enabled = pricingTag.getBooleanOr(KEY_PRICING_ENABLED, false);
            double base = pricingTag.getDoubleOr(KEY_PRICING_BASE, 1.0d);
            double min = pricingTag.getDoubleOr(KEY_PRICING_MIN, 0.25d);
            double max = pricingTag.getDoubleOr(KEY_PRICING_MAX, 4.0d);
            Volatility volatility = Volatility.NORMAL;
            String volatilityName = pricingTag.getString(KEY_PRICING_VOLATILITY).orElse(null);
            if (volatilityName != null) {
                try {
                    volatility = Volatility.valueOf(volatilityName);
                } catch (IllegalArgumentException ignored) {
                }
            }
            demandPricing = new DemandPricing(enabled, base, volatility, min, max);
        } else {
            demandPricing = DemandPricing.disabled();
        }

        // Fabric sends BlockEntity update packets through loadAdditional; handle both full saves and compact client sync tags.
        CompoundTag runtimeTag = root.getCompound(KEY_RUNTIME).orElse(null);
        if (runtimeTag != null) {
            Integer stockRemaining = runtimeTag.getInt(KEY_STOCK_REMAINING).orElse(null);
            int purchasedGlobal = runtimeTag.getIntOr(KEY_PURCHASED_GLOBAL, 0);
            long lastResetDay = runtimeTag.getLongOr(KEY_LAST_RESET_DAY, 0L);
            long lastRestockTime = runtimeTag.getLongOr(KEY_LAST_RESTOCK_TIME, 0L);
            double demandLevel = runtimeTag.getDoubleOr(KEY_DEMAND_LEVEL, 0.0d);
            long lastDemandTime = runtimeTag.getLongOr(KEY_LAST_DEMAND_GAME_TIME, 0L);
            double temp = runtimeTag.getDoubleOr(KEY_TEMPERATURE, 0.0d);
            long lastTempTime = runtimeTag.getLongOr(KEY_LAST_TEMP_GAME_TIME, 0L);
            int lifetime = runtimeTag.getIntOr(KEY_LIFETIME_PURCHASES, 0);
            Double lockedMultiplier = runtimeTag.getDouble(KEY_LOCKED_MULTIPLIER).orElse(null);

            Map<UUID, Integer> playerPurchases = new HashMap<>();
            CompoundTag playersTag = runtimeTag.getCompound(KEY_PLAYER_PURCHASES).orElse(null);
            if (playersTag != null) {
                for (String key : playersTag.keySet()) {
                    try {
                        UUID playerId = UUID.fromString(key);
                        int count = playersTag.getIntOr(key, 0);
                        if (count > 0) {
                            playerPurchases.put(playerId, count);
                        }
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }

            runtimeState = new MarketplaceOfferRuntimeState(
                    stockRemaining, purchasedGlobal, lastResetDay, lastRestockTime,
                    demandLevel, lastDemandTime, temp, lastTempTime, lifetime, playerPurchases, null, 0L, lockedMultiplier);
            appliedDailyResetSeq = runtimeTag.getLongOr(KEY_APPLIED_DAILY_RESET_SEQ, 0L);
            appliedStockResetSeq = runtimeTag.getLongOr(KEY_APPLIED_STOCK_RESET_SEQ, 0L);
            appliedPlayerDailyResetSeq = runtimeTag.getLongOr(KEY_APPLIED_PLAYER_RESET_SEQ, 0L);
            syncedDemandMultiplier = computeServerDemandMultiplier();
        } else {
            Integer stockRemaining = root.getInt(KEY_STOCK_REMAINING).orElse(null);
            runtimeState = MarketplaceOfferRuntimeState.empty().toBuilder()
                    .stockRemaining(stockRemaining)
                    .build();
            syncedDemandMultiplier = demandPricing.enabled()
                    ? root.getDoubleOr(KEY_SYNCED_DEMAND_MULT, 1.0d)
                    : 1.0d;
        }
    }
}
