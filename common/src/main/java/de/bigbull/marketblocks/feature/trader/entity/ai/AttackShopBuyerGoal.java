package de.bigbull.marketblocks.feature.trader.entity.ai;

import de.bigbull.marketblocks.mixin.MobAccessor;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;

/**
 * Target goal that lets hostile mobs hunt Trader NPCs.
 */
public class AttackShopBuyerGoal extends NearestAttackableTargetGoal<ShopBuyerEntity> {

    public AttackShopBuyerGoal(Mob mob) {
        super(mob, ShopBuyerEntity.class, 10, true, false,
                (target, level) -> target instanceof ShopBuyerEntity buyer && !buyer.isInvisible());
    }

    public static void addHostileTargetGoal(Mob mob) {
        boolean huntsTraders = (mob instanceof Zombie && !(mob instanceof ZombifiedPiglin))
                || mob instanceof AbstractIllager || mob instanceof Ravager;
        if (huntsTraders) {
            GoalSelector targetSelector = ((MobAccessor) mob).marketblocks$getTargetSelector();
            boolean alreadyHasGoal = targetSelector.getAvailableGoals().stream()
                    .anyMatch(wg -> wg.getGoal() instanceof AttackShopBuyerGoal);
            if (!alreadyHasGoal) {
                targetSelector.addGoal(3, new AttackShopBuyerGoal(mob));
            }
        }
    }
}
