package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;

public class MarketplaceConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.BooleanValue ENABLE_MARKETPLACE;
    public static final TomlConfigValue.BooleanValue SHOW_FIRST_JOIN_HINT;
    public static final TomlConfigValue.BooleanValue BUYER_CHAT_MESSAGE;
    public static final TomlConfigValue.BooleanValue BROADCAST_PURCHASE_TO_ALL;
    public static final TomlConfigValue.BooleanValue SHARED_DAILY_LIMITS;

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

        SPEC = builder.build();
    }
}
