package de.bigbull.marketblocks.feature.trader.entity.ai;

import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class MoveToShopGoal extends Goal {
    private static final int BASE_PATHFIND_TICKS = 200;
    private static final int MAX_PATHFIND_CAP_TICKS = 1200;
    private static final int REPATH_INTERVAL_TICKS = 20;

    private final ShopBuyerEntity entity;
    private final double speedModifier;
    private final float stopDistance;

    private int maxPathfindTicks = BASE_PATHFIND_TICKS;
    private int pathfindTimer;
    private int repathCooldown;
    private Vec3 cachedStandVec;

    public MoveToShopGoal(ShopBuyerEntity entity, double speedModifier, float stopDistance) {
        this.entity = entity;
        this.speedModifier = speedModifier;
        this.stopDistance = stopDistance;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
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
        if (isElevatedOnShop(target)) {
            return true;
        }
        Vec3 standVec = getTargetStandingVec(entity.level(), target, entity);
        return entity.distanceToSqr(standVec) > (stopDistance * stopDistance);
    }

    private boolean isElevatedOnShop(BlockPos shopPos) {
        double dx = entity.getX() - (shopPos.getX() + 0.5D);
        double dz = entity.getZ() - (shopPos.getZ() + 0.5D);
        return entity.getY() >= shopPos.getY() + 0.30D && (dx * dx + dz * dz) < 0.85D;
    }

    private static Direction getShopFacing(Level level, BlockPos shopPos) {
        if (!level.isLoaded(shopPos)) {
            return Direction.NORTH;
        }
        BlockState state = level.getBlockState(shopPos);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }
        return Direction.NORTH;
    }

    public static BlockPos getTargetStandingPos(Level level, BlockPos shopPos) {
        Direction facing = getShopFacing(level, shopPos);
        BlockPos directFront = shopPos.relative(facing);
        if (isWalkable(level, directFront)) {
            return directFront;
        }

        // Fall back to positions in front of a counter or slightly to the sides
        BlockPos[] candidates = new BlockPos[] {
                directFront.relative(facing),
                directFront.relative(facing.getClockWise()),
                directFront.relative(facing.getCounterClockWise()),
                directFront.relative(facing).relative(facing.getClockWise()),
                directFront.relative(facing).relative(facing.getCounterClockWise()),
                directFront.relative(facing, 2)
        };

        for (BlockPos cand : candidates) {
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos testPos = cand.above(dy);
                if (isWalkable(level, testPos)) {
                    return testPos;
                }
            }
            if (isWalkable(level, cand.above(1))) {
                return cand.above(1);
            }
        }

        return directFront;
    }

    public static Vec3 getTargetStandingVec(Level level, BlockPos shopPos, ShopBuyerEntity entity) {
        Direction facing = getShopFacing(level, shopPos);
        BlockPos directFront = shopPos.relative(facing);
        BlockPos standBlock = getTargetStandingPos(level, shopPos);

        double fx = facing.getStepX();
        double fz = facing.getStepZ();
        double px = -fz;
        double pz = fx;

        long seed = ((long) entity.getId() << 32) ^ shopPos.asLong();
        double r1 = deterministicUnit(seed, 0x9E3779B97F4A7C15L);
        double r2 = deterministicUnit(seed, 0xBF58476D1CE4E5B9L);

        if (standBlock.getX() == directFront.getX() && standBlock.getZ() == directFront.getZ()) {
            double dist = 1.40D + r1 * 0.45D;
            double lateral = (r2 - 0.5D) * 0.40D;
            return new Vec3(
                    shopPos.getX() + 0.5D + fx * dist + px * lateral,
                    standBlock.getY(),
                    shopPos.getZ() + 0.5D + fz * dist + pz * lateral);
        }

        BlockPos twoBlocksFront = directFront.relative(facing);
        if (standBlock.getX() == twoBlocksFront.getX() && standBlock.getZ() == twoBlocksFront.getZ()) {
            double dist = 2.05D + r1 * 0.40D;
            double lateral = (r2 - 0.5D) * 0.40D;
            return new Vec3(
                    shopPos.getX() + 0.5D + fx * dist + px * lateral,
                    standBlock.getY(),
                    shopPos.getZ() + 0.5D + fz * dist + pz * lateral);
        }

        double jx = (r1 - 0.5D) * 0.30D;
        double jz = (r2 - 0.5D) * 0.30D;
        return new Vec3(standBlock.getX() + 0.5D + jx, standBlock.getY(), standBlock.getZ() + 0.5D + jz);
    }

    private static double deterministicUnit(long seed, long salt) {
        long z = seed ^ salt;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z ^= (z >>> 31);
        return ((z >>> 11) & 0x1FFFFFFFFFFFFFL) / (double) (1L << 53);
    }

    private static boolean isWalkable(Level level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.isInWorldBounds(pos.above()) || !level.isInWorldBounds(pos.below())) {
            return false;
        }
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        BlockState floor = level.getBlockState(pos.below());

        return feet.isPathfindable(PathComputationType.LAND)
                && head.isPathfindable(PathComputationType.LAND)
                && !floor.isAir()
                && floor.getFluidState().isEmpty();
    }

    public static boolean isInFrontOfShop(Level level, BlockPos shopPos, Vec3 entityPos) {
        if (!level.isLoaded(shopPos)) {
            return false;
        }
        Direction facing = getShopFacing(level, shopPos);
        double dx = entityPos.x - (shopPos.getX() + 0.5D);
        double dz = entityPos.z - (shopPos.getZ() + 0.5D);

        if (entityPos.y >= shopPos.getY() + 0.30D && (dx * dx + dz * dz) < 0.85D) {
            return false;
        }

        double dot = dx * facing.getStepX() + dz * facing.getStepZ();
        if (dot < 0.20D || dot > 3.5D) {
            return false;
        }

        double horizDist = Math.sqrt(dx * dx + dz * dz);
        return horizDist > 0.001D && (dot / horizDist) >= 0.15D;
    }

    @Override
    public boolean canContinueToUse() {
        if (entity.isRaging() || entity.isScared() || entity.isInvisible()) {
            return false;
        }
        BlockPos target = entity.getTargetShop();
        if (target == null || !entity.level().isLoaded(target) || pathfindTimer >= maxPathfindTicks) {
            return false;
        }
        if (isElevatedOnShop(target)) {
            return true;
        }
        Vec3 standVec = cachedStandVec != null ? cachedStandVec : getTargetStandingVec(entity.level(), target, entity);
        return entity.distanceToSqr(standVec) > (stopDistance * stopDistance);
    }

    @Override
    public void start() {
        this.pathfindTimer = 0;
        this.repathCooldown = REPATH_INTERVAL_TICKS;
        this.cachedStandVec = getTargetStandingVec(entity.level(), entity.getTargetShop(), entity);
        double dist = Math.sqrt(entity.distanceToSqr(this.cachedStandVec));
        this.maxPathfindTicks = Math.clamp((int) (dist * 25.0) + BASE_PATHFIND_TICKS,
                BASE_PATHFIND_TICKS, MAX_PATHFIND_CAP_TICKS);
        entity.getNavigation().moveTo(this.cachedStandVec.x, this.cachedStandVec.y, this.cachedStandVec.z,
                speedModifier);
    }

    @Override
    public void tick() {
        pathfindTimer++;
        if (repathCooldown > 0) {
            repathCooldown--;
        }

        BlockPos pos = entity.getTargetShop();
        if (pos == null || !entity.level().isLoaded(pos)) {
            return;
        }

        Vec3 standVec = cachedStandVec != null ? cachedStandVec : getTargetStandingVec(entity.level(), pos, entity);
        double distSq = entity.distanceToSqr(standVec);

        if (isElevatedOnShop(pos)) {
            entity.getMoveControl().setWantedPosition(standVec.x, standVec.y, standVec.z, speedModifier);
            entity.getLookControl().setLookAt(standVec.x, standVec.y + 0.5D, standVec.z, 20.0F, 20.0F);
            return;
        }

        boolean onFloor = entity.getY() < pos.getY() + 0.30D;
        if (distSq <= 6.25D && onFloor && isInFrontOfShop(entity.level(), pos, entity.position())) {
            entity.getLookControl().setLookAt(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    10.0F, (float) entity.getMaxHeadXRot());
        }

        if (repathCooldown <= 0 && entity.getNavigation().isDone() && distSq > (stopDistance * stopDistance)) {
            entity.getNavigation().moveTo(standVec.x, standVec.y, standVec.z, speedModifier);
            repathCooldown = REPATH_INTERVAL_TICKS;
        }
    }

    @Override
    public void stop() {
        entity.getNavigation().stop();
        this.cachedStandVec = null;

        if (pathfindTimer >= maxPathfindTicks && entity.getTargetShop() != null) {
            entity.addVisitedShop(entity.getTargetShop());
            entity.setTargetShop(null);
        }
    }
}
