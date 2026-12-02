package de.bigbull.marketblocks.core.config;

import de.bigbull.marketblocks.core.config.toml.TomlConfigBuilder;
import de.bigbull.marketblocks.core.config.toml.TomlConfigSpec;
import de.bigbull.marketblocks.core.config.toml.TomlConfigValue;

public class TraderConfig {
    public static final TomlConfigSpec SPEC;

    public static final TomlConfigValue.BooleanValue SPAWN_ENABLED;
    public static final TomlConfigValue.BooleanValue PREFER_DAYTIME_SPAWN;

    public static final TomlConfigValue.IntValue DESPAWN_TICKS;
    public static final TomlConfigValue.IntValue DESPAWN_PLAYER_DISTANCE;
    public static final TomlConfigValue.IntValue MAX_SHOPS_PER_VISIT;
    public static final TomlConfigValue.IntValue CITIZEN_MIN_BUDGET;
    public static final TomlConfigValue.IntValue CITIZEN_MAX_BUDGET;
    public static final TomlConfigValue.IntValue WEALTHY_MIN_BUDGET;
    public static final TomlConfigValue.IntValue WEALTHY_MAX_BUDGET;
    public static final TomlConfigValue.IntValue NOBLE_MIN_BUDGET;
    public static final TomlConfigValue.IntValue NOBLE_MAX_BUDGET;
    public static final TomlConfigValue.BooleanValue ALLOW_ADMIN_SHOPS;
    public static final TomlConfigValue.BooleanValue NAMES_ENABLED;

    public static final TomlConfigValue.BooleanValue DYNAMIC_PRICING_ENABLED;
    public static final TomlConfigValue.DoubleValue DYNAMIC_PRICING_DECAY_RATE;
    public static final TomlConfigValue.DoubleValue DYNAMIC_PRICING_MIN_MULTIPLIER;
    public static final TomlConfigValue.DoubleValue DYNAMIC_PRICING_SATURATION_PER_UNIT;
    public static final TomlConfigValue.DoubleValue DYNAMIC_PRICING_CRAFTING_BONUS;

    public static final TomlConfigValue.BooleanValue RAGE_MODE_ENABLED;

    public static final TomlConfigValue.BooleanValue DROP_RANK_LOOT;
    public static final TomlConfigValue.IntValue PURCHASED_GOODS_DROP_CHANCE_PERCENT;
    public static final TomlConfigValue.IntValue PURCHASED_GOODS_MAX_DROP_QUANTITY_PERCENT;

    static {
        TomlConfigBuilder builder = new TomlConfigBuilder();

        builder.push("Spawning");
        SPAWN_ENABLED = builder
                .comment("Enable spawning of Wandering Trader NPCs that buy items from SingleOfferShops")
                .define("enabled", true);
        PREFER_DAYTIME_SPAWN = builder
                .comment("If true, traders will only spawn during daytime (like the vanilla Wandering Trader)")
                .define("preferDaytime", true);
        builder.pop();

        builder.push("Behavior");
        DESPAWN_TICKS = builder
                .comment("Time in ticks before a trader despawns. Default: 48000 (~40 minutes, same as vanilla Wandering Trader)")
                .defineInRange("despawnTicks", 48000, 6000, 120000);
        DESPAWN_PLAYER_DISTANCE = builder
                .comment("Minimum distance in blocks away from any player before a departing trader can despawn with smoke particles. Default: 36")
                .defineInRange("despawnPlayerDistance", 36, 16, 128);
        MAX_SHOPS_PER_VISIT = builder
                .comment("Maximum number of distinct shops a trader will visit before despawning. Default: 5")
                .defineInRange("maxShopsPerVisit", 5, 1, 20);
        CITIZEN_MIN_BUDGET = builder
                .comment("Minimum budget (currency points, where 1 Emerald = 10, 1 Iron = 2.5, 1 Diamond = 20) for Citizen rank traders. Default: 32")
                .defineInRange("citizenMinBudget", 32, 1, 1024);
        CITIZEN_MAX_BUDGET = builder
                .comment("Maximum budget (currency points) for Citizen rank traders. Default: 128")
                .defineInRange("citizenMaxBudget", 128, 1, 2048);
        WEALTHY_MIN_BUDGET = builder
                .comment("Minimum budget (currency points) for Wealthy rank traders. Default: 256")
                .defineInRange("wealthyMinBudget", 256, 1, 4096);
        WEALTHY_MAX_BUDGET = builder
                .comment("Maximum budget (currency points) for Wealthy rank traders. Default: 1024")
                .defineInRange("wealthyMaxBudget", 1024, 1, 8192);
        NOBLE_MIN_BUDGET = builder
                .comment("Minimum budget (currency points) for Noble rank traders. Default: 1024")
                .defineInRange("nobleMinBudget", 1024, 1, 16384);
        NOBLE_MAX_BUDGET = builder
                .comment("Maximum budget (currency points) for Noble rank traders. Default: 8192")
                .defineInRange("nobleMaxBudget", 8192, 1, 65536);
        ALLOW_ADMIN_SHOPS = builder
                .comment("Whether traders are allowed to buy from Admin Shops (infinite supply). Default: true")
                .define("allowAdminShops", true);
        NAMES_ENABLED = builder
                .comment("Give traders randomized medieval trader names with custom nametags. Default: true")
                .define("namesEnabled", true);
        builder.pop();

        builder.push("DynamicPricing");
        DYNAMIC_PRICING_ENABLED = builder
                .comment("Enable dynamic NPC pricing based on item market saturation (supply/demand). Default: true")
                .define("enabled", true);
        DYNAMIC_PRICING_DECAY_RATE = builder
                .comment("Decay rate per hour (reduces saturation over time, 0.05 = 5% decay/hour). Default: 0.05")
                .defineInRange("decayRatePerHour", 0.05, 0.0, 1.0);
        DYNAMIC_PRICING_MIN_MULTIPLIER = builder
                .comment("Minimum price multiplier when market is completely saturated (0.25 = 25% of base price). Default: 0.25")
                .defineInRange("minMultiplier", 0.25, 0.05, 1.0);
        DYNAMIC_PRICING_SATURATION_PER_UNIT = builder
                .comment("Saturation increase per unit sold (0.005 = 200 items sold gives 1.0 saturation). Default: 0.005")
                .defineInRange("saturationPerUnit", 0.005, 0.0001, 0.1);
        DYNAMIC_PRICING_CRAFTING_BONUS = builder
                .comment("Price bonus per crafting step for processed goods (0.10 = +10% per step). Default: 0.10")
                .defineInRange("craftingBonusPerStep", 0.10, 0.0, 0.50);
        builder.pop();

        builder.push("EasterEggs");
        RAGE_MODE_ENABLED = builder
                .comment("If true, wandering traders get angry when provoked by players and fight back! Default: true")
                .define("rageModeEnabled", true);
        builder.pop();

        builder.push("Loot");
        DROP_RANK_LOOT = builder
                .comment("Whether traders drop rank-based loot (emeralds, nuggets, food, metals) upon death. Default: true")
                .define("dropRankLoot", true);
        PURCHASED_GOODS_DROP_CHANCE_PERCENT = builder
                .comment("Chance in percent (0 - 100) that each stack of purchased goods is dropped upon death. Keep low to prevent farming traders! Default: 10")
                .defineInRange("purchasedGoodsDropChancePercent", 10, 0, 100);
        PURCHASED_GOODS_MAX_DROP_QUANTITY_PERCENT = builder
                .comment("Maximum percentage of a purchased stack that can drop if the drop chance succeeds (1 - 100). Default: 25")
                .defineInRange("purchasedGoodsMaxDropQuantityPercent", 25, 1, 100);
        builder.pop();

        SPEC = builder.build();
    }
}
