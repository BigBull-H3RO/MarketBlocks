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

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();
        builder.push("Rendering");
        ENABLE_SHOP_ITEM_RENDERING = builder
                .comment("Enable or disable all item rendering on and around shops",
                        "(floating offer items, crate contents, and front recipe displays).",
                        "Disable this on low-end PCs to maximize FPS in shopping areas.")
                .define("enableShopItemRendering", true);
        builder.pop();

        SPEC = builder.build();
    }
}
