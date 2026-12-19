package de.bigbull.marketblocks.feature.marketplace.data;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Stateless calculations for marketplace demand pricing, purchase limits, and stock restocking.
 */
public final class MarketplaceRuntimeMath {
    private static final long TICKS_PER_SECOND = 20L;
    public static final long TICKS_PER_MINECRAFT_DAY = 24000L;
    public static final double MIN_DEMAND_LEVEL = -1.0;
    public static final double MAX_DEMAND_LEVEL = 1.0;
    public static final double MIN_TEMPERATURE = 0.0;
    public static final double MAX_TEMPERATURE = 1.0;
    public static final double MIN_SALE_PERCENT = -99.0;
    public static final double MAX_SALE_PERCENT = 500.0;
    public static final double DEMAND_PRICE_STEP = 0.10d;
    private static final double DEMAND_PRICE_HYSTERESIS_THRESHOLD = 0.09d;

    private MarketplaceRuntimeMath() {
    }

    public static long computeMinecraftDay(long dayTime) {
        return (Math.max(0L, dayTime) / TICKS_PER_MINECRAFT_DAY) + 1L;
    }

    public static long computeRealDay() {
        return Math.max(1L, System.currentTimeMillis() / 86_400_000L);
    }

    public static double clampSalePercent(double salePercent) {
        if (!Double.isFinite(salePercent)) {
            return 0.0;
        }
        return Math.max(MIN_SALE_PERCENT, Math.min(MAX_SALE_PERCENT, salePercent));
    }

    // Negative percentages discount the price (-20 -> 0.8x), positive percentages increase it (+50 -> 1.5x).
    public static double computeSaleMultiplier(double salePercent) {
        if (!Double.isFinite(salePercent)) {
            return 1.0d;
        }
        double clamped = clampSalePercent(salePercent);
        return Math.max(0.0, 1.0 + (clamped / 100.0));
    }

    public static double computeDemandMultiplier(DemandPricing pricing, double demandLevel) {
        if (pricing == null || !pricing.enabled()) {
            return 1.0d;
        }

        double clamped = clampDemandLevel(demandLevel);
        double rawMultiplier = clamped >= 0.0
                ? 1.0 + clamped * (pricing.maxMultiplier() - 1.0)
                : 1.0 + clamped * (1.0 - pricing.minMultiplier());

        double scaled = rawMultiplier * pricing.baseMultiplier();
        return Math.max(pricing.minMultiplier(), Math.min(pricing.maxMultiplier(), scaled));
    }

    public static double resolveSteppedDemandMultiplier(
            DemandPricing pricing, double demandLevel, @Nullable Double currentLockedMultiplier) {
        if (pricing == null || !pricing.enabled()) {
            return 1.0d;
        }
        double raw = computeDemandMultiplier(pricing, demandLevel);
        double min = pricing.minMultiplier();
        double max = pricing.maxMultiplier();

        if (raw <= min + 1e-9d) {
            return min;
        }
        if (raw >= max - 1e-9d) {
            return max;
        }

        if (currentLockedMultiplier == null || !Double.isFinite(currentLockedMultiplier)) {
            return snapMultiplierToStep(raw, min, max);
        }

        double locked = Math.max(min, Math.min(max, currentLockedMultiplier));
        if (raw >= locked + DEMAND_PRICE_HYSTERESIS_THRESHOLD
                || raw <= locked - DEMAND_PRICE_HYSTERESIS_THRESHOLD) {
            return snapMultiplierToStep(raw, min, max);
        }
        return locked;
    }

    private static double snapMultiplierToStep(double raw, double min, double max) {
        double snapped = Math.round(raw / DEMAND_PRICE_STEP) * DEMAND_PRICE_STEP;
        snapped = Math.round(snapped * 100.0d) / 100.0d;
        return Math.max(min, Math.min(max, snapped));
    }

    public static int scalePaymentCount(int baseCount, double multiplier) {
        if (baseCount <= 0) {
            return 0;
        }
        if (!Double.isFinite(multiplier)) {
            return baseCount;
        }
        double raw = baseCount * Math.max(0.0d, multiplier);
        if (raw >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        long rounded = Math.round(raw);
        if (rounded >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return Math.max(1, (int) rounded);
    }

    public static double computeDemandLevelAfterTimeDecay(
            double currentDemandLevel, long lastUpdateGameTime, long currentGameTime, double daysToMin) {
        double safeDemand = clampDemandLevel(currentDemandLevel);
        if (lastUpdateGameTime <= 0L || currentGameTime <= lastUpdateGameTime) {
            return safeDemand;
        }
        if (!Double.isFinite(daysToMin) || daysToMin <= 0.0d) {
            return safeDemand;
        }

        double elapsedDays = (currentGameTime - lastUpdateGameTime) / (double) TICKS_PER_MINECRAFT_DAY;
        double decay = elapsedDays / daysToMin;
        return clampDemandLevel(safeDemand - decay);
    }

    public static double computeTemperatureAfterTimeDecay(
            double currentTemperature, long lastUpdateGameTime, long currentGameTime, int cooldownSeconds) {
        double safeTemp = clampTemperature(currentTemperature);
        if (safeTemp <= MIN_TEMPERATURE || lastUpdateGameTime <= 0L || currentGameTime <= lastUpdateGameTime) {
            return safeTemp;
        }
        if (cooldownSeconds <= 0) {
            return MIN_TEMPERATURE;
        }

        double elapsedSeconds = (currentGameTime - lastUpdateGameTime) / (double) TICKS_PER_SECOND;
        double decay = elapsedSeconds / cooldownSeconds;
        return clampTemperature(safeTemp - decay);
    }

    public static PurchasePricingResult applyPurchasePricing(
            double currentDemandLevel,
            double currentTemperature,
            int amount,
            int tradesToMax,
            int temperatureTradesToMax,
            double temperatureMaxBoost) {
        double demand = clampDemandLevel(currentDemandLevel);
        double temp = clampTemperature(currentTemperature);
        if (amount <= 0 || tradesToMax <= 0) {
            return new PurchasePricingResult(demand, temp);
        }

        double baseDemandStep = 1.0d / tradesToMax;
        double tempStep = temperatureTradesToMax > 0 ? 1.0d / temperatureTradesToMax : 0.0d;
        double maxBoost = Double.isFinite(temperatureMaxBoost) ? Math.max(1.0d, temperatureMaxBoost) : 1.0d;

        for (int i = 0; i < amount; i++) {
            if (demand >= MAX_DEMAND_LEVEL && temp >= MAX_TEMPERATURE) {
                break;
            }
            temp = clampTemperature(temp + tempStep);
            double boost = 1.0d + (temp * temp * (maxBoost - 1.0d));
            demand = clampDemandLevel(demand + (baseDemandStep * boost));
        }
        return new PurchasePricingResult(demand, temp);
    }

    public static double clampDemandLevel(double demandLevel) {
        if (!Double.isFinite(demandLevel)) {
            return 0.0;
        }
        return Math.max(MIN_DEMAND_LEVEL, Math.min(MAX_DEMAND_LEVEL, demandLevel));
    }

    public static double clampTemperature(double temperature) {
        if (!Double.isFinite(temperature)) {
            return 0.0;
        }
        return Math.max(MIN_TEMPERATURE, Math.min(MAX_TEMPERATURE, temperature));
    }

    public static int computeRemainingPurchases(OfferLimit limit, MarketplaceOfferRuntimeState state, UUID playerId, boolean globalDailyLimit) {
        if (limit == null || limit.isUnlimited()) {
            return Integer.MAX_VALUE;
        }

        int remaining = Integer.MAX_VALUE;
        if (limit.stockLimit().isPresent()) {
            remaining = state.stockRemaining().orElse(limit.stockLimit().get());
        }
        if (limit.dailyLimit().isPresent()) {
            remaining = Math.min(remaining, computeRemainingDailyPurchases(limit, state, playerId, globalDailyLimit));
        }
        return Math.max(0, remaining);
    }

    public static int computeRemainingDailyPurchases(OfferLimit limit, MarketplaceOfferRuntimeState state, UUID playerId, boolean globalDailyLimit) {
        if (limit == null || limit.isUnlimited() || limit.dailyLimit().isEmpty()) {
            return Integer.MAX_VALUE;
        }
        int alreadyPurchased = globalDailyLimit
                ? state.purchasedTodayGlobal()
                : state.purchasedTodayForPlayer(playerId);
        return Math.max(0, limit.dailyLimit().get() - alreadyPurchased);
    }

    public static Optional<Integer> computeSecondsUntilNextRestock(OfferLimit limit, MarketplaceOfferRuntimeState state, long currentGameTime) {
        if (limit == null || limit.isUnlimited() || limit.stockLimit().isEmpty() || limit.restockSeconds().isEmpty()) {
            return Optional.empty();
        }

        int maxStock = limit.stockLimit().get();
        int currentStock = state.stockRemaining().orElse(maxStock);
        if (currentStock >= maxStock) {
            return Optional.empty();
        }

        long intervalTicks = Math.max(1L, limit.restockSeconds().get()) * TICKS_PER_SECOND;
        long baseline = state.lastRestockGameTime() <= 0L ? Math.max(0L, currentGameTime) : state.lastRestockGameTime();
        long elapsedTicks = Math.max(0L, currentGameTime - baseline);
        long remainingTicks = Math.max(0L, intervalTicks - elapsedTicks);
        return Optional.of((int) Math.ceil(remainingTicks / (double) TICKS_PER_SECOND));
    }

    public static String formatSecondsAsTimer(int totalSeconds) {
        int safeSeconds = Math.max(0, totalSeconds);
        int minutes = safeSeconds / 60;
        int seconds = safeSeconds % 60;
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    public static RestockResult applyRestock(int currentStock, int maxStock, long lastRestockGameTime, long currentGameTime, int restockSeconds) {
        return applyRestock(currentStock, maxStock, lastRestockGameTime, currentGameTime, restockSeconds, 1, false);
    }

    public static RestockResult applyRestock(int currentStock, int maxStock, long lastRestockGameTime,
            long currentGameTime, int restockSeconds, int restockAmount, boolean restockFull) {
        int normalizedCurrent = Math.max(0, Math.min(currentStock, maxStock));
        long normalizedCurrentTime = Math.max(0L, currentGameTime);
        long normalizedLastRestock = lastRestockGameTime <= 0L ? normalizedCurrentTime : Math.min(lastRestockGameTime, normalizedCurrentTime);
        long intervalTicks = Math.max(1L, restockSeconds) * TICKS_PER_SECOND;

        if (normalizedCurrent >= maxStock) {
            return new RestockResult(maxStock, normalizedCurrentTime, normalizedLastRestock != normalizedCurrentTime);
        }

        long elapsedTicks = Math.max(0L, normalizedCurrentTime - normalizedLastRestock);
        long refillSteps = elapsedTicks / intervalTicks;
        if (refillSteps <= 0L) {
            return new RestockResult(normalizedCurrent, normalizedLastRestock, normalizedLastRestock != lastRestockGameTime);
        }

        int replenishedStock;
        long newLastRestock;
        if (restockFull) {
            replenishedStock = maxStock;
            newLastRestock = normalizedCurrentTime;
        } else {
            long stepAmount = Math.max(1, restockAmount);
            long added = refillSteps > (maxStock / stepAmount) + 1L
                    ? maxStock
                    : refillSteps * stepAmount;
            replenishedStock = (int) Math.min(maxStock, normalizedCurrent + added);
            newLastRestock = normalizedLastRestock + (refillSteps * intervalTicks);
        }
        return new RestockResult(replenishedStock, newLastRestock, replenishedStock != currentStock || newLastRestock != lastRestockGameTime);
    }

    public record PurchasePricingResult(double demandLevel, double temperature) {
    }

    public record RestockResult(int stockRemaining, long lastRestockGameTime, boolean changed) {
    }
}
