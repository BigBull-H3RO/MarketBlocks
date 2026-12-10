package de.bigbull.marketblocks.feature.singleoffer.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.predicates.ContextAwarePredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * Advancement trigger for cumulative item sales in a player shop.
 */
public class ShopSellTrigger extends SimpleCriterionTrigger<ShopSellTrigger.TriggerInstance> {

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void trigger(ServerPlayer player, int totalSellCount) {
        this.trigger(player, instance -> instance.matches(totalSellCount));
    }

    public record TriggerInstance(Optional<ContextAwarePredicate> player, int minSellCount)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(
                instance -> instance.group(
                        EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                        Codec.INT.optionalFieldOf("min_sell_count", 1).forGetter(TriggerInstance::minSellCount))
                        .apply(instance, TriggerInstance::new));

        public boolean matches(int totalSellCount) {
            return totalSellCount >= minSellCount;
        }
    }
}
