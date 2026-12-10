package de.bigbull.marketblocks.platform.inventory;

import net.minecraft.world.item.ItemStack;

public class CommonItemHandlerHelper {

    public static ItemStack insertItem(ICommonItemHandler dest, ItemStack stack, boolean simulate) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (dest == null) {
            return stack.copy();
        }

        ItemStack current = stack.copy();
        int slots = dest.getSlots();

        // Merge into partially filled matching stacks before claiming empty slots.
        for (int i = 0; i < slots; i++) {
            if (!dest.getStackInSlot(i).isEmpty()) {
                current = dest.insertItem(i, current, simulate);
                if (current.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }
        }

        for (int i = 0; i < slots; i++) {
            if (dest.getStackInSlot(i).isEmpty()) {
                current = dest.insertItem(i, current, simulate);
                if (current.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }
        }

        return current;
    }
}
