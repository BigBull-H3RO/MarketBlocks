package de.bigbull.marketblocks.feature.marketplace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Dynamic pricing configuration for scaling marketplace offer prices by demand.
 */
public record DemandPricing(
        boolean enabled,
        double baseMultiplier,
        Volatility volatility,
        double minMultiplier,
        double maxMultiplier
) {
    public static final double MAX_ALLOWED_MULTIPLIER = 10000.0d;

    public static final Codec<DemandPricing> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("enabled").orElse(false).forGetter(DemandPricing::enabled),
            Codec.DOUBLE.fieldOf("base_multiplier").orElse(1.0d).forGetter(DemandPricing::baseMultiplier),
            Volatility.CODEC.fieldOf("volatility").orElse(Volatility.NORMAL).forGetter(DemandPricing::volatility),
            Codec.DOUBLE.fieldOf("min_multiplier").orElse(0.25d).forGetter(DemandPricing::minMultiplier),
            Codec.DOUBLE.fieldOf("max_multiplier").orElse(4.0d).forGetter(DemandPricing::maxMultiplier)
    ).apply(instance, DemandPricing::new));

    public DemandPricing {
        volatility = volatility == null ? Volatility.NORMAL : volatility;
        baseMultiplier = sanitizeMultiplier(baseMultiplier, 1.0d);
        double safeMin = sanitizeMultiplier(minMultiplier, 0.25d);
        double safeMax = sanitizeMultiplier(maxMultiplier, 4.0d);
        minMultiplier = Math.min(safeMin, safeMax);
        maxMultiplier = Math.max(safeMin, safeMax);
    }

    private static double sanitizeMultiplier(double value, double fallback) {
        if (!Double.isFinite(value)) {
            return fallback;
        }
        return Math.max(0.0d, Math.min(MAX_ALLOWED_MULTIPLIER, value));
    }

    public static DemandPricing disabled() {
        return new DemandPricing(false, 1.0d, Volatility.NORMAL, 0.25d, 4.0d);
    }

    public boolean isDefaultDisabled() {
        return !enabled
                && Double.compare(baseMultiplier, 1.0d) == 0
                && volatility == Volatility.NORMAL
                && Double.compare(minMultiplier, 0.25d) == 0
                && Double.compare(maxMultiplier, 4.0d) == 0;
    }
}
