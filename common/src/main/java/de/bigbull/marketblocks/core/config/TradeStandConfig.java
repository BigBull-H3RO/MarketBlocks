package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoRedstoneControl;
import de.bigbull.marketblocks.feature.visual.npc.VillagerVisualProfession;

public class TradeStandConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_EMIT_REDSTONE;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_PURCHASE_SOUND;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_IS_CLOSED;

    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_VILLAGER_NPC_ENABLED;
    public static final TomlConfigValue.EnumValue<VillagerVisualProfession> TRADESTAND_DEFAULT_VILLAGER_PROFESSION;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_PURCHASE_PARTICLES;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_PURCHASE_SOUNDS;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_PAYMENT_SLOT_SOUNDS;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_USE_PLAYER_SKIN;

    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_ITEM_VISIBLE;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_ITEM_FULLBRIGHT;
    public static final TomlConfigValue.DoubleValue TRADESTAND_DEFAULT_ITEM_SCALE;
    public static final TomlConfigValue.DoubleValue TRADESTAND_DEFAULT_ITEM_SPEED;
    public static final TomlConfigValue.DoubleValue TRADESTAND_DEFAULT_ITEM_HEIGHT_OFFSET;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_ITEM_BOBBING;

    public static final TomlConfigValue.EnumValue<IoRedstoneControl> TRADESTAND_DEFAULT_REDSTONE_CONTROL;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_ALLOW_IO;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_AUTO_IO;

    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_NOTIFY_PURCHASE;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_NOTIFY_OUT_OF_STOCK;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_NOTIFY_OUTPUT_FULL;
    public static final TomlConfigValue.BooleanValue TRADESTAND_DEFAULT_NOTIFY_CO_OWNERS;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();

        var general = ShopDefaultConfigHelper.defineGeneral(builder, "TradeStands");
        TRADESTAND_DEFAULT_EMIT_REDSTONE = general.emitRedstone();
        TRADESTAND_DEFAULT_PURCHASE_SOUND = general.purchaseSound();
        TRADESTAND_DEFAULT_IS_CLOSED = general.isClosed();

        var villager = ShopDefaultConfigHelper.defineVillager(builder);
        TRADESTAND_DEFAULT_VILLAGER_NPC_ENABLED = villager.enabled();
        TRADESTAND_DEFAULT_VILLAGER_PROFESSION = villager.profession();
        TRADESTAND_DEFAULT_PURCHASE_PARTICLES = villager.purchaseParticles();
        TRADESTAND_DEFAULT_PURCHASE_SOUNDS = villager.purchaseSounds();
        TRADESTAND_DEFAULT_PAYMENT_SLOT_SOUNDS = villager.paymentSlotSounds();
        TRADESTAND_DEFAULT_USE_PLAYER_SKIN = villager.usePlayerSkin();

        builder.push("Visuals");
        TRADESTAND_DEFAULT_ITEM_VISIBLE = builder
                .comment("Display floating offer item (Default: true)")
                .define("visible", true);
        TRADESTAND_DEFAULT_ITEM_FULLBRIGHT = builder
                .comment("Render item with full brightness (Default: false)")
                .define("fullbright", false);
        TRADESTAND_DEFAULT_ITEM_SCALE = builder
                .comment("Scale of the floating item (Default: 1.0)")
                .defineInRange("scale", 1.0, 0.5, 1.5);
        TRADESTAND_DEFAULT_ITEM_SPEED = builder
                .comment("Rotation speed of the floating item (Default: 0.75)")
                .defineInRange("speed", 0.75, 0.0, 1.5);
        TRADESTAND_DEFAULT_ITEM_HEIGHT_OFFSET = builder
                .comment("Vertical height offset of the floating item (Default: 0.0)")
                .defineInRange("heightOffset", 0.0, -0.25, 0.25);
        TRADESTAND_DEFAULT_ITEM_BOBBING = builder
                .comment("Enable gentle up/down bobbing motion (Default: false)")
                .define("bobbing", false);
        builder.pop();

        var io = ShopDefaultConfigHelper.defineIo(builder);
        TRADESTAND_DEFAULT_REDSTONE_CONTROL = io.redstoneControl();
        TRADESTAND_DEFAULT_ALLOW_IO = io.allowIo();
        TRADESTAND_DEFAULT_AUTO_IO = io.autoIo();

        var notifications = ShopDefaultConfigHelper.defineNotifications(builder);
        TRADESTAND_DEFAULT_NOTIFY_PURCHASE = notifications.notifyPurchase();
        TRADESTAND_DEFAULT_NOTIFY_OUT_OF_STOCK = notifications.notifyOutOfStock();
        TRADESTAND_DEFAULT_NOTIFY_OUTPUT_FULL = notifications.notifyOutputFull();
        TRADESTAND_DEFAULT_NOTIFY_CO_OWNERS = notifications.notifyCoOwners();

        SPEC = builder.build();
    }
}
