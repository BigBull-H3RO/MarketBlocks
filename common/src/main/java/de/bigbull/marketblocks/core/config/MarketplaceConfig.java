package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import de.bigbull.marketblocks.feature.marketplace.data.DailyResetMode;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;

public class MarketplaceConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.BooleanValue ENABLE_MARKETPLACE;
    public static final TomlConfigValue.EnumValue<DailyResetMode> DAILY_RESET_MODE;
    public static final TomlConfigValue.BooleanValue SHOW_FIRST_JOIN_HINT;
    public static final TomlConfigValue.BooleanValue BUYER_CHAT_MESSAGE;
    public static final TomlConfigValue.BooleanValue BROADCAST_PURCHASE_TO_ALL;

    public static final TomlConfigValue.IntValue PRICING_BASE_TRADES_TO_MAX;
    public static final TomlConfigValue.DoubleValue PRICING_BASE_DAYS_TO_MIN;
    public static final TomlConfigValue.DoubleValue PRICING_TEMPERATURE_MAX_BOOST;
    public static final TomlConfigValue.IntValue PRICING_TEMPERATURE_COOLDOWN_SECONDS;
    public static final TomlConfigValue.IntValue PRICING_TEMPERATURE_TRADES_TO_MAX;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();

        builder.push("General");
        ENABLE_MARKETPLACE = builder
                .comment("Enables or disables the global marketplace feature entirely.",
                        "When set to false, players cannot open the marketplace via hotkey, command, or trade book (Default: true)")
                .define("enableMarketplace", true);
        DAILY_RESET_MODE = builder
                .comment("Controls when daily purchase limits reset (Default: MINECRAFT_DAY).",
                        "MINECRAFT_DAY = Resets every in-game Minecraft day (24000 dayTime ticks = 20 real-time minutes, advances when sleeping).",
                        "REAL_DAY = Resets once every 24 real-world hours at UTC midnight.",
                        "Note: Offer restock timers always count real-time seconds (20 ticks/s) while the server is running.")
                .defineEnum("dailyResetMode", DailyResetMode.MINECRAFT_DAY);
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

        builder.push("DemandPricing");
        PRICING_BASE_TRADES_TO_MAX = builder
                .comment("Base number of purchases to raise an offer from neutral (1.0x) to maximum price at NORMAL volatility when temperature is cold (0%).",
                        "SLOW uses 2x as many purchases, FAST uses half as many (Default: 300).")
                .defineInRange("baseTradesToMax", 300, 1, 100000);
        PRICING_BASE_DAYS_TO_MIN = builder
                .comment("Minecraft days (24000 ticks = 20 min) without purchases to cool an offer from neutral (1.0x) to minimum price at NORMAL volatility.",
                        "SLOW takes 2x as long, FAST takes half as long (Default: 24.0).")
                .defineInRange("baseDaysToMin", 24.0, 0.1, 10000.0);
        PRICING_TEMPERATURE_MAX_BOOST = builder
                .comment("Maximum price-increase acceleration multiplier at 100% temperature (1.0 = disables temperature boost, Default: 4.0).")
                .defineInRange("temperatureMaxBoost", 4.0, 1.0, 20.0);
        PRICING_TEMPERATURE_COOLDOWN_SECONDS = builder
                .comment("Real-time seconds for temperature to cool from 100% back to 0% when no purchases happen (Default: 120 = 2 minutes).")
                .defineInRange("temperatureCooldownSeconds", 120, 1, 86400);
        PRICING_TEMPERATURE_TRADES_TO_MAX = builder
                .comment("Consecutive purchases required to heat temperature from 0% to 100% at NORMAL volatility.",
                        "SLOW needs 1.5x as many, FAST needs 0.6x as many (Default: 20).")
                .defineInRange("temperatureTradesToMax", 20, 1, 10000);
        builder.pop();

        SPEC = builder.build();
    }

    public static int getTradesToMax(Volatility volatility) {
        int base = PRICING_BASE_TRADES_TO_MAX.get();
        Volatility safe = volatility == null ? Volatility.NORMAL : volatility;
        return switch (safe) {
            case SLOW -> base * 2;
            case NORMAL -> base;
            case FAST -> Math.max(1, (int) Math.round(base * 0.5));
        };
    }

    public static double getDaysToMin(Volatility volatility) {
        double base = PRICING_BASE_DAYS_TO_MIN.get();
        Volatility safe = volatility == null ? Volatility.NORMAL : volatility;
        return switch (safe) {
            case SLOW -> base * 2.0;
            case NORMAL -> base;
            case FAST -> Math.max(0.1, base * 0.5);
        };
    }

    public static int getTemperatureTradesToMax(Volatility volatility) {
        int base = PRICING_TEMPERATURE_TRADES_TO_MAX.get();
        Volatility safe = volatility == null ? Volatility.NORMAL : volatility;
        return switch (safe) {
            case SLOW -> Math.max(1, (int) Math.round(base * 1.5));
            case NORMAL -> base;
            case FAST -> Math.max(1, (int) Math.round(base * 0.6));
        };
    }

    public static double getTemperatureMaxBoost() {
        return PRICING_TEMPERATURE_MAX_BOOST.get();
    }

    public static int getTemperatureCooldownSeconds() {
        return PRICING_TEMPERATURE_COOLDOWN_SECONDS.get();
    }
}
