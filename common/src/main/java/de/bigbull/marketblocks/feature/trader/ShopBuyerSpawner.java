package de.bigbull.marketblocks.feature.trader;

import de.bigbull.marketblocks.core.config.TraderConfig;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.singleoffer.settings.ShopCategory;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Handles spawning of Trader NPCs around shop clusters.
 */
public class ShopBuyerSpawner {

    private static final int SHOP_PREFILTER_RADIUS = 128;
    private static final int SHOP_PREFILTER_RADIUS_SQ = SHOP_PREFILTER_RADIUS * SHOP_PREFILTER_RADIUS;

    private static final int CLUSTER_RADIUS = 48;
    private static final int CLUSTER_RADIUS_SQ = CLUSTER_RADIUS * CLUSTER_RADIUS;

    private static final int PLAYER_PROXIMITY_RADIUS = 64;
    private static final int PLAYER_PROXIMITY_RADIUS_SQ = PLAYER_PROXIMITY_RADIUS * PLAYER_PROXIMITY_RADIUS;

    private static final int CLUSTER_DENSITY_PADDING = 40;

    private static final int MIN_GLOBAL_CAP = 12;
    private static final int GLOBAL_CAP_PER_PLAYER = 6;

    private static final int MIN_PLAYER_SPAWN_DISTANCE = 24;
    private static final int MIN_PLAYER_SPAWN_DISTANCE_SQ = MIN_PLAYER_SPAWN_DISTANCE * MIN_PLAYER_SPAWN_DISTANCE;

    private static final double MIN_SPAWN_RADIUS = 20.0;
    private static final double MAX_SPAWN_RADIUS = 36.0;

    private static final double MIN_CARAVAN_OFFSET = 3.0;
    private static final double MAX_CARAVAN_OFFSET = 6.0;

    private static final double BASE_SPAWN_CHANCE = 5.0;
    private static final double CHANCE_PER_STOCKED_SHOP = 1.5;
    private static final double CHANCE_PER_CATEGORY_DIVERSITY = 1.0;
    private static final double MAX_SPAWN_CHANCE = 40.0;

    private static final int SPAWN_INTERVAL_TICKS = 1200;
    private static final int CARAVAN_MIN_SHOPS = 10;
    private static final int CARAVAN_CHANCE_PERCENT = 20;

    public static void clearAll() {
        // Stateless spawner; kept for lifecycle hooks
    }

    private static int getLocalCap(int stockedShops) {
        if (stockedShops <= 0) return 0;
        if (stockedShops >= 15) return 5;
        if (stockedShops >= 10) return 4;
        if (stockedShops >= 6) return 3;
        if (stockedShops >= 3) return 2;
        return 1;
    }

    public static void tick(ServerLevel level) {
        if (!TraderConfig.SPAWN_ENABLED.get() || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (level.getGameTime() % SPAWN_INTERVAL_TICKS != 0) {
            return;
        }
        if (!level.getGameRules().get(GameRules.SPAWN_MOBS)
                || !level.getGameRules().get(GameRules.SPAWN_WANDERING_TRADERS)) {
            return;
        }
        if (TraderConfig.PREFER_DAYTIME_SPAWN.get() && level.getDefaultClockTime() % 24000 >= 12000) {
            return;
        }

        List<ServerPlayer> players = new ArrayList<>(level.players());
        if (players.isEmpty()) {
            return;
        }

        List<ShopBuyerEntity> activeTraders = new ArrayList<>(level.getEntities(
                RegistriesInit.SHOP_BUYER.get(),
                trader -> trader.isAlive() && !trader.isRemoved()));
        int globalCount = activeTraders.size();
        int globalCap = Math.max(MIN_GLOBAL_CAP, players.size() * GLOBAL_CAP_PER_PLAYER);
        if (globalCount >= globalCap) {
            return;
        }

        ShopDirectorySavedData data = ShopDirectorySavedData.get(level);
        boolean allowAdminShops = TraderConfig.ALLOW_ADMIN_SHOPS.get();

        List<ShopDirectorySavedData.ShopEntry> nearbyShops = new ArrayList<>();
        for (ShopDirectorySavedData.ShopEntry shop : data.getShops()) {
            if (!shop.pos().dimension().equals(level.dimension()) || shop.isClosed()) {
                continue;
            }
            if (!allowAdminShops && shop.isAdminShop()) {
                continue;
            }
            if (isAnyPlayerWithin(players, shop.pos().pos(), SHOP_PREFILTER_RADIUS_SQ)) {
                nearbyShops.add(shop);
            }
        }
        if (nearbyShops.isEmpty()) {
            return;
        }

        List<Cluster> clusters = buildClusters(nearbyShops);
        Collections.shuffle(clusters, new Random(level.getRandom().nextLong()));

        for (Cluster cluster : clusters) {
            if (globalCount >= globalCap) {
                break;
            }
            if (cluster.stockedShops <= 0) {
                continue;
            }

            List<BlockPos> activeAnchors = new ArrayList<>();
            for (ShopDirectorySavedData.ShopEntry shop : cluster.shops) {
                BlockPos pos = shop.pos().pos();
                if (isAnyPlayerWithin(players, pos, PLAYER_PROXIMITY_RADIUS_SQ)) {
                    activeAnchors.add(pos);
                }
            }
            if (activeAnchors.isEmpty()) {
                continue;
            }

            AABB densityBox = cluster.getDensityBox();
            int localTraders = 0;
            for (ShopBuyerEntity trader : activeTraders) {
                if (densityBox.contains(trader.position())) {
                    localTraders++;
                }
            }

            int localCap = getLocalCap(cluster.stockedShops);
            if (localTraders >= localCap) {
                continue;
            }

            double chance = BASE_SPAWN_CHANCE;
            if (cluster.stockedShops > 1) {
                chance += (cluster.stockedShops - 1) * CHANCE_PER_STOCKED_SHOP;
            }
            if (cluster.categories.size() > 1) {
                chance += (cluster.categories.size() - 1) * CHANCE_PER_CATEGORY_DIVERSITY;
            }
            chance = Math.min(chance, MAX_SPAWN_CHANCE);

            RandomSource random = level.getRandom();
            if (random.nextDouble() * 100.0 < chance) {
                BlockPos anchor = activeAnchors.get(random.nextInt(activeAnchors.size()));
                BlockPos spawnPos = findSafeSpawnPos(level, anchor, players, random);
                if (spawnPos != null) {
                    ShopBuyerEntity first = spawnTrader(level, spawnPos);
                    if (first != null) {
                        activeTraders.add(first);
                        localTraders++;
                        globalCount++;

                        if (cluster.stockedShops >= CARAVAN_MIN_SHOPS && localTraders < localCap
                                && globalCount < globalCap && random.nextInt(100) < CARAVAN_CHANCE_PERCENT) {
                            BlockPos secondPos = findCaravanSpawnPos(level, spawnPos, players, random);
                            if (secondPos != null) {
                                ShopBuyerEntity second = spawnTrader(level, secondPos);
                                if (second != null) {
                                    activeTraders.add(second);
                                    globalCount++;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isAnyPlayerWithin(List<ServerPlayer> players, BlockPos pos, int radiusSq) {
        for (ServerPlayer player : players) {
            if (player.blockPosition().distSqr(pos) <= radiusSq) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable ShopBuyerEntity spawnTrader(ServerLevel level, BlockPos spawnPos) {
        ShopBuyerEntity entity = RegistriesInit.SHOP_BUYER.get().create(level, EntitySpawnReason.NATURAL);
        if (entity != null) {
            entity.snapTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                    level.getRandom().nextFloat() * 360.0F, 0.0F);
            entity.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), EntitySpawnReason.NATURAL, null);
            level.addFreshEntity(entity);
        }
        return entity;
    }

    @Nullable
    private static BlockPos findSafeSpawnPos(ServerLevel level, BlockPos anchor, List<ServerPlayer> players,
            RandomSource random) {
        for (int i = 0; i < 25; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = MIN_SPAWN_RADIUS + random.nextDouble() * (MAX_SPAWN_RADIUS - MIN_SPAWN_RADIUS);
            int dx = (int) Math.round(Math.cos(angle) * distance);
            int dz = (int) Math.round(Math.sin(angle) * distance);

            BlockPos surfacePos = findSafeSurfaceAt(level, anchor.offset(dx, 0, dz), players);
            if (surfacePos != null) {
                return surfacePos;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos findCaravanSpawnPos(ServerLevel level, BlockPos leadPos, List<ServerPlayer> players,
            RandomSource random) {
        for (int i = 0; i < 12; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = MIN_CARAVAN_OFFSET + random.nextDouble() * (MAX_CARAVAN_OFFSET - MIN_CARAVAN_OFFSET);
            int dx = (int) Math.round(Math.cos(angle) * distance);
            int dz = (int) Math.round(Math.sin(angle) * distance);
            if (dx == 0 && dz == 0) {
                continue;
            }

            BlockPos surfacePos = findSafeSurfaceAt(level, leadPos.offset(dx, 0, dz), players);
            if (surfacePos != null) {
                return surfacePos;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos findSafeSurfaceAt(ServerLevel level, BlockPos candidate, List<ServerPlayer> players) {
        // Avoid synchronous chunk loading/generation and spawning into non-ticking chunks
        if (!level.isPositionEntityTicking(candidate)) {
            return null;
        }

        BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, candidate);

        for (ServerPlayer player : players) {
            if (player.blockPosition().distSqr(surfacePos) < MIN_PLAYER_SPAWN_DISTANCE_SQ) {
                return null;
            }
        }

        BlockPos floorPos = surfacePos.below();
        BlockPos headPos = surfacePos.above();
        if (!level.isInWorldBounds(floorPos) || !level.isInWorldBounds(headPos)) {
            return null;
        }

        BlockState floor = level.getBlockState(floorPos);
        BlockState feet = level.getBlockState(surfacePos);
        BlockState head = level.getBlockState(headPos);

        if (floor.isFaceSturdy(level, floorPos, Direction.UP)
                && !floor.is(BlockTags.LEAVES)
                && !floor.is(Blocks.MAGMA_BLOCK)
                && level.getFluidState(floorPos).isEmpty()
                && feet.getCollisionShape(level, surfacePos).isEmpty()
                && head.getCollisionShape(level, headPos).isEmpty()
                && level.getFluidState(surfacePos).isEmpty()
                && level.getFluidState(headPos).isEmpty()) {
            return surfacePos;
        }
        return null;
    }

    private static List<Cluster> buildClusters(List<ShopDirectorySavedData.ShopEntry> eligibleShops) {
        List<Cluster> clusters = new ArrayList<>();
        if (eligibleShops.isEmpty()) {
            return clusters;
        }

        boolean[] visited = new boolean[eligibleShops.size()];
        for (int i = 0; i < eligibleShops.size(); i++) {
            if (visited[i]) {
                continue;
            }

            Cluster cluster = new Cluster();
            List<Integer> queue = new ArrayList<>();
            queue.add(i);
            visited[i] = true;

            int head = 0;
            while (head < queue.size()) {
                int currIdx = queue.get(head++);
                ShopDirectorySavedData.ShopEntry current = eligibleShops.get(currIdx);
                cluster.add(current);
                BlockPos currentPos = current.pos().pos();

                for (int j = 0; j < eligibleShops.size(); j++) {
                    if (!visited[j]) {
                        BlockPos otherPos = eligibleShops.get(j).pos().pos();
                        if (currentPos.distSqr(otherPos) <= CLUSTER_RADIUS_SQ) {
                            visited[j] = true;
                            queue.add(j);
                        }
                    }
                }
            }
            clusters.add(cluster);
        }
        return clusters;
    }

    private static class Cluster {
        final List<ShopDirectorySavedData.ShopEntry> shops = new ArrayList<>();
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int stockedShops = 0;
        final Set<ShopCategory> categories = new HashSet<>();

        void add(ShopDirectorySavedData.ShopEntry shop) {
            shops.add(shop);
            BlockPos p = shop.pos().pos();
            if (p.getX() < minX) minX = p.getX();
            if (p.getY() < minY) minY = p.getY();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();

            if (!shop.isOutOfStock() && !shop.isOutputFull() && shop.result() != null && !shop.result().isEmpty()) {
                stockedShops++;
            }
            if (shop.shopCategory() != null && shop.shopCategory() != ShopCategory.GENERAL) {
                categories.add(shop.shopCategory());
            }
        }

        AABB getDensityBox() {
            return new AABB(
                    minX - CLUSTER_DENSITY_PADDING,
                    minY - CLUSTER_DENSITY_PADDING,
                    minZ - CLUSTER_DENSITY_PADDING,
                    maxX + 1.0 + CLUSTER_DENSITY_PADDING,
                    maxY + 1.0 + CLUSTER_DENSITY_PADDING,
                    maxZ + 1.0 + CLUSTER_DENSITY_PADDING);
        }
    }
}
