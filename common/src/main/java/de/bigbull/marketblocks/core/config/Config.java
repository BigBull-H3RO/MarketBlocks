package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import net.minecraft.world.entity.player.Player;

/**
 * Central common configuration for global MarketBlocks settings and mod integrations.
 */
public class Config {
    public static final TomlConfigSpec COMMON_SPEC;

    public static final TomlConfigValue.BooleanValue GIVE_TRADE_BOOK_ON_FIRST_JOIN;
    public static final TomlConfigValue.BooleanValue ENABLE_TELEPORT;
    public static final TomlConfigValue.BooleanValue TELEPORT_REQUIRES_OP;
    public static final TomlConfigValue.BooleanValue SHOW_SHOP_ID_WITH_NAME;
    public static final TomlConfigValue.BooleanValue ENABLE_SALES;
    public static final TomlConfigValue.BooleanValue FREEZE_DYNAMIC_PRICING_DURING_SALE;

    public static final TomlConfigValue.BooleanValue ENABLE_XAEROS_COMPAT;
    public static final TomlConfigValue.BooleanValue ENABLE_JOURNEYMAP_COMPAT;
    public static final TomlConfigValue.BooleanValue ENABLE_JADE_COMPAT;
    public static final TomlConfigValue.BooleanValue ENABLE_JADE_TRADER_BUDGET;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();

        builder.push("General Settings");
        GIVE_TRADE_BOOK_ON_FIRST_JOIN = builder
                .comment("Give the interactive Trade Book to players when they join the world/server for the first time.")
                .define("giveTradeBookOnFirstJoin", true);
        ENABLE_TELEPORT = builder
                .comment("Master switch for shop teleportation (via Trade Book coordinate clicks and chat commands).",
                        "Default: false (Disabled by default for a vanilla survival experience).")
                .define("enableTeleport", false);
        TELEPORT_REQUIRES_OP = builder
                .comment("If enableTeleport is true, requires OP permissions (permission level 2) to teleport to shops.",
                        "Default: false (When teleportation is enabled, all players can use it).")
                .define("teleportRequiresOp", false);
        SHOW_SHOP_ID_WITH_NAME = builder
                .comment("If true, shows the auto-generated Shop ID alongside custom shop names (e.g. 'My Shop (#A1F2)'). If false, only shows the custom name.")
                .define("showShopIdWithName", true);
        ENABLE_SALES = builder
                .comment("Enables or disables promotional sales for Marketplace offers and Admin Shops, including the Sales section in the Trade Book (Default: true).")
                .define("enableSales", true);
        FREEZE_DYNAMIC_PRICING_DURING_SALE = builder
                .comment("Controls how dynamic pricing reacts to promotional sales (Default: false).",
                        "false: Starting a sale resets dynamic pricing to neutral (1.0x) and keeps it paused until the sale ends.",
                        "true: Dynamic pricing is frozen at its current level during a sale and resumes from that point once the sale ends.")
                .define("freezeDynamicPricingDuringSale", false);
        builder.pop();

        builder.push("Integrations");
        ENABLE_XAEROS_COMPAT = builder
                .comment("Enable Xaero's Minimap chat waypoint suggestions.")
                .define("enableXaerosCompat", true);
        ENABLE_JOURNEYMAP_COMPAT = builder
                .comment("Enable JourneyMap chat waypoint suggestions and map icons.")
                .define("enableJourneyMapCompat", true);
        ENABLE_JADE_COMPAT = builder
                .comment("Enable Jade tooltip integration for shops and traders.")
                .define("enableJadeCompat", true);
        ENABLE_JADE_TRADER_BUDGET = builder
                .comment("Show the current coin budget of Shop Buyer (Trader) NPCs in the Jade tooltip.",
                        "Default: false (Disabled by default to avoid spoiling budget/wealth rank).")
                .define("enableJadeTraderBudget", false);
        builder.pop();

        COMMON_SPEC = builder.build();
    }

    public static boolean canPlayerTeleport(Player player) {
        if (!ENABLE_TELEPORT.get()) {
            return false;
        }
        if (TELEPORT_REQUIRES_OP.get()) {
            return player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
        }
        return true;
    }
}
