package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import de.bigbull.marketblocks.feature.marketplace.data.DailyResetMode;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;

/**
 * Configuration settings for SingleOffer shops.
 */
public class SingleOfferConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.DoubleValue SHOP_BLAST_RESISTANCE;
    public static final TomlConfigValue.EnumValue<DailyResetMode> DAILY_RESET_MODE;
    public static final TomlConfigValue.IntValue MAX_SHOPS_PER_PLAYER;
    public static final TomlConfigValue.IntValue MAX_CO_OWNERS_PER_SHOP;
    public static final TomlConfigValue.BooleanValue ENABLE_CHEST_EXTENSION;
    public static final TomlConfigValue.IntValue CHEST_IO_INTERVAL;
    public static final TomlConfigValue.BooleanValue ENABLE_OUTPUT_WARNING;
    public static final TomlConfigValue.IntValue OUTPUT_WARNING_PERCENT;
    public static final TomlConfigValue.IntValue NOTIFICATION_COOLDOWN;

    public static final TomlConfigValue.BooleanValue BUYER_CHAT_MESSAGE;
    public static final TomlConfigValue.BooleanValue BROADCAST_PURCHASE_TO_ALL;

    public static final TomlConfigValue.BooleanValue SHOP_TAB_VILLAGER_ENABLED;
    public static final TomlConfigValue.BooleanValue SHOP_TAB_VISUALS_ENABLED;
    public static final TomlConfigValue.BooleanValue SHOP_TAB_NOTIFICATIONS_ENABLED;

    public static final TomlConfigValue.IntValue PRICING_BASE_TRADES_TO_MAX;
    public static final TomlConfigValue.DoubleValue PRICING_BASE_DAYS_TO_MIN;
    public static final TomlConfigValue.DoubleValue PRICING_TEMPERATURE_MAX_BOOST;
    public static final TomlConfigValue.IntValue PRICING_TEMPERATURE_COOLDOWN_SECONDS;
    public static final TomlConfigValue.IntValue PRICING_TEMPERATURE_TRADES_TO_MAX;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();

        builder.push("ShopMechanics");
        SHOP_BLAST_RESISTANCE = builder
                .comment("Explosion resistance for shop blocks (Trade Stand, Market Crate, etc.).",
                        "Default: 3600000.0 (bedrock level, prevents explosion griefing).",
                        "Set to 6.0 for obsidian-level resistance, or 3.0 for wood-like resistance.")
                .defineInRange("shopBlastResistance", 3600000.0, 3.0, 3600000.0);
        MAX_SHOPS_PER_PLAYER = builder
                .comment("Maximum number of active shops a player can own in Survival mode (-1 for unlimited)")
                .defineInRange("maxShopsPerPlayer", 10, -1, Integer.MAX_VALUE);
        MAX_CO_OWNERS_PER_SHOP = builder
                .comment("Maximum number of co-owners allowed per player shop")
                .defineInRange("maxCoOwnersPerShop", 10, 0, 100);
        ENABLE_CHEST_EXTENSION = builder
                .comment("Enable automatic pulling from and pushing to adjacent chests (chest extension).",
                        "Default: false (Optional feature, use at own risk. Hides the I/O tab in the settings menu when disabled).")
                .define("enableChestExtension", false);
        CHEST_IO_INTERVAL = builder
                .comment("Ticks between adjacent chest input/output transfers (Default: 20 ticks = 1 second)")
                .defineInRange("chestIoInterval", 20, 1, Integer.MAX_VALUE);
        ENABLE_OUTPUT_WARNING = builder
                .comment("Show warning icon when output inventory is (almost) full")
                .define("enableOutputWarning", true);
        OUTPUT_WARNING_PERCENT = builder
                .comment("Percentage of output inventory considered (almost) full")
                .defineInRange("outputWarningPercent", 90, 1, 100);
        NOTIFICATION_COOLDOWN = builder
                .comment("Ticks to wait before sending another 'Out of Stock' or 'Output Full' notification (Default: 1200 = 1 Minute)")
                .defineInRange("notificationCooldownTicks", 1200, 0, Integer.MAX_VALUE);
        DAILY_RESET_MODE = builder
                .comment("Controls when daily purchase limits in Admin Shops reset (Default: MINECRAFT_DAY).",
                        "MINECRAFT_DAY = Resets every in-game Minecraft day (24000 dayTime ticks = 20 real-time minutes, advances when sleeping).",
                        "REAL_DAY = Resets once every 24 real-world hours at UTC midnight.",
                        "Note: Admin Shop restock timers always count real-time seconds (20 ticks/s) while the server is running.")
                .defineEnum("dailyResetMode", DailyResetMode.MINECRAFT_DAY);
        builder.pop();

        builder.push("Notifications");
        BUYER_CHAT_MESSAGE = builder
                .comment("Send a private chat confirmation to the buyer upon a successful purchase (Default: true)")
                .define("buyerChatMessage", true);
        BROADCAST_PURCHASE_TO_ALL = builder
                .comment("Broadcast the purchase message to all online players on the server (Default: false)")
                .define("broadcastPurchaseToAll", false);
        builder.pop();

        builder.push("Tabs");
        SHOP_TAB_VILLAGER_ENABLED = builder
                .comment("Enable the Villager / Visual NPC settings tab in the shop GUI")
                .define("villager", true);
        SHOP_TAB_VISUALS_ENABLED = builder
                .comment("Enable the Visuals settings tab in the shop GUI")
                .define("visuals", true);
        SHOP_TAB_NOTIFICATIONS_ENABLED = builder
                .comment("Enable the Notifications settings tab in the shop GUI")
                .define("notifications", true);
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
