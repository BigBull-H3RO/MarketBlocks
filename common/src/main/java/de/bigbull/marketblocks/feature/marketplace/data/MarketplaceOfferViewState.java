package de.bigbull.marketblocks.feature.marketplace.data;

import net.minecraft.nbt.CompoundTag;

import java.util.Objects;
import java.util.Optional;

/**
 * Viewer-specific runtime state of a marketplace offer.
 */
public record MarketplaceOfferViewState(
        int maxPurchasable,
        Optional<Integer> remainingDailyPurchases,
        Optional<Integer> remainingStock,
        Optional<Integer> restockSecondsRemaining,
        double priceMultiplier,
        boolean globalDailyLimit,
        Optional<Double> salePercent,
        Optional<Integer> saleSecondsRemaining
) {
    private static final String MAX_PURCHASABLE_KEY = "max_purchasable";
    private static final String REMAINING_DAILY_KEY = "remaining_daily";
    private static final String REMAINING_STOCK_KEY = "remaining_stock";
    private static final String RESTOCK_SECONDS_KEY = "restock_seconds";
    private static final String PRICE_MULTIPLIER_KEY = "price_multiplier";
    private static final String GLOBAL_DAILY_KEY = "global_daily";
    private static final String SALE_PERCENT_KEY = "sale_percent";
    private static final String SALE_SECONDS_KEY = "sale_seconds";

    public MarketplaceOfferViewState {
        maxPurchasable = Math.max(0, maxPurchasable);
        remainingDailyPurchases = Objects.requireNonNullElse(remainingDailyPurchases, Optional.<Integer>empty())
                .filter(candidate -> candidate >= 0);
        remainingStock = Objects.requireNonNullElse(remainingStock, Optional.<Integer>empty())
                .filter(candidate -> candidate >= 0);
        restockSecondsRemaining = Objects.requireNonNullElse(restockSecondsRemaining, Optional.<Integer>empty())
                .filter(candidate -> candidate >= 0);
        priceMultiplier = Double.isFinite(priceMultiplier) ? Math.max(0.0d, priceMultiplier) : 1.0d;
        salePercent = Objects.requireNonNullElse(salePercent, Optional.<Double>empty())
                .filter(Double::isFinite)
                .map(MarketplaceRuntimeMath::clampSalePercent);
        saleSecondsRemaining = Objects.requireNonNullElse(saleSecondsRemaining, Optional.<Integer>empty())
                .filter(candidate -> candidate >= 0);
    }

    public boolean isSaleActive() {
        return salePercent.isPresent();
    }

    public static MarketplaceOfferViewState empty() {
        return new MarketplaceOfferViewState(0, Optional.empty(), Optional.empty(), Optional.empty(), 1.0d, false,
                Optional.empty(), Optional.empty());
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt(MAX_PURCHASABLE_KEY, maxPurchasable);
        remainingDailyPurchases.ifPresent(value -> tag.putInt(REMAINING_DAILY_KEY, value));
        remainingStock.ifPresent(value -> tag.putInt(REMAINING_STOCK_KEY, value));
        restockSecondsRemaining.ifPresent(value -> tag.putInt(RESTOCK_SECONDS_KEY, value));
        tag.putDouble(PRICE_MULTIPLIER_KEY, priceMultiplier);
        tag.putBoolean(GLOBAL_DAILY_KEY, globalDailyLimit);
        salePercent.ifPresent(value -> tag.putDouble(SALE_PERCENT_KEY, value));
        saleSecondsRemaining.ifPresent(value -> tag.putInt(SALE_SECONDS_KEY, value));
        return tag;
    }

    public static MarketplaceOfferViewState fromTag(CompoundTag tag) {
        if (tag == null) {
            return empty();
        }
        return new MarketplaceOfferViewState(
                tag.getInt(MAX_PURCHASABLE_KEY),
                tag.contains(REMAINING_DAILY_KEY) ? Optional.of(tag.getInt(REMAINING_DAILY_KEY)) : Optional.empty(),
                tag.contains(REMAINING_STOCK_KEY) ? Optional.of(tag.getInt(REMAINING_STOCK_KEY)) : Optional.empty(),
                tag.contains(RESTOCK_SECONDS_KEY) ? Optional.of(tag.getInt(RESTOCK_SECONDS_KEY)) : Optional.empty(),
                tag.contains(PRICE_MULTIPLIER_KEY) ? tag.getDouble(PRICE_MULTIPLIER_KEY) : 1.0d,
                tag.getBoolean(GLOBAL_DAILY_KEY),
                tag.contains(SALE_PERCENT_KEY) ? Optional.of(tag.getDouble(SALE_PERCENT_KEY)) : Optional.empty(),
                tag.contains(SALE_SECONDS_KEY) ? Optional.of(tag.getInt(SALE_SECONDS_KEY)) : Optional.empty()
        );
    }
}
