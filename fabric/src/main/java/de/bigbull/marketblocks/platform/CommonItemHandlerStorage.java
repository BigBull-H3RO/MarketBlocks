package de.bigbull.marketblocks.platform;

import de.bigbull.marketblocks.platform.inventory.CommonItemHandlerHelper;
import de.bigbull.marketblocks.platform.inventory.CommonItemStackHandler;
import de.bigbull.marketblocks.platform.inventory.ICommonItemHandler;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Exposes a sided common item handler as a Fabric transaction-aware item storage.
 */
public class CommonItemHandlerStorage extends SnapshotParticipant<ItemStack[]> implements Storage<ItemVariant> {
    private final ICommonItemHandler view;
    private final CommonItemStackHandler backing;
    private final boolean insertionSupported;
    private final boolean extractionSupported;

    public CommonItemHandlerStorage(
            ICommonItemHandler view,
            CommonItemStackHandler backing,
            boolean insertionSupported,
            boolean extractionSupported) {
        this.view = view;
        this.backing = backing;
        this.insertionSupported = insertionSupported;
        this.extractionSupported = extractionSupported;
    }

    @Override
    public boolean supportsInsertion() {
        return insertionSupported;
    }

    @Override
    public boolean supportsExtraction() {
        return extractionSupported;
    }

    @Override
    protected ItemStack[] createSnapshot() {
        int slots = backing.getSlots();
        ItemStack[] snapshot = new ItemStack[slots];
        for (int i = 0; i < slots; i++) {
            snapshot[i] = backing.getStackInSlot(i).copy();
        }
        return snapshot;
    }

    @Override
    protected void readSnapshot(ItemStack[] snapshot) {
        backing.runSilently(() -> {
            int slots = Math.min(snapshot.length, backing.getSlots());
            for (int i = 0; i < slots; i++) {
                backing.setStackInSlot(i, snapshot[i]);
            }
        });
    }

    @Override
    protected void onFinalCommit() {
        backing.notifyContentsChanged(0);
    }

    @Override
    public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (!insertionSupported || resource == null || resource.isBlank() || maxAmount <= 0) {
            return 0;
        }
        int requested = (int) Math.min(maxAmount, Integer.MAX_VALUE);
        ItemStack simRemainder = CommonItemHandlerHelper.insertItem(view, resource.toStack(requested), true);
        int accepted = requested - simRemainder.getCount();
        if (accepted <= 0) {
            return 0;
        }

        updateSnapshots(transaction);
        int[] inserted = {0};
        backing.runSilently(() -> {
            ItemStack actualRemainder = CommonItemHandlerHelper.insertItem(view, resource.toStack(accepted), false);
            inserted[0] = accepted - actualRemainder.getCount();
        });
        return inserted[0];
    }

    @Override
    public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
        if (!extractionSupported || resource == null || resource.isBlank() || maxAmount <= 0) {
            return 0;
        }
        int remaining = (int) Math.min(maxAmount, Integer.MAX_VALUE);
        int simulatedTotal = 0;
        int slots = view.getSlots();

        for (int i = 0; i < slots && remaining > 0; i++) {
            ItemStack inSlot = view.getStackInSlot(i);
            if (!inSlot.isEmpty() && resource.matches(inSlot)) {
                ItemStack sim = view.extractItem(i, remaining, true);
                if (!sim.isEmpty()) {
                    simulatedTotal += sim.getCount();
                    remaining -= sim.getCount();
                }
            }
        }
        if (simulatedTotal <= 0) {
            return 0;
        }

        updateSnapshots(transaction);
        int toExtract = simulatedTotal;
        int[] extractedTotal = {0};
        backing.runSilently(() -> {
            int left = toExtract;
            for (int i = 0; i < slots && left > 0; i++) {
                ItemStack inSlot = view.getStackInSlot(i);
                if (!inSlot.isEmpty() && resource.matches(inSlot)) {
                    ItemStack extracted = view.extractItem(i, left, false);
                    if (!extracted.isEmpty()) {
                        extractedTotal[0] += extracted.getCount();
                        left -= extracted.getCount();
                    }
                }
            }
        });
        return extractedTotal[0];
    }

    @Override
    public Iterator<StorageView<ItemVariant>> iterator() {
        return new Iterator<>() {
            private int index = 0;

            @Override
            public boolean hasNext() {
                return index < view.getSlots();
            }

            @Override
            public StorageView<ItemVariant> next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                return new SlotView(index++);
            }
        };
    }

    private final class SlotView implements StorageView<ItemVariant> {
        private final int slot;

        private SlotView(int slot) {
            this.slot = slot;
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            if (!extractionSupported || resource == null || resource.isBlank() || maxAmount <= 0) {
                return 0;
            }
            ItemStack inSlot = view.getStackInSlot(slot);
            if (inSlot.isEmpty() || !resource.matches(inSlot)) {
                return 0;
            }
            int requested = (int) Math.min(maxAmount, Integer.MAX_VALUE);
            ItemStack sim = view.extractItem(slot, requested, true);
            if (sim.isEmpty()) {
                return 0;
            }
            updateSnapshots(transaction);
            int[] extractedCount = {0};
            backing.runSilently(() -> {
                ItemStack extracted = view.extractItem(slot, sim.getCount(), false);
                extractedCount[0] = extracted.getCount();
            });
            return extractedCount[0];
        }

        @Override
        public boolean isResourceBlank() {
            return view.getStackInSlot(slot).isEmpty();
        }

        @Override
        public ItemVariant getResource() {
            ItemStack stack = view.getStackInSlot(slot);
            return stack.isEmpty() ? ItemVariant.blank() : ItemVariant.of(stack);
        }

        @Override
        public long getAmount() {
            return view.getStackInSlot(slot).getCount();
        }

        @Override
        public long getCapacity() {
            return view.getSlotLimit(slot);
        }
    }
}
