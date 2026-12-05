package de.bigbull.marketblocks.feature.visual.npc;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.VillagerProfession;

/**
 * Visual profession options for rendered shop clerk villagers.
 */
public enum VillagerVisualProfession {
    NONE("none"),
    ARMORER("armorer"),
    BUTCHER("butcher"),
    CARTOGRAPHER("cartographer"),
    CLERIC("cleric"),
    FARMER("farmer"),
    FISHERMAN("fisherman"),
    FLETCHER("fletcher"),
    LEATHERWORKER("leatherworker"),
    LIBRARIAN("librarian"),
    MASON("mason"),
    NITWIT("nitwit"),
    SHEPHERD("shepherd"),
    TOOLSMITH("toolsmith"),
    WEAPONSMITH("weaponsmith");

    private final String serializedName;

    VillagerVisualProfession(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    public String translationKey() {
        return "gui.marketblocks.visuals.profession." + serializedName;
    }

    public VillagerVisualProfession next() {
        VillagerVisualProfession[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public VillagerProfession toVillagerProfession() {
        if (this == NONE) {
            return BuiltInRegistries.VILLAGER_PROFESSION.getValue(BuiltInRegistries.VILLAGER_PROFESSION.getDefaultKey());
        }
        Identifier id = Identifier.withDefaultNamespace(serializedName);
        return BuiltInRegistries.VILLAGER_PROFESSION.getOptional(id)
                .orElseGet(() -> BuiltInRegistries.VILLAGER_PROFESSION.getValue(BuiltInRegistries.VILLAGER_PROFESSION.getDefaultKey()));
    }

    public static VillagerVisualProfession fromSerialized(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }
        for (VillagerVisualProfession profession : values()) {
            if (profession.serializedName.equalsIgnoreCase(value)) {
                return profession;
            }
        }
        return NONE;
    }
}
