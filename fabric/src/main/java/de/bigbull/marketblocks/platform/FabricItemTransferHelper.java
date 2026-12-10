package de.bigbull.marketblocks.platform;

import de.bigbull.marketblocks.platform.inventory.ICommonItemHandler;
import de.bigbull.marketblocks.platform.services.IItemTransferHelper;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class FabricItemTransferHelper implements IItemTransferHelper {

    @Nullable
    @Override
    public ICommonItemHandler getNeighborItemHandler(Level level, BlockPos pos, Direction side) {
        if (level == null || !level.isLoaded(pos)) {
            return null;
        }
        Container container = null;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock chestBlock) {
            container = ChestBlock.getContainer(chestBlock, state, level, pos, true);
        } else {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container c) {
                container = c;
            }
        }

        if (container != null) {
            return wrapContainer(container, side);
        }

        Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, side);
        return storage != null ? wrapStorage(storage) : null;
    }

    private static ICommonItemHandler wrapContainer(Container container, @Nullable Direction side) {
        WorldlyContainer worldly = (container instanceof WorldlyContainer w && side != null) ? w : null;
        return new ICommonItemHandler() {
            @Override
            public int getSlots() {
                return container.getContainerSize();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                if (slot < 0 || slot >= container.getContainerSize()) {
                    return ItemStack.EMPTY;
                }
                return container.getItem(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack == null || stack.isEmpty() || slot < 0 || slot >= container.getContainerSize()) {
                    return stack == null ? ItemStack.EMPTY : stack;
                }
                if (!isItemValid(slot, stack)) {
                    return stack;
                }

                ItemStack existing = container.getItem(slot);
                int limit = Math.min(container.getMaxStackSize(), stack.getMaxStackSize());
                if (limit <= 0) {
                    return stack;
                }

                if (existing.isEmpty()) {
                    int toInsert = Math.min(stack.getCount(), limit);
                    if (!simulate) {
                        container.setItem(slot, stack.copyWithCount(toInsert));
                        container.setChanged();
                    }
                    return stack.getCount() > toInsert ? stack.copyWithCount(stack.getCount() - toInsert)
                            : ItemStack.EMPTY;
                }

                if (!ItemStack.isSameItemSameComponents(existing, stack)) {
                    return stack;
                }

                int space = limit - existing.getCount();
                if (space <= 0) {
                    return stack;
                }

                int toInsert = Math.min(stack.getCount(), space);
                if (!simulate) {
                    ItemStack updated = existing.copy();
                    updated.grow(toInsert);
                    container.setItem(slot, updated);
                    container.setChanged();
                }
                return stack.getCount() > toInsert ? stack.copyWithCount(stack.getCount() - toInsert) : ItemStack.EMPTY;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (amount <= 0 || slot < 0 || slot >= container.getContainerSize()) {
                    return ItemStack.EMPTY;
                }
                ItemStack existing = container.getItem(slot);
                if (existing.isEmpty()) {
                    return ItemStack.EMPTY;
                }
                if (worldly != null && (!isSlotOnFace(worldly, slot, side)
                        || !worldly.canTakeItemThroughFace(slot, existing, side))) {
                    return ItemStack.EMPTY;
                }

                int toExtract = Math.min(amount, existing.getCount());
                ItemStack extracted = existing.copyWithCount(toExtract);
                if (!simulate) {
                    ItemStack remaining = existing.copy();
                    remaining.shrink(toExtract);
                    container.setItem(slot, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
                    container.setChanged();
                }
                return extracted;
            }

            @Override
            public int getSlotLimit(int slot) {
                return container.getMaxStackSize();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (slot < 0 || slot >= container.getContainerSize() || stack == null || stack.isEmpty()) {
                    return false;
                }
                if (!container.canPlaceItem(slot, stack)) {
                    return false;
                }
                if (worldly != null) {
                    return isSlotOnFace(worldly, slot, side) && worldly.canPlaceItemThroughFace(slot, stack, side);
                }
                return true;
            }

            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                if (slot < 0 || slot >= container.getContainerSize()) {
                    return;
                }
                container.setItem(slot, stack == null ? ItemStack.EMPTY : stack);
                container.setChanged();
            }
        };
    }

    private static boolean isSlotOnFace(WorldlyContainer worldly, int slot, Direction side) {
        for (int allowed : worldly.getSlotsForFace(side)) {
            if (allowed == slot) {
                return true;
            }
        }
        return false;
    }

    private static ICommonItemHandler wrapStorage(Storage<ItemVariant> storage) {
        return new ICommonItemHandler() {
            private List<StorageView<ItemVariant>> snapshotViews() {
                List<StorageView<ItemVariant>> views = new ArrayList<>();
                for (StorageView<ItemVariant> view : storage) {
                    views.add(view);
                }
                return views;
            }

            @Override
            public int getSlots() {
                return snapshotViews().size();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                List<StorageView<ItemVariant>> views = snapshotViews();
                if (slot < 0 || slot >= views.size()) {
                    return ItemStack.EMPTY;
                }
                StorageView<ItemVariant> view = views.get(slot);
                if (view.isResourceBlank() || view.getAmount() <= 0) {
                    return ItemStack.EMPTY;
                }
                return view.getResource().toStack((int) Math.min(view.getAmount(), Integer.MAX_VALUE));
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack == null || stack.isEmpty() || !storage.supportsInsertion()) {
                    return stack == null ? ItemStack.EMPTY : stack;
                }
                try (Transaction tx = openTransaction()) {
                    long inserted = storage.insert(ItemVariant.of(stack), stack.getCount(), tx);
                    if (!simulate && inserted > 0) {
                        tx.commit();
                    }
                    int remainder = stack.getCount() - (int) inserted;
                    return remainder > 0 ? stack.copyWithCount(remainder) : ItemStack.EMPTY;
                }
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (amount <= 0 || !storage.supportsExtraction()) {
                    return ItemStack.EMPTY;
                }
                List<StorageView<ItemVariant>> views = snapshotViews();
                if (slot < 0 || slot >= views.size()) {
                    return ItemStack.EMPTY;
                }
                StorageView<ItemVariant> view = views.get(slot);
                if (view.isResourceBlank() || view.getAmount() <= 0) {
                    return ItemStack.EMPTY;
                }
                ItemVariant resource = view.getResource();
                try (Transaction tx = openTransaction()) {
                    long extracted = view.extract(resource, amount, tx);
                    if (extracted <= 0) {
                        return ItemStack.EMPTY;
                    }
                    if (!simulate) {
                        tx.commit();
                    }
                    return resource.toStack((int) Math.min(extracted, Integer.MAX_VALUE));
                }
            }

            @Override
            public int getSlotLimit(int slot) {
                List<StorageView<ItemVariant>> views = snapshotViews();
                if (slot < 0 || slot >= views.size()) {
                    return 64;
                }
                return (int) Math.min(views.get(slot).getCapacity(), Integer.MAX_VALUE);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack != null && !stack.isEmpty() && storage.supportsInsertion();
            }

            @Override
            public void setStackInSlot(int slot, ItemStack stack) {
                // Fabric Storage API does not support arbitrary direct slot writes.
            }
        };
    }

    private static Transaction openTransaction() {
        TransactionContext current = Transaction.isOpen() ? Transaction.getCurrentUnsafe() : null;
        return current != null ? current.openNested() : Transaction.openOuter();
    }
}
