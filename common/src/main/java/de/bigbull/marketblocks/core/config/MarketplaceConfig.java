package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;

public class MarketplaceConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.BooleanValue ENABLE_MARKETPLACE;
    public static final TomlConfigValue.BooleanValue SHOW_FIRST_JOIN_HINT;
    public static final TomlConfigValue.BooleanValue BUYER_CHAT_MESSAGE;
    public static final TomlConfigValue.BooleanValue BROADCAST_PURCHASE_TO_ALL;
    public static final TomlConfigValue.BooleanValue SHARED_DAILY_LIMITS;

    public static final TomlConfigValue.IntValue PRICING_SLOW_TRADES_TO_MAX;
    public static final TomlConfigValue.IntValue PRICING_NORMAL_TRADES_TO_MAX;
    public static final TomlConfigValue.IntValue PRICING_FAST_TRADES_TO_MAX;
    public static final TomlConfigValue.DoubleValue PRICING_SLOW_DAYS_TO_MIN;
    public static final TomlConfigValue.DoubleValue PRICING_NORMAL_DAYS_TO_MIN;
    public static final TomlConfigValue.DoubleValue PRICING_FAST_DAYS_TO_MIN;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();

        builder.push("General");
        ENABLE_MARKETPLACE = builder
                .comment("Enables or disables the global marketplace feature entirely.",
                        "When set to false, players cannot open the marketplace via hotkey, command, or trade book (Default: true)")
                .define("enableMarketplace", true);
        builder.pop();

        builder.push("Notifications");
        SHOW_FIRST_JOIN_HINT = builder
                .comment("Send a one-time chat message with the keybind to players upon their first join (Default: true)")
                .define("showFirstJoinHint", true);
        BUYER_CHAT_MESSAGE = builder
                .comment("Send a private chat confirmation to the player upon a successful purchase (Default: true)")
                .define("buyerChatMessage", true);
        BROADCAST_PURCHASE_TO_ALL = builder
                .comment("Broadcast the purchase message to all online players on the server (Default: false)")
                .define("broadcastPurchaseToAll", false);
        builder.pop();

        builder.push("Economy");
        SHARED_DAILY_LIMITS = builder
                .comment("If true, daily purchase limits are shared globally across the entire server (server pool).",
                        "If false, daily limits apply per individual player (Default: false).")
                .define("sharedDailyLimits", false);
        builder.pop();

        builder.push("DemandPricing");
        PRICING_SLOW_TRADES_TO_MAX = builder
                .comment("Number of purchases required to heat an offer from neutral to maximum price on SLOW volatility (Default: 400).")
                .defineInRange("slowTradesToMax", 400, 1, 100000);
        PRICING_NORMAL_TRADES_TO_MAX = builder
                .comment("Number of purchases required to heat an offer from neutral to maximum price on NORMAL volatility (Default: 160).")
                .defineInRange("normalTradesToMax", 160, 1, 100000);
        PRICING_FAST_TRADES_TO_MAX = builder
                .comment("Number of purchases required to heat an offer from neutral to maximum price on FAST volatility (Default: 60).")
                .defineInRange("fastTradesToMax", 60, 1, 100000);
        PRICING_SLOW_DAYS_TO_MIN = builder
                .comment("Minecraft days (24000 ticks = 20 min) without purchases to cool an offer from neutral to minimum price on SLOW volatility (Default: 48.0).")
                .defineInRange("slowDaysToMin", 48.0, 0.1, 10000.0);
        PRICING_NORMAL_DAYS_TO_MIN = builder
                .comment("Minecraft days (24000 ticks = 20 min) without purchases to cool an offer from neutral to minimum price on NORMAL volatility (Default: 24.0).")
                .defineInRange("normalDaysToMin", 24.0, 0.1, 10000.0);
        PRICING_FAST_DAYS_TO_MIN = builder
                .comment("Minecraft days (24000 ticks = 20 min) without purchases to cool an offer from neutral to minimum price on FAST volatility (Default: 12.0).")
                .defineInRange("fastDaysToMin", 12.0, 0.1, 10000.0);
        builder.pop();

        SPEC = builder.build();
    }

    public static int getTradesToMax(Volatility volatility) {
        Volatility safe = volatility == null ? Volatility.NORMAL : volatility;
        return switch (safe) {
            case SLOW -> PRICING_SLOW_TRADES_TO_MAX.get();
            case NORMAL -> PRICING_NORMAL_TRADES_TO_MAX.get();
            case FAST -> PRICING_FAST_TRADES_TO_MAX.get();
        };
    }

    public static double getDaysToMin(Volatility volatility) {
        Volatility safe = volatility == null ? Volatility.NORMAL : volatility;
        return switch (safe) {
            case SLOW -> PRICING_SLOW_DAYS_TO_MIN.get();
            case NORMAL -> PRICING_NORMAL_DAYS_TO_MIN.get();
            case FAST -> PRICING_FAST_DAYS_TO_MIN.get();
        };
    }
}
