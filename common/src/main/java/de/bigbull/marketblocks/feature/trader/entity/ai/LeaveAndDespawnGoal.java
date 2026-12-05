package de.bigbull.marketblocks.feature.trader.entity.ai;

import de.bigbull.marketblocks.core.config.TraderConfig;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class LeaveAndDespawnGoal extends Goal {
    private static final int SOFT_TIMEOUT_TICKS = 600;
    private static final int HARD_DESPAWN_OFFSET = -200;
    private static final int MIN_WALK_BEFORE_DESPAWN = 100;
    private static final int REPATH_INTERVAL_TICKS = 30;

    private final ShopBuyerEntity entity;
    private final double speedModifier;
    private int despawnTimer;
    private int repathCooldown;

    public LeaveAndDespawnGoal(ShopBuyerEntity entity, double speedModifier) {
        this.entity = entity;
        this.speedModifier = speedModifier;
        // Claim MOVE only so head tracking goals remain active while leaving
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return !entity.isRaging() && (entity.getShopsToVisit() <= 0 || entity.getDespawnDelay() <= 0);
    }

    @Override
    public void start() {
        this.despawnTimer = SOFT_TIMEOUT_TICKS;
        this.repathCooldown = 0;
        entity.setTargetShop(null);
        walkAwayFromPlayers();
    }

    @Override
    public void tick() {
        if (repathCooldown > 0) {
            repathCooldown--;
        }

        if (entity.getNavigation().isDone() && repathCooldown <= 0) {
            walkAwayFromPlayers();
        }

        despawnTimer--;
        boolean canDespawn = false;
        double safeDistance = TraderConfig.DESPAWN_PLAYER_DISTANCE.get();

        if (despawnTimer <= 0) {
            Player nearest = entity.level().getNearestPlayer(entity, 16.0D);
            if (nearest == null || despawnTimer < HARD_DESPAWN_OFFSET) {
                canDespawn = true;
            }
        } else if (despawnTimer < SOFT_TIMEOUT_TICKS - MIN_WALK_BEFORE_DESPAWN) {
            canDespawn = canQuietlyDespawn(safeDistance);
        }

        if (canDespawn) {
            if (entity.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.POOF,
                        entity.getX(), entity.getY() + 1.0D, entity.getZ(),
                        12, 0.4, 0.5, 0.4, 0.05);
                serverLevel.playSound(null, entity.blockPosition(), SoundEvents.WANDERING_TRADER_DISAPPEARED,
                        SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
            entity.discard();
        }
    }

    private boolean canQuietlyDespawn(double safeDistance) {
        double safeDistSq = safeDistance * safeDistance;
        for (Player player : entity.level().players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            double distSq = entity.distanceToSqr(player);
            if (distSq < safeDistSq && (distSq < 400.0D || player.hasLineOfSight(entity))) {
                return false;
            }
        }
        return true;
    }

    private void walkAwayFromPlayers() {
        this.repathCooldown = REPATH_INTERVAL_TICKS;

        double safeDistance = TraderConfig.DESPAWN_PLAYER_DISTANCE.get();
        double searchRadius = Math.max(48.0D, safeDistance + 16.0D);
        Player nearest = entity.level().getNearestPlayer(entity, searchRadius);
        Vec3 targetPos = null;

        if (nearest != null) {
            targetPos = DefaultRandomPos.getPosAway(entity, 16, 7, nearest.position());
        }
        if (targetPos == null) {
            targetPos = DefaultRandomPos.getPos(entity, 12, 7);
        }
        if (targetPos != null) {
            entity.getNavigation().moveTo(targetPos.x, targetPos.y, targetPos.z, speedModifier);
        }
    }
}
