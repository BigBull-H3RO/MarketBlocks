package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import de.bigbull.marketblocks.feature.marketplace.data.Volatility;

/**
 * Configuration settings for SingleOffer shops.
 */
public class SingleOfferConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.DoubleValue SHOP_BLAST_RESISTANCE;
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

    public static final TomlConfigValue.IntValue PRICING_SLOW_TRADES_TO_MAX;
    public static final TomlConfigValue.IntValue PRICING_NORMAL_TRADES_TO_MAX;
    public static final TomlConfigValue.IntValue PRICING_FAST_TRADES_TO_MAX;
    public static final TomlConfigValue.DoubleValue PRICING_SLOW_DAYS_TO_MIN;
    public static final TomlConfigValue.DoubleValue PRICING_NORMAL_DAYS_TO_MIN;
    public static final TomlConfigValue.DoubleValue PRICING_FAST_DAYS_TO_MIN;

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
