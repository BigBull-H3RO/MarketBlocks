package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import de.bigbull.marketblocks.feature.singleoffer.block.CrateLayoutMode;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoRedstoneControl;
import de.bigbull.marketblocks.feature.visual.npc.VillagerVisualProfession;

public class MarketCrateConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_EMIT_REDSTONE;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_PURCHASE_SOUND;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_IS_CLOSED;

    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_VILLAGER_NPC_ENABLED;
    public static final TomlConfigValue.EnumValue<VillagerVisualProfession> MARKETCRATE_DEFAULT_VILLAGER_PROFESSION;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_PURCHASE_PARTICLES;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_PURCHASE_SOUNDS;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_PAYMENT_SLOT_SOUNDS;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_USE_PLAYER_SKIN;

    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_ITEM_VISIBLE;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_ITEM_FULLBRIGHT;
    public static final TomlConfigValue.DoubleValue MARKETCRATE_DEFAULT_ITEM_SCALE;
    public static final TomlConfigValue.IntValue MARKETCRATE_DEFAULT_ITEM_COUNT;
    public static final TomlConfigValue.EnumValue<CrateLayoutMode> MARKETCRATE_DEFAULT_ITEM_LAYOUT_MODE;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_ITEM_DYNAMIC_FILL;
    public static final TomlConfigValue.DoubleValue MARKETCRATE_DEFAULT_ITEM_ROTATION;
    public static final TomlConfigValue.DoubleValue MARKETCRATE_DEFAULT_ITEM_SPACING_XZ;
    public static final TomlConfigValue.DoubleValue MARKETCRATE_DEFAULT_ITEM_SPACING_Y;
    public static final TomlConfigValue.DoubleValue MARKETCRATE_DEFAULT_ITEM_CHAOS_ROTATION;

    public static final TomlConfigValue.EnumValue<IoRedstoneControl> MARKETCRATE_DEFAULT_REDSTONE_CONTROL;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_ALLOW_IO;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_AUTO_IO;

    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_NOTIFY_PURCHASE;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_NOTIFY_OUT_OF_STOCK;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_NOTIFY_OUTPUT_FULL;
    public static final TomlConfigValue.BooleanValue MARKETCRATE_DEFAULT_NOTIFY_CO_OWNERS;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();

        var general = ShopDefaultConfigHelper.defineGeneral(builder, "Market Crates");
        MARKETCRATE_DEFAULT_EMIT_REDSTONE = general.emitRedstone();
        MARKETCRATE_DEFAULT_PURCHASE_SOUND = general.purchaseSound();
        MARKETCRATE_DEFAULT_IS_CLOSED = general.isClosed();

        var villager = ShopDefaultConfigHelper.defineVillager(builder);
        MARKETCRATE_DEFAULT_VILLAGER_NPC_ENABLED = villager.enabled();
        MARKETCRATE_DEFAULT_VILLAGER_PROFESSION = villager.profession();
        MARKETCRATE_DEFAULT_PURCHASE_PARTICLES = villager.purchaseParticles();
        MARKETCRATE_DEFAULT_PURCHASE_SOUNDS = villager.purchaseSounds();
        MARKETCRATE_DEFAULT_PAYMENT_SLOT_SOUNDS = villager.paymentSlotSounds();
        MARKETCRATE_DEFAULT_USE_PLAYER_SKIN = villager.usePlayerSkin();

        builder.push("Visuals");
        MARKETCRATE_DEFAULT_ITEM_VISIBLE = builder
                .comment("Display items in the crate (Default: true)")
                .define("visible", true);
        MARKETCRATE_DEFAULT_ITEM_FULLBRIGHT = builder
                .comment("Render item with full brightness (Default: false)")
                .define("fullbright", false);
        MARKETCRATE_DEFAULT_ITEM_SCALE = builder
                .comment("Scale of items inside the crate (Default: 1.0)")
                .defineInRange("scale", 1.0, 0.5, 1.5);
        MARKETCRATE_DEFAULT_ITEM_COUNT = builder
                .comment("Number of rendered items inside the crate (Default: 1)")
                .defineInRange("itemCount", 1, 1, 99);
        MARKETCRATE_DEFAULT_ITEM_LAYOUT_MODE = builder
                .comment("Layout mode for items inside the crate (SCATTERED, STACKED)")
                .defineEnum("layoutMode", CrateLayoutMode.STACKED);
        MARKETCRATE_DEFAULT_ITEM_DYNAMIC_FILL = builder
                .comment("Dynamically scale rendered item count based on remaining stock (Default: false)")
                .define("dynamicFill", false);
        MARKETCRATE_DEFAULT_ITEM_ROTATION = builder
                .comment("Base rotation angle in degrees (Default: 0.0)")
                .defineInRange("rotation", 0.0, 0.0, 360.0);
        MARKETCRATE_DEFAULT_ITEM_SPACING_XZ = builder
                .comment("Horizontal spacing between items (Default: 0.0)")
                .defineInRange("spacingXZ", 0.0, -0.25, 0.25);
        MARKETCRATE_DEFAULT_ITEM_SPACING_Y = builder
                .comment("Vertical spacing between item layers (Default: 0.0)")
                .defineInRange("spacingY", 0.0, 0.0, 2.0);
        MARKETCRATE_DEFAULT_ITEM_CHAOS_ROTATION = builder
                .comment("Random jitter / chaos rotation amount (Default: 0.0)")
                .defineInRange("chaosRotation", 0.0, 0.0, 1.0);
        builder.pop();

        var io = ShopDefaultConfigHelper.defineIo(builder);
        MARKETCRATE_DEFAULT_REDSTONE_CONTROL = io.redstoneControl();
        MARKETCRATE_DEFAULT_ALLOW_IO = io.allowIo();
        MARKETCRATE_DEFAULT_AUTO_IO = io.autoIo();

        var notifications = ShopDefaultConfigHelper.defineNotifications(builder);
        MARKETCRATE_DEFAULT_NOTIFY_PURCHASE = notifications.notifyPurchase();
        MARKETCRATE_DEFAULT_NOTIFY_OUT_OF_STOCK = notifications.notifyOutOfStock();
        MARKETCRATE_DEFAULT_NOTIFY_OUTPUT_FULL = notifications.notifyOutputFull();
        MARKETCRATE_DEFAULT_NOTIFY_CO_OWNERS = notifications.notifyCoOwners();

        SPEC = builder.build();
    }
}
