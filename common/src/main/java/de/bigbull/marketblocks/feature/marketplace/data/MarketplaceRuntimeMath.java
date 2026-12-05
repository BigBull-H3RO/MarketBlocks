package de.bigbull.marketblocks.feature.marketplace.data;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Stateless calculations for marketplace demand pricing, purchase limits, and stock restocking.
 */
public final class MarketplaceRuntimeMath {
    private static final long TICKS_PER_SECOND = 20L;
    public static final double MIN_TEMPERATURE = -1.0;
    public static final double MAX_TEMPERATURE = 1.0;
    private static final double NEUTRAL_ZONE_MAX = 0.2;
    private static final double NEUTRAL_ZONE_MIN = -0.2;

    private MarketplaceRuntimeMath() {
    }

    // Negative percentages discount the price (-20 -> 0.8x), positive percentages increase it (+50 -> 1.5x).
    public static double computeSaleMultiplier(double salePercent) {
        if (!Double.isFinite(salePercent)) {
            return 1.0d;
        }
        return Math.max(0.0, 1.0 + (salePercent / 100.0));
    }

    public static double computeDemandMultiplier(DemandPricing pricing, double temperature) {
        if (pricing == null || !pricing.enabled()) {
            return 1.0d;
        }

        double clampedTemp = clampTemperature(temperature);
        double rawMultiplier;
        if (clampedTemp > NEUTRAL_ZONE_MAX) {
            double ratio = (clampedTemp - NEUTRAL_ZONE_MAX) / (MAX_TEMPERATURE - NEUTRAL_ZONE_MAX);
            rawMultiplier = 1.0 + ratio * (pricing.maxMultiplier() - 1.0);
        } else if (clampedTemp < NEUTRAL_ZONE_MIN) {
            double ratio = (NEUTRAL_ZONE_MIN - clampedTemp) / (NEUTRAL_ZONE_MIN - MIN_TEMPERATURE);
            rawMultiplier = 1.0 - ratio * (1.0 - pricing.minMultiplier());
        } else {
            rawMultiplier = 1.0d;
        }

        double scaled = rawMultiplier * pricing.baseMultiplier();
        return Math.max(pricing.minMultiplier(), Math.min(pricing.maxMultiplier(), scaled));
    }

    public static int scalePaymentCount(int baseCount, double multiplier) {
        if (baseCount <= 0) {
            return 0;
        }
        if (!Double.isFinite(multiplier)) {
            return baseCount;
        }
        double scaled = Math.ceil(baseCount * Math.max(0.0d, multiplier));
        if (scaled >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return Math.max(1, (int) scaled);
    }

    public static double computeTemperatureAfterTimeDecay(double currentTemperature, Volatility volatility, long lastUpdateMs, long currentTimeMs) {
        double safeTemp = clampTemperature(currentTemperature);
        if (volatility == null) {
            volatility = Volatility.NORMAL;
        }

        long elapsedMs = Math.max(0L, currentTimeMs - lastUpdateMs);
        if (elapsedMs == 0L) {
            return safeTemp;
        }

        double elapsedHours = elapsedMs / (1000.0 * 60.0 * 60.0);
        double k = switch (volatility) {
            case SLOW -> 0.0041; // Half-life ~7 days
            case NORMAL -> 0.0096; // Half-life ~3 days
            case FAST -> 0.0289; // Half-life ~1 day
        };

        double newTemp = MIN_TEMPERATURE + (safeTemp - MIN_TEMPERATURE) * Math.exp(-k * elapsedHours);
        return clampTemperature(newTemp);
    }

    public static double addPurchaseHeat(double currentTemperature, Volatility volatility, int amount) {
        double safeTemp = clampTemperature(currentTemperature);
        if (amount <= 0) {
            return safeTemp;
        }
        if (volatility == null) {
            volatility = Volatility.NORMAL;
        }

        double heatPerPurchase = switch (volatility) {
            case SLOW -> 0.02;
            case NORMAL -> 0.05;
            case FAST -> 0.10;
        };

        return clampTemperature(safeTemp + (heatPerPurchase * amount));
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

        int replenishedStock = (int) Math.min(maxStock, normalizedCurrent + refillSteps);
        long newLastRestock = normalizedLastRestock + (refillSteps * intervalTicks);
        return new RestockResult(replenishedStock, newLastRestock, replenishedStock != currentStock || newLastRestock != lastRestockGameTime);
    }

    public record RestockResult(int stockRemaining, long lastRestockGameTime, boolean changed) {
    }
}
