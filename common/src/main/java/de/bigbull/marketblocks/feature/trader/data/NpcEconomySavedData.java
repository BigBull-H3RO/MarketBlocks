package de.bigbull.marketblocks.feature.trader.data;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.TraderConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Stores per-world item saturation for the Trader NPC economy.
 */
public class NpcEconomySavedData extends SavedData {
    public static final String DATA_NAME = Constants.MOD_ID + "_npc_economy";
    private static final double TICKS_PER_HOUR = 72000.0;
    private static final long MIN_DECAY_INTERVAL_TICKS = 20L;
    private static final SavedData.Factory<NpcEconomySavedData> FACTORY =
            new SavedData.Factory<>(NpcEconomySavedData::new, NpcEconomySavedData::load, null);

    private final Map<Item, Double> itemSaturation = new HashMap<>();
    private long lastDecayGameTime = 0L;

    public NpcEconomySavedData() {
    }

    public static NpcEconomySavedData get(ServerLevel level) {
        ServerLevel storageLevel = level.getServer() != null ? level.getServer().overworld() : level;
        return storageLevel.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private void applyDecay(ServerLevel level) {
        long currentGameTime = level.getGameTime();
        if (lastDecayGameTime == 0L) {
            lastDecayGameTime = currentGameTime;
            setDirty();
            return;
        }

        long diff = currentGameTime - lastDecayGameTime;
        if (diff < MIN_DECAY_INTERVAL_TICKS) {
            return;
        }

        double decayRate = TraderConfig.DYNAMIC_PRICING_DECAY_RATE.get();
        if (Double.isFinite(decayRate) && decayRate > 0.0 && !itemSaturation.isEmpty()) {
            double decayAmount = (diff / TICKS_PER_HOUR) * decayRate;
            if (Double.isFinite(decayAmount) && decayAmount > 0.0) {
                itemSaturation.entrySet().removeIf(entry -> {
                    double newVal = entry.getValue() - decayAmount;
                    if (!Double.isFinite(newVal) || newVal <= 0.0) {
                        return true;
                    }
                    entry.setValue(newVal);
                    return false;
                });
                lastDecayGameTime = currentGameTime;
                setDirty();
            }
        } else {
            lastDecayGameTime = currentGameTime;
        }
    }

    public double getDemandMultiplier(Item item, ServerLevel level) {
        if (!TraderConfig.DYNAMIC_PRICING_ENABLED.get()) {
            return 1.0;
        }

        applyDecay(level);

        double saturation = itemSaturation.getOrDefault(item, 0.0);
        double min = TraderConfig.DYNAMIC_PRICING_MIN_MULTIPLIER.get();
        return Math.max(min, Math.min(1.0, 1.0 - saturation));
    }

    public Set<Item> getSaturatedItems() {
        return Collections.unmodifiableSet(itemSaturation.keySet());
    }

    public void registerSale(Item item, int amount, ServerLevel level) {
        if (!TraderConfig.DYNAMIC_PRICING_ENABLED.get() || amount <= 0) {
            return;
        }

        applyDecay(level);

        double saturationPerUnit = TraderConfig.DYNAMIC_PRICING_SATURATION_PER_UNIT.get();
        double minMultiplier = TraderConfig.DYNAMIC_PRICING_MIN_MULTIPLIER.get();
        if (!Double.isFinite(saturationPerUnit) || saturationPerUnit <= 0.0 || !Double.isFinite(minMultiplier)) {
            return;
        }
        double extraSaturation = amount * saturationPerUnit;
        double maxSaturation = 1.0 - minMultiplier + 0.1;
        double newVal = Math.min(maxSaturation, itemSaturation.getOrDefault(item, 0.0) + extraSaturation);
        if (Double.isFinite(newVal) && newVal > 0.0) {
            itemSaturation.put(item, newVal);
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<Item, Double> entry : itemSaturation.entrySet()) {
            CompoundTag entryTag = new CompoundTag();
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(entry.getKey());
            entryTag.putString("Item", key.toString());
            entryTag.putDouble("Saturation", entry.getValue());
            list.add(entryTag);
        }
        tag.put("SaturationPool", list);
        tag.putLong("LastDecayGameTime", lastDecayGameTime);
        return tag;
    }

    public static NpcEconomySavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        NpcEconomySavedData data = new NpcEconomySavedData();
        if (tag.contains("SaturationPool", Tag.TAG_LIST)) {
            ListTag list = tag.getList("SaturationPool", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entryTag = list.getCompound(i);
                if (entryTag.contains("Item", Tag.TAG_STRING)) {
                    ResourceLocation key = ResourceLocation.tryParse(entryTag.getString("Item"));
                    double saturation = entryTag.getDouble("Saturation");
                    if (key != null && BuiltInRegistries.ITEM.containsKey(key)
                            && Double.isFinite(saturation) && saturation > 0.0) {
                        Item item = BuiltInRegistries.ITEM.getValue(key);
                        data.itemSaturation.put(item, saturation);
                    }
                }
            }
        }
        if (tag.contains("LastDecayGameTime")) {
            data.lastDecayGameTime = tag.getLong("LastDecayGameTime");
        }
        return data;
    }
}
