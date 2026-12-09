package de.bigbull.marketblocks.feature.singleoffer.settings;

import com.mojang.serialization.Codec;

/**
 * Classification category for a single-offer shop.
 */
public enum ShopCategory {
    GENERAL("general"),
    WEAPONS_ARMOR("weapons_armor"),
    TOOLS("tools"),
    BLOCKS("blocks"),
    FOOD_POTIONS("food_potions"),
    VALUABLES("valuables"),
    MISC("misc");

    public static final Codec<ShopCategory> CODEC = Codec.STRING.xmap(ShopCategory::fromId, ShopCategory::getId);

    private final String id;

    ShopCategory(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public static ShopCategory fromId(String id) {
        for (ShopCategory category : values()) {
            if (category.getId().equalsIgnoreCase(id)) {
                return category;
            }
        }
        return GENERAL;
    }

    public ShopCategory next() {
        return values()[(this.ordinal() + 1) % values().length];
    }
}
