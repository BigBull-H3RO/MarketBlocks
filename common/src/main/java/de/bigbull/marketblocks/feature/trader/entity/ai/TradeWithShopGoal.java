package de.bigbull.marketblocks.feature.trader.entity.ai;

import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.Locale;

public class TradeWithShopGoal extends Goal {
    private static final int CELEBRATE_TICKS = 35;
    private static final int REJECTION_PAUSE_TICKS = 20;

    private final ShopBuyerEntity entity;
    private final double tradeDistanceSq;

    private int tradeDelay;
    private boolean browsingPhase;
    private int browsingTimer;
    private int celebratingTimer;

    public TradeWithShopGoal(ShopBuyerEntity entity, float tradeDistance) {
        this.entity = entity;
        this.tradeDistanceSq = tradeDistance * tradeDistance;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (entity.isRaging() || entity.isScared() || entity.isInvisible()) {
            return false;
        }
        BlockPos target = entity.getTargetShop();
        if (target == null || !entity.level().isLoaded(target)) {
            return false;
        }
        if (entity.blockPosition().equals(target) || entity.blockPosition().equals(target.above())) {
            return false;
        }
        double dx = entity.getX() - (target.getX() + 0.5D);
        double dz = entity.getZ() - (target.getZ() + 0.5D);
        if (entity.getY() >= target.getY() + 0.30D && (dx * dx + dz * dz) < 0.85D) {
            return false;
        }
        if (!MoveToShopGoal.isInFrontOfShop(entity.level(), target, entity.position())) {
            return false;
        }

        double distToShopSq = entity.distanceToSqr(Vec3.atCenterOf(target));
        if (distToShopSq > tradeDistanceSq) {
            return false;
        }
        return entity.getNavigation().isDone() || distToShopSq <= 4.0D;
    }

    @Override
    public boolean canContinueToUse() {
        if (entity.isRaging() || entity.isScared() || entity.isInvisible()) {
            return false;
        }
        BlockPos target = entity.getTargetShop();
        return target != null && entity.distanceToSqr(Vec3.atCenterOf(target)) <= 16.0;
    }

    @Override
    public void start() {
        this.tradeDelay = 40 + entity.getRandom().nextInt(41);
        this.browsingPhase = false;
        this.browsingTimer = 0;
        this.celebratingTimer = 0;
        entity.setInteractingWithShop(true);
        entity.getNavigation().stop();
    }

    @Override
    public void tick() {
        BlockPos target = entity.getTargetShop();
        if (target == null) {
            return;
        }

        if (celebratingTimer > 0) {
            celebratingTimer--;
            entity.getNavigation().stop();

            Player nearbyPlayer = entity.level().getNearestPlayer(entity, 4.0D);
            if (nearbyPlayer != null && entity.hasLineOfSight(nearbyPlayer)) {
                entity.getLookControl().setLookAt(nearbyPlayer.getX(), nearbyPlayer.getEyeY(), nearbyPlayer.getZ(),
                        20.0F, (float) entity.getMaxHeadXRot());
            } else {
                entity.getLookControl().setLookAt(target.getX() + 0.5D, target.getY() + 0.4D, target.getZ() + 0.5D,
                        10.0F, (float) entity.getMaxHeadXRot());
            }

            if (celebratingTimer <= 0) {
                if (!entity.isRaging()) {
                    entity.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                }
                finishAndLeave(target);
            }
            return;
        }

        if (browsingPhase) {
            browsingTimer--;
            entity.getNavigation().stop();
            entity.getLookControl().setLookAt(target.getX() + 0.5D, target.getY() + 0.35D, target.getZ() + 0.5D,
                    10.0F, (float) entity.getMaxHeadXRot());

            if (browsingTimer <= 0) {
                finishAndLeave(target);
            }
            return;
        }

        double lookY = tradeDelay < 25 ? target.getY() + 0.25D : target.getY() + 0.5D;
        entity.getLookControl().setLookAt(target.getX() + 0.5D, lookY, target.getZ() + 0.5D,
                10.0F, (float) entity.getMaxHeadXRot());

        if (tradeDelay > 0) {
            tradeDelay--;
            return;
        }

        executeTrade(target);
    }

    private void executeTrade(BlockPos target) {
        if (!(entity.level() instanceof ServerLevel serverLevel) || !serverLevel.isLoaded(target)) {
            return;
        }

        BlockEntity be = serverLevel.getBlockEntity(target);
        if (be instanceof SingleOfferShopBlockEntity shop) {
            boolean boughtSuccessfully = false;
            ShopBuyerEntity.OfferEvaluation eval = ShopBuyerEntity.OfferEvaluation.INVALID;

            if (!shop.getGeneralSettings().isClosed() && shop.hasOffer()) {
                ItemStack result = shop.getOfferResult();
                eval = entity.evaluateOffer(
                        serverLevel,
                        shop.getGeneralSettings().shopCategory(),
                        result,
                        shop.getOfferPayment1(),
                        shop.getOfferPayment2());

                if (eval.affordable()) {
                    var rnd = entity.getRandom();
                    int desiredQty = switch (entity.getTraderRank()) {
                        case CITIZEN -> eval.categoryInterested() ? 1 + rnd.nextInt(3) : 1 + rnd.nextInt(2);
                        case WEALTHY -> eval.categoryInterested() ? 3 + rnd.nextInt(4) : 2 + rnd.nextInt(3);
                        case NOBLE -> eval.categoryInterested() ? 4 + rnd.nextInt(5) : 3 + rnd.nextInt(4);
                    };

                    if (result.getMaxStackSize() == 1) {
                        desiredQty = Math.min(desiredQty,
                                entity.getTraderRank() == ShopBuyerEntity.TraderRank.CITIZEN ? 1 : 2);
                    }

                    int affordableQty = Math.max(1, (int) (eval.allowedBudget() / Math.max(1, eval.budgetCost())));
                    int maxQty = Math.max(1, Math.min(desiredQty, affordableQty));

                    String rankName = entity.getTraderRank().name().charAt(0)
                            + entity.getTraderRank().name().substring(1).toLowerCase(Locale.ROOT);
                    String buyerName = entity.hasCustomName()
                            ? entity.getCustomName().getString() + " (" + rankName + ")"
                            : "Trader (" + rankName + ")";

                    int bought = shop.getOfferManager().processNpcPurchase(maxQty, buyerName);
                    if (bought > 0) {
                        boughtSuccessfully = true;
                        int totalCost = (int) Math.min(Integer.MAX_VALUE, (long) eval.budgetCost() * bought);
                        entity.reduceBudget(totalCost);
                        entity.incrementSuccessfulPurchases();

                        // Mark visited immediately so combat/panic interruptions during celebration cannot double-buy
                        entity.addVisitedShop(target);

                        if (shop.isAdminShopEnabled()) {
                            entity.markCarryingNonDroppableGoods();
                        } else {
                            long totalResultCount = (long) result.getCount() * bought;
                            int maxStack = Math.max(1, result.getMaxStackSize());
                            while (totalResultCount > 0) {
                                int chunk = (int) Math.min(maxStack, totalResultCount);
                                entity.addPurchasedItem(result.copyWithCount(chunk));
                                totalResultCount -= chunk;
                            }
                        }

                        serverLevel.playSound(null, entity.blockPosition(), SoundEvents.WANDERING_TRADER_YES,
                                SoundSource.NEUTRAL, 1.0F, 1.0F);
                        for (int i = 0; i < 6; i++) {
                            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                    entity.getX() + (entity.getRandom().nextDouble() - 0.5D),
                                    entity.getY() + 1.2D + (entity.getRandom().nextDouble() - 0.5D),
                                    entity.getZ() + (entity.getRandom().nextDouble() - 0.5D),
                                    1, 0.0, 0.0, 0.0, 0.0);
                        }

                        if (!entity.isRaging()) {
                            entity.setItemSlot(EquipmentSlot.MAINHAND, result.copyWithCount(1));
                        }
                        this.celebratingTimer = CELEBRATE_TICKS;
                        return;
                    }
                }
            }

            if (!boughtSuccessfully) {
                serverLevel.playSound(null, entity.blockPosition(), SoundEvents.WANDERING_TRADER_NO,
                        SoundSource.NEUTRAL, 0.8F, 1.0F);

                boolean outOfBudget = eval.goodDeal() && !eval.affordable();
                spawnSmokePuffs(serverLevel, outOfBudget ? 4 : 3);
                if (outOfBudget) {
                    serverLevel.sendParticles(ParticleTypes.SPLASH,
                            entity.getX(), entity.getEyeY() + 0.1D, entity.getZ(),
                            5, 0.25, 0.15, 0.25, 0.05);
                }

                this.browsingPhase = true;
                this.browsingTimer = REJECTION_PAUSE_TICKS;
                return;
            }
        }

        finishAndLeave(target);
    }

    private void spawnSmokePuffs(ServerLevel level, int count) {
        for (int i = 0; i < count; i++) {
            level.sendParticles(ParticleTypes.SMOKE,
                    entity.getX() + (entity.getRandom().nextDouble() - 0.5D) * 0.4D,
                    entity.getY() + 1.2D + (entity.getRandom().nextDouble() - 0.5D) * 0.4D,
                    entity.getZ() + (entity.getRandom().nextDouble() - 0.5D) * 0.4D,
                    1, 0.0, 0.0, 0.0, 0.01);
        }
    }

    @Override
    public void stop() {
        if (!entity.isRaging()) {
            entity.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (this.celebratingTimer > 0) {
            entity.onShopVisitComplete();
            entity.setTargetShop(null);
        }
        this.celebratingTimer = 0;
        this.browsingPhase = false;
        entity.setInteractingWithShop(false);
    }

    private void finishAndLeave(BlockPos target) {
        entity.setInteractingWithShop(false);
        if (entity.level() instanceof ServerLevel sl) {
            if (!entity.isRaging()) {
                entity.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            entity.addVisitedShop(target);
            entity.onShopVisitComplete();

            if (entity.getShopsToVisit() > 0) {
                entity.delayNextShopSearch(sl.getGameTime(), 100 + entity.getRandom().nextInt(200));
            }

            Vec3 randomPos = DefaultRandomPos.getPos(entity, 10, 4);
            if (randomPos != null) {
                entity.getNavigation().moveTo(randomPos.x, randomPos.y, randomPos.z, 0.55D);
            }
        }
        entity.setTargetShop(null);
    }
}
