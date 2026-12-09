package de.bigbull.marketblocks.feature.singleoffer.entity;

import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.feature.singleoffer.SideMode;
import de.bigbull.marketblocks.feature.singleoffer.block.BaseShopBlock;
import de.bigbull.marketblocks.platform.Services;
import de.bigbull.marketblocks.platform.inventory.ICommonItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * Handles redstone signal output and neighbor capability invalidation for a shop.
 */
public class ShopRedstoneManager {
    private static final Direction[] DIRECTIONS = Direction.values();
    private final SingleOfferShopBlockEntity shop;

    public ShopRedstoneManager(SingleOfferShopBlockEntity shop) {
        this.shop = shop;
    }

    public boolean isPoweredByRedstone() {
        return shop.getLevel() != null && shop.getLevel().hasNeighborSignal(shop.getBlockPos());
    }

    public void triggerRedstonePulse() {
        Level level = shop.getLevel();
        if (level == null || level.isClientSide() || !shop.isEmitRedstone()) {
            return;
        }
        BlockState state = level.getBlockState(shop.getBlockPos());
        if (state.getBlock() instanceof BaseShopBlock block) {
            level.setBlock(shop.getBlockPos(), state.setValue(BaseShopBlock.POWERED, true), 3);
            level.updateNeighborsAt(shop.getBlockPos(), block);
            level.scheduleTick(shop.getBlockPos(), block, 20);
        }
    }

    public int getAnalogSignal(Direction readSide) {
        SideMode mode = shop.getMode(readSide);
        if (mode == SideMode.OUTPUT) {
            return calculateComparatorSignal(shop.getOutputHandler());
        }
        if (mode == SideMode.INPUT) {
            return calculateComparatorSignal(shop.getInputHandler());
        }
        return 0;
    }

    private int calculateComparatorSignal(ICommonItemHandler handler) {
        if (handler == null) {
            return 0;
        }
        int totalSlots = handler.getSlots();
        if (totalSlots == 0) {
            return 0;
        }

        float fullness = 0.0F;
        boolean hasItem = false;
        for (int i = 0; i < totalSlots; i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                fullness += (float) stack.getCount()
                        / (float) Math.min(handler.getSlotLimit(i), stack.getMaxStackSize());
                hasItem = true;
            }
        }
        fullness /= (float) totalSlots;
        return Mth.floor(fullness * 14.0F) + (hasItem ? 1 : 0);
    }

    public void invalidateAdjacentCapabilities() {
        if (shop.getLevel() == null || !SingleOfferConfig.ENABLE_CHEST_EXTENSION.get()) {
            return;
        }
        for (Direction dir : DIRECTIONS) {
            invalidateNeighbor(dir);
        }
    }

    public void invalidateActiveIoNeighbors() {
        if (shop.getLevel() == null || !SingleOfferConfig.ENABLE_CHEST_EXTENSION.get()) {
            return;
        }
        for (Direction dir : DIRECTIONS) {
            SideMode mode = shop.getMode(dir);
            if (mode == SideMode.INPUT || mode == SideMode.OUTPUT) {
                invalidateNeighbor(dir);
            }
        }
    }

    public void invalidateCapabilitiesAndNeighbor(Direction dir) {
        Level level = shop.getLevel();
        if (level != null) {
            Services.PLATFORM.invalidateCapabilities(level, shop.getBlockPos());
            invalidateNeighbor(dir);
        }
    }

    private void invalidateNeighbor(Direction dir) {
        Level level = shop.getLevel();
        if (level == null) {
            return;
        }
        BlockPos neighbour = shop.getBlockPos().relative(dir);
        if (!level.isLoaded(neighbour)) {
            return;
        }
        Services.PLATFORM.invalidateCapabilities(level, neighbour);
        BlockState state = level.getBlockState(neighbour);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            Direction connectedDir = ChestBlock.getConnectedDirection(state);
            BlockPos otherPos = neighbour.relative(connectedDir);
            if (level.isLoaded(otherPos)) {
                Services.PLATFORM.invalidateCapabilities(level, otherPos);
            }
        }
    }
}
