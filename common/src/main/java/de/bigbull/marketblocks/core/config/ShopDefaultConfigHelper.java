package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;
import de.bigbull.marketblocks.feature.singleoffer.settings.IoRedstoneControl;
import de.bigbull.marketblocks.feature.visual.npc.VillagerVisualProfession;

final class ShopDefaultConfigHelper {

    record GeneralDefaults(
            TomlConfigValue.BooleanValue emitRedstone,
            TomlConfigValue.BooleanValue purchaseSound,
            TomlConfigValue.BooleanValue isClosed) {
    }

    record VillagerDefaults(
            TomlConfigValue.BooleanValue enabled,
            TomlConfigValue.EnumValue<VillagerVisualProfession> profession,
            TomlConfigValue.BooleanValue purchaseParticles,
            TomlConfigValue.BooleanValue purchaseSounds,
            TomlConfigValue.BooleanValue paymentSlotSounds,
            TomlConfigValue.BooleanValue usePlayerSkin) {
    }

    record IoDefaults(
            TomlConfigValue.EnumValue<IoRedstoneControl> redstoneControl,
            TomlConfigValue.BooleanValue allowIo,
            TomlConfigValue.BooleanValue autoIo) {
    }

    record NotificationDefaults(
            TomlConfigValue.BooleanValue notifyPurchase,
            TomlConfigValue.BooleanValue notifyOutOfStock,
            TomlConfigValue.BooleanValue notifyOutputFull,
            TomlConfigValue.BooleanValue notifyCoOwners) {
    }

    private ShopDefaultConfigHelper() {
    }

    static GeneralDefaults defineGeneral(TomlConfigBuilder builder, String pluralShopName) {
        builder.push("General");
        var emitRedstone = builder
                .comment("Emit redstone signal when a trade occurs (Default: false)")
                .define("emitRedstone", false);
        var purchaseSound = builder
                .comment("Play sound upon successful trade (Default: true)")
                .define("purchaseSound", true);
        var isClosed = builder
                .comment("Whether newly placed " + pluralShopName + " start as closed (Default: false)")
                .define("isClosed", false);
        builder.pop();
        return new GeneralDefaults(emitRedstone, purchaseSound, isClosed);
    }

    static VillagerDefaults defineVillager(TomlConfigBuilder builder) {
        builder.push("Villager");
        var enabled = builder
                .comment("Show visual NPC by default (Default: false)")
                .define("enabled", false);
        var profession = builder
                .comment("Default profession of the visual NPC")
                .defineEnum("profession", VillagerVisualProfession.NONE);
        var purchaseParticles = builder
                .comment("Spawn happy villager particles upon trade (Default: true)")
                .define("purchaseParticles", true);
        var purchaseSounds = builder
                .comment("Play villager trade sound upon purchase (Default: true)")
                .define("purchaseSounds", true);
        var paymentSlotSounds = builder
                .comment("Play villager ambient sounds when payment slots change (Default: false)")
                .define("paymentSlotSounds", false);
        var usePlayerSkin = builder
                .comment("Use the owner's player skin for the visual NPC (Default: false)")
                .define("usePlayerSkin", false);
        builder.pop();
        return new VillagerDefaults(enabled, profession, purchaseParticles, purchaseSounds, paymentSlotSounds, usePlayerSkin);
    }

    static IoDefaults defineIo(TomlConfigBuilder builder) {
        builder.push("IO");
        var redstoneControl = builder
                .comment("Redstone control mode for chest IO (IGNORED, REQUIRE_SIGNAL, REQUIRE_NO_SIGNAL)")
                .defineEnum("redstoneControl", IoRedstoneControl.IGNORED);
        var allowIo = builder
                .comment("Allow chest IO interactions (Default: false)")
                .define("allowIo", false);
        var autoIo = builder
                .comment("Automatically pull/push items periodically (Default: false)")
                .define("autoIo", false);
        builder.pop();
        return new IoDefaults(redstoneControl, allowIo, autoIo);
    }

    static NotificationDefaults defineNotifications(TomlConfigBuilder builder) {
        builder.push("Notifications");
        var notifyPurchase = builder
                .comment("Notify owner upon purchase (Default: true)")
                .define("notifyPurchase", true);
        var notifyOutOfStock = builder
                .comment("Notify owner when stock is empty (Default: true)")
                .define("notifyOutOfStock", true);
        var notifyOutputFull = builder
                .comment("Notify owner when output inventory is full (Default: true)")
                .define("notifyOutputFull", true);
        var notifyCoOwners = builder
                .comment("Send notifications to co-owners as well (Default: false)")
                .define("notifyCoOwners", false);
        builder.pop();
        return new NotificationDefaults(notifyPurchase, notifyOutOfStock, notifyOutputFull, notifyCoOwners);
    }
}
