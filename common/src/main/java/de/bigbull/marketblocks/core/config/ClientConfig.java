package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;

/**
 * Client-only configuration settings for shop rendering.
 */
public class ClientConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.BooleanValue ENABLE_SHOP_ITEM_RENDERING;
    public static final TomlConfigValue.BooleanValue SHOW_SHOP_LIMIT_BARS;
    public static final TomlConfigValue.BooleanValue SHOW_SHOP_PRICE_FACTOR;
    public static final TomlConfigValue.BooleanValue SHOW_MARKETPLACE_LIMIT_BARS;
    public static final TomlConfigValue.BooleanValue SHOW_MARKETPLACE_PRICE_FACTOR;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();
        builder.push("Rendering");
        ENABLE_SHOP_ITEM_RENDERING = builder
                .comment("Enable or disable all item rendering on and around shops",
                        "(floating offer items, crate contents, and front recipe displays).",
                        "Disable this on low-end PCs to maximize FPS in shopping areas.")
                .define("enableShopItemRendering", true);
        builder.pop();

        builder.push("Interface");
        SHOW_SHOP_LIMIT_BARS = builder
                .comment("Show compact vertical bars for daily limits, stock, and restock timers in single-offer Admin Shops (Trade Stand & Market Crate).")
                .define("showShopLimitBars", true);
        SHOW_SHOP_PRICE_FACTOR = builder
                .comment("Show the dynamic price multiplier badge (e.g. x1.25) in single-offer Admin Shops (Trade Stand & Market Crate).")
                .define("showShopPriceFactor", true);
        SHOW_MARKETPLACE_LIMIT_BARS = builder
                .comment("Show compact vertical bars for daily limits, stock, and restock timers in the Marketplace GUI.")
                .define("showMarketplaceLimitBars", true);
        SHOW_MARKETPLACE_PRICE_FACTOR = builder
                .comment("Show the dynamic price multiplier badge (e.g. x1.25) in the Marketplace GUI.")
                .define("showMarketplacePriceFactor", true);
        builder.pop();

        SPEC = builder.build();
    }
}
