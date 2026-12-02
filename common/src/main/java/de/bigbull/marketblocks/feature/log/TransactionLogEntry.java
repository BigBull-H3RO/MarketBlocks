package de.bigbull.marketblocks.feature.log;

import de.bigbull.marketblocks.Constants;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Single recorded purchase entry in a shop's transaction log.
 */
public record TransactionLogEntry(
        long epochSecond,
        UUID buyerUuid,
        String buyerName,
        List<ItemStack> paidStacks,
        List<ItemStack> boughtStacks,
        int aggregationCount,
        PurchaseKind purchaseKind
) {
    private static final String NBT_TIME = "Time";
    private static final String NBT_BUYER_UUID = "BuyerUuid";
    private static final String NBT_BUYER_NAME = "BuyerName";
    private static final String NBT_PAID_STACKS = "PaidStacks";
    private static final String NBT_BOUGHT_STACKS = "BoughtStacks";
    private static final String NBT_AGGREGATION_COUNT = "AggregationCount";
    private static final String NBT_PURCHASE_KIND = "PurchaseKind";
    private static final String NBT_REAL_COUNT = "RealCount";

    private static final int MAX_NAME_LENGTH = 64;
    private static final int MAX_STACKS_PER_SIDE = 12;
    private static final long MERGE_WINDOW_SECONDS = 20L;

    public TransactionLogEntry {
        epochSecond = Math.max(0L, epochSecond);
        buyerUuid = buyerUuid == null ? Util.NIL_UUID : buyerUuid;
        buyerName = sanitizeName(buyerName);
        paidStacks = sanitizeStacks(paidStacks);
        boughtStacks = sanitizeStacks(boughtStacks);
        aggregationCount = Math.max(1, aggregationCount);
        purchaseKind = purchaseKind == null ? PurchaseKind.SINGLE : purchaseKind;
    }

    public static TransactionLogEntry now(UUID buyerUuid, String buyerName, List<ItemStack> paidStacks, List<ItemStack> boughtStacks, int aggregationCount, PurchaseKind purchaseKind) {
        return new TransactionLogEntry(Instant.now().getEpochSecond(), buyerUuid, buyerName, paidStacks, boughtStacks, aggregationCount, purchaseKind);
    }

    public boolean canMergeWith(TransactionLogEntry other) {
        if (!this.buyerUuid.equals(other.buyerUuid)) {
            return false;
        }
        if (this.purchaseKind != other.purchaseKind) {
            return false;
        }
        if (Math.abs(this.epochSecond - other.epochSecond) > MERGE_WINDOW_SECONDS) {
            return false;
        }
        return stacksMatchExact(this.paidStacks, other.paidStacks)
                && stacksMatchExact(this.boughtStacks, other.boughtStacks);
    }

    public TransactionLogEntry mergeWith(TransactionLogEntry newer) {
        return new TransactionLogEntry(
                newer.epochSecond,
                this.buyerUuid,
                newer.buyerName,
                this.paidStacks,
                this.boughtStacks,
                safeAdd(this.aggregationCount, newer.aggregationCount),
                this.purchaseKind
        );
    }

    private static boolean stacksMatchExact(List<ItemStack> list1, List<ItemStack> list2) {
        if (list1.size() != list2.size()) {
            return false;
        }
        for (int i = 0; i < list1.size(); i++) {
            if (!ItemStack.matches(list1.get(i), list2.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static int safeAdd(int a, int b) {
        long sum = (long) Math.max(1, a) + Math.max(1, b);
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    public CompoundTag toTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong(NBT_TIME, epochSecond);
        tag.putUUID(NBT_BUYER_UUID, buyerUuid);
        tag.putString(NBT_BUYER_NAME, buyerName);
        tag.put(NBT_PAID_STACKS, toStackListTag(paidStacks, registries));
        tag.put(NBT_BOUGHT_STACKS, toStackListTag(boughtStacks, registries));
        tag.putInt(NBT_AGGREGATION_COUNT, aggregationCount);
        tag.putString(NBT_PURCHASE_KIND, purchaseKind.serializedName());
        return tag;
    }

    public static TransactionLogEntry fromTag(CompoundTag tag, HolderLookup.Provider registries) {
        long time = Math.max(0L, tag.getLong(NBT_TIME));
        UUID uuid = tag.hasUUID(NBT_BUYER_UUID) ? tag.getUUID(NBT_BUYER_UUID) : Util.NIL_UUID;
        String name = tag.getString(NBT_BUYER_NAME);
        List<ItemStack> paid = fromStackListTag(tag.getList(NBT_PAID_STACKS, Tag.TAG_COMPOUND), registries);
        List<ItemStack> bought = fromStackListTag(tag.getList(NBT_BOUGHT_STACKS, Tag.TAG_COMPOUND), registries);
        int count = tag.contains(NBT_AGGREGATION_COUNT, Tag.TAG_INT) ? tag.getInt(NBT_AGGREGATION_COUNT) : 1;
        PurchaseKind kind = PurchaseKind.fromSerializedName(tag.getString(NBT_PURCHASE_KIND));
        return new TransactionLogEntry(time, uuid, name, paid, bought, count, kind);
    }

    public enum PurchaseKind {
        SINGLE("single"),
        SHIFT("shift");

        private final String serializedName;

        PurchaseKind(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return serializedName;
        }

        public static PurchaseKind fromSerializedName(String raw) {
            if (raw == null) {
                return SINGLE;
            }
            for (PurchaseKind value : values()) {
                if (value.serializedName.equalsIgnoreCase(raw)) {
                    return value;
                }
            }
            return SINGLE;
        }
    }

    private static String sanitizeName(String name) {
        String normalized = name == null ? "" : name.trim();
        return normalized.length() > MAX_NAME_LENGTH ? normalized.substring(0, MAX_NAME_LENGTH) : normalized;
    }

    private static ListTag toStackListTag(List<ItemStack> stacks, HolderLookup.Provider registries) {
        ListTag listTag = new ListTag();
        for (ItemStack stack : stacks) {
            int realCount = stack.getCount();
            try {
                // Save as count 1 so vanilla ItemStack codec never rejects stacks exceeding maxStackSize.
                Tag rawTag = stack.copyWithCount(1).save(registries);
                if (rawTag instanceof CompoundTag compound) {
                    compound.putInt(NBT_REAL_COUNT, realCount);
                    listTag.add(compound);
                }
            } catch (Exception e) {
                Constants.LOG.error("Failed to serialize transaction log stack: {}", stack, e);
            }
        }
        return listTag;
    }

    private static List<ItemStack> fromStackListTag(ListTag listTag, HolderLookup.Provider registries) {
        if (listTag == null || listTag.isEmpty()) {
            return List.of();
        }
        List<ItemStack> loaded = new ArrayList<>(Math.min(listTag.size(), MAX_STACKS_PER_SIDE));
        for (int i = 0; i < listTag.size() && loaded.size() < MAX_STACKS_PER_SIDE; i++) {
            CompoundTag compound = listTag.getCompound(i);
            try {
                if (!compound.contains(NBT_REAL_COUNT, Tag.TAG_INT)) {
                    continue;
                }
                ItemStack stack = ItemStack.parseOptional(registries, compound);
                if (!stack.isEmpty()) {
                    stack.setCount(compound.getInt(NBT_REAL_COUNT));
                    if (stack.getCount() > 0) {
                        loaded.add(stack);
                    }
                }
            } catch (Exception e) {
                Constants.LOG.error("Failed to deserialize transaction log stack", e);
            }
        }
        return loaded.isEmpty() ? List.of() : List.copyOf(loaded);
    }

    private static List<ItemStack> sanitizeStacks(List<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) {
            return List.of();
        }
        List<ItemStack> sanitized = new ArrayList<>(Math.min(stacks.size(), MAX_STACKS_PER_SIDE));
        for (ItemStack stack : stacks) {
            if (sanitized.size() >= MAX_STACKS_PER_SIDE) {
                break;
            }
            if (stack != null && !stack.isEmpty() && stack.getCount() > 0) {
                ItemStack copy = stack.copy();
                if (copy.getCount() > 99) {
                    copy.setCount(99);
                }
                sanitized.add(copy);
            }
        }
        return sanitized.isEmpty() ? List.of() : List.copyOf(sanitized);
    }
}
