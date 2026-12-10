package de.bigbull.marketblocks.platform.inventory;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

public class CommonItemStackHandler implements ICommonItemHandler {
    protected final NonNullList<ItemStack> stacks;
    private int suppressedNotifications;

    public CommonItemStackHandler(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public void runSilently(Runnable action) {
        suppressedNotifications++;
        try {
            action.run();
        } finally {
            suppressedNotifications--;
        }
    }

    public void notifyContentsChanged(int slot) {
        if (suppressedNotifications == 0) {
            onContentsChanged(slot);
        }
    }

    @Override
    public int getSlots() {
        return stacks.size();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        validateSlotIndex(slot);
        return stacks.get(slot);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        validateSlotIndex(slot);
        stacks.set(slot, stack == null ? ItemStack.EMPTY : stack);
        notifyContentsChanged(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        validateSlotIndex(slot);
        if (!isItemValid(slot, stack)) {
            return stack;
        }

        ItemStack existing = stacks.get(slot);
        int limit = getStackLimit(slot, stack);
        if (limit <= 0) {
            return stack;
        }

        if (existing.isEmpty()) {
            int toInsert = Math.min(stack.getCount(), limit);
            if (!simulate) {
                stacks.set(slot, stack.copyWithCount(toInsert));
                notifyContentsChanged(slot);
            }
            return stack.getCount() > toInsert ? stack.copyWithCount(stack.getCount() - toInsert) : ItemStack.EMPTY;
        }

        if (!ItemStack.isSameItemSameComponents(existing, stack)) {
            return stack;
        }

        int available = limit - existing.getCount();
        if (available <= 0) {
            return stack;
        }

        int toInsert = Math.min(stack.getCount(), available);
        if (!simulate) {
            existing.grow(toInsert);
            notifyContentsChanged(slot);
        }

        return stack.getCount() > toInsert ? stack.copyWithCount(stack.getCount() - toInsert) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }
        validateSlotIndex(slot);

        ItemStack existing = stacks.get(slot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }

        int toExtract = Math.min(amount, existing.getCount());
        ItemStack extracted = existing.copyWithCount(toExtract);

        if (!simulate) {
            if (existing.getCount() <= toExtract) {
                stacks.set(slot, ItemStack.EMPTY);
            } else {
                existing.shrink(toExtract);
            }
            notifyContentsChanged(slot);
        }

        return extracted;
    }

    @Override
    public int getSlotLimit(int slot) {
        validateSlotIndex(slot);
        return 64;
    }

    protected int getStackLimit(int slot, ItemStack stack) {
        return Math.min(getSlotLimit(slot), stack.getMaxStackSize());
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    protected void onContentsChanged(int slot) {
    }

    protected void validateSlotIndex(int slot) {
        if (slot < 0 || slot >= stacks.size()) {
            throw new IndexOutOfBoundsException("Slot " + slot + " not in valid range - [0," + stacks.size() + ")");
        }
    }

    public CompoundTag serializeNBT(HolderGetter.Provider registries) {
        ListTag nbtTagList = new ListTag();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (!stack.isEmpty()) {
                Tag itemTag = ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
                if (itemTag instanceof CompoundTag compoundTag) {
                    compoundTag.putInt("Slot", i);
                    nbtTagList.add(compoundTag);
                }
            }
        }
        CompoundTag nbt = new CompoundTag();
        nbt.put("Items", nbtTagList);
        nbt.putInt("Size", stacks.size());
        return nbt;
    }

    public void deserializeNBT(HolderGetter.Provider registries, CompoundTag nbt) {
        for (int i = 0; i < stacks.size(); i++) {
            stacks.set(i, ItemStack.EMPTY);
        }
        ListTag tagList = nbt.getListOrEmpty("Items");
        for (int i = 0; i < tagList.size(); i++) {
            CompoundTag itemTags = tagList.getCompoundOrEmpty(i);
            int slot = itemTags.getIntOr("Slot", -1);
            if (slot >= 0 && slot < stacks.size()) {
                ItemStack stack = ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), itemTags).result().orElse(ItemStack.EMPTY);
                stacks.set(slot, stack);
            }
        }
    }
}
