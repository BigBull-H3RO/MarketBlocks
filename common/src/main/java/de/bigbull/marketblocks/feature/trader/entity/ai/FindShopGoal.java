package de.bigbull.marketblocks.feature.trader.entity.ai;

import de.bigbull.marketblocks.core.config.TraderConfig;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class FindShopGoal extends Goal {
    private static final int WINDOW_SHOPPING_CHANCE = 35;

    private final ShopBuyerEntity entity;
    private final int searchRadius;

    public FindShopGoal(ShopBuyerEntity entity, int searchRadius) {
        this.entity = entity;
        this.searchRadius = searchRadius;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (entity.isRaging() || entity.isScared() || entity.isInvisible()) {
            return false;
        }
        if (entity.getShopsToVisit() <= 0 || entity.getTargetShop() != null) {
            return false;
        }
        if (entity.level() instanceof ServerLevel sl && !entity.canSearchForShop(sl.getGameTime())) {
            return false;
        }
        if (entity.getRandom().nextInt(reducedTickDelay(20)) != 0) {
            return false;
        }
        return findValidShop();
    }

    private boolean findValidShop() {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }

        ShopDirectorySavedData data = ShopDirectorySavedData.get(serverLevel);
        boolean allowAdminShops = TraderConfig.ALLOW_ADMIN_SHOPS.get();

        record ShopCandidate(ShopDirectorySavedData.ShopEntry entry, boolean hasOffer) {
        }

        List<ShopCandidate> candidates = new ArrayList<>();
        for (ShopDirectorySavedData.ShopEntry shop : data.getShops()) {
            if (!allowAdminShops && shop.isAdminShop()) {
                continue;
            }
            GlobalPos globalPos = shop.pos();
            if (!globalPos.dimension().equals(serverLevel.dimension())) {
                continue;
            }
            BlockPos pos = globalPos.pos();
            if (!pos.closerToCenterThan(entity.position(), searchRadius) || entity.hasVisited(pos)) {
                continue;
            }

            if (serverLevel.isLoaded(pos)) {
                BlockEntity be = serverLevel.getBlockEntity(pos);
                if (be instanceof SingleOfferShopBlockEntity shopBlock) {
                    if (!shopBlock.getGeneralSettings().isClosed()
                            && (allowAdminShops || !shopBlock.isAdminShopEnabled())) {
                        candidates.add(new ShopCandidate(shop, shopBlock.hasOffer()));
                    }
                }
            } else if (!shop.isClosed()) {
                candidates.add(new ShopCandidate(shop, true));
            }
        }

        if (candidates.isEmpty() && entity.getVisitedShopCount() > 0) {
            entity.onShoppingTourExhausted();
            return false;
        }

        List<ShopDirectorySavedData.ShopEntry> preferredDeals = new ArrayList<>();
        List<ShopDirectorySavedData.ShopEntry> regularDeals = new ArrayList<>();
        List<ShopDirectorySavedData.ShopEntry> windowCandidates = new ArrayList<>();

        for (ShopCandidate candidate : candidates) {
            ShopDirectorySavedData.ShopEntry shop = candidate.entry();
            if (!candidate.hasOffer() || shop.isOutOfStock() || shop.isOutputFull()) {
                windowCandidates.add(shop);
                continue;
            }

            ShopBuyerEntity.OfferEvaluation eval = entity.evaluateOffer(
                    serverLevel, shop.shopCategory(), shop.result(), shop.payment1(), shop.payment2());
            if (eval.affordable()) {
                if (eval.categoryInterested()) {
                    preferredDeals.add(shop);
                } else {
                    regularDeals.add(shop);
                }
            } else {
                windowCandidates.add(shop);
            }
        }

        if (!preferredDeals.isEmpty()) {
            pickRandomTarget(preferredDeals);
            return true;
        }
        if (!regularDeals.isEmpty()) {
            pickRandomTarget(regularDeals);
            return true;
        }
        if (!windowCandidates.isEmpty()) {
            if (entity.getRandom().nextInt(100) < WINDOW_SHOPPING_CHANCE) {
                pickRandomTarget(windowCandidates);
                return true;
            }
            entity.delayNextShopSearch(serverLevel.getGameTime(), 200);
        }

        return false;
    }

    private void pickRandomTarget(List<ShopDirectorySavedData.ShopEntry> pool) {
        ShopDirectorySavedData.ShopEntry chosen = pool.get(entity.getRandom().nextInt(pool.size()));
        entity.setTargetShop(chosen.pos().pos());
    }
}
