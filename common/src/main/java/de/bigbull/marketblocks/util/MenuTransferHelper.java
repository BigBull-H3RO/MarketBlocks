package de.bigbull.marketblocks.util;

import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/**
 * Transfers bulk-purchased item stacks into the player inventory or onto the ground.
 */
public class MenuTransferHelper {

    public static ItemStack handlePurchaseTransfer(Player player, ItemStack resultStack, int purchaseCount,
            Consumer<ItemStack> moveItemStackTo) {
        if (player == null || resultStack == null || resultStack.isEmpty() || purchaseCount <= 0
                || moveItemStackTo == null) {
            return ItemStack.EMPTY;
        }

        long remaining = (long) resultStack.getCount() * purchaseCount;
        if (remaining <= 0L) {
            return ItemStack.EMPTY;
        }

        int maxStack = Math.max(1, resultStack.getMaxStackSize());
        ItemStack totalBoughtCopy = resultStack.copy();
        totalBoughtCopy.setCount(Math.min(maxStack, (int) Math.min(Integer.MAX_VALUE, remaining)));

        while (remaining > 0L) {
            int chunkSize = (int) Math.min(remaining, maxStack);
            ItemStack chunk = resultStack.copy();
            chunk.setCount(chunkSize);

            moveItemStackTo.accept(chunk);
            if (!chunk.isEmpty() && !player.level().isClientSide()) {
                player.drop(chunk, false, Prediction.SERVER_ONLY);
            }
            remaining -= chunkSize;
        }

        return totalBoughtCopy;
    }
}
