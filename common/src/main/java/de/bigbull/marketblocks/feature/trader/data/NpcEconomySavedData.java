package de.bigbull.marketblocks.feature.trader.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.TraderConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stores per-world item saturation for the Trader NPC economy.
 */
public class NpcEconomySavedData extends SavedData {
    public static final Identifier DATA_NAME = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "npc_economy");
    private static final double TICKS_PER_HOUR = 72000.0;
    private static final long MIN_DECAY_INTERVAL_TICKS = 20L;

    private final Map<Item, Double> itemSaturation = new HashMap<>();
    private long lastDecayGameTime = 0L;

    private record ItemSaturationEntry(Item item, double saturation) {
        public static final Codec<ItemSaturationEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("Item").forGetter(ItemSaturationEntry::item),
                Codec.DOUBLE.fieldOf("Saturation").forGetter(ItemSaturationEntry::saturation)
        ).apply(instance, ItemSaturationEntry::new));
    }

    public static final Codec<NpcEconomySavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemSaturationEntry.CODEC.listOf().optionalFieldOf("SaturationPool", List.of())
                    .forGetter(data -> {
                        List<ItemSaturationEntry> list = new ArrayList<>();
                        data.itemSaturation.forEach((k, v) -> list.add(new ItemSaturationEntry(k, v)));
                        return list;
                    }),
            Codec.LONG.optionalFieldOf("LastDecayGameTime", 0L).forGetter(data -> data.lastDecayGameTime)
    ).apply(instance, (entries, lastDecay) -> {
        NpcEconomySavedData data = new NpcEconomySavedData();
        for (ItemSaturationEntry entry : entries) {
            data.itemSaturation.put(entry.item(), entry.saturation());
        }
        data.lastDecayGameTime = lastDecay;
        return data;
    }));

    public static final SavedDataType<NpcEconomySavedData> TYPE = new SavedDataType<>(
            DATA_NAME,
            NpcEconomySavedData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    public NpcEconomySavedData() {
    }

    public static NpcEconomySavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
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
}
