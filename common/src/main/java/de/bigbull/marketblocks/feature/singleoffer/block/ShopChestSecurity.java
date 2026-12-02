package de.bigbull.marketblocks.feature.singleoffer.block;

import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.singleoffer.SideMode;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Shared loader checks for adjacent shop-chest protection and showcase dismantling.
 */
public final class ShopChestSecurity {
    private static final Direction[] DIRECTIONS = Direction.values();

    private ShopChestSecurity() {
    }

    public static boolean canAccessChest(Level level, BlockPos chestPos, @Nullable Player player) {
        SingleOfferShopBlockEntity shop = findProtectedShop(level, chestPos);
        return shop == null || (player != null && shop.isOwner(player));
    }

    public static boolean isAdjacentToProtectedShopSide(Level level, BlockPos chestPos) {
        return findProtectedShopSingle(level, chestPos) != null;
    }

    public static @Nullable SingleOfferShopBlockEntity findProtectedShop(Level level, BlockPos chestPos) {
        if (level == null || chestPos == null || !SingleOfferConfig.ENABLE_CHEST_EXTENSION.get() || !level.isLoaded(chestPos)) {
            return null;
        }
        SingleOfferShopBlockEntity shop = findProtectedShopSingle(level, chestPos);
        if (shop != null) {
            return shop;
        }

        BlockState state = level.getBlockState(chestPos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            Direction connectedDir = ChestBlock.getConnectedDirection(state);
            BlockPos otherPos = chestPos.relative(connectedDir);
            if (level.isLoaded(otherPos)) {
                return findProtectedShopSingle(level, otherPos);
            }
        }
        return null;
    }

    private static @Nullable SingleOfferShopBlockEntity findProtectedShopSingle(Level level, BlockPos pos) {
        for (Direction dir : DIRECTIONS) {
            BlockPos neighbor = pos.relative(dir);
            if (!level.isLoaded(neighbor)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(neighbor);
            if (be instanceof SingleOfferShopBlockEntity shop) {
                SideMode mode = shop.getMode(dir.getOpposite());
                if (mode == SideMode.INPUT || mode == SideMode.OUTPUT) {
                    return shop;
                }
            }
        }
        return null;
    }

    public static InteractionResult tryDisableShowcaseWithAxe(
            Level level,
            BlockPos clickedPos,
            BlockHitResult hitResult,
            Player player,
            ItemStack held) {
        if (level == null || player == null || !player.isShiftKeyDown() || !(held.getItem() instanceof AxeItem)) {
            return InteractionResult.PASS;
        }

        BlockState clickedState = level.getBlockState(clickedPos);
        BlockPos basePos = clickedPos;
        BlockState baseState = clickedState;
        boolean isTopBlock = clickedState.is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get());
        if (isTopBlock) {
            basePos = clickedPos.below();
            baseState = level.getBlockState(basePos);
        }

        boolean isShowcaseHit = isTopBlock
                || (TradeStandBlock.hasShowcase(baseState) && TradeStandBlock.isHitOnShowcase(basePos, hitResult));
        if (isShowcaseHit && TradeStandBlock.canPlayerModifyShowcase(level, basePos, player)) {
            return TradeStandBlock.tryDisableShowcase(level, basePos, baseState, player);
        }
        return InteractionResult.PASS;
    }
}
