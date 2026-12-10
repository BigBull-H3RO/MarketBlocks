package de.bigbull.marketblocks.feature.singleoffer.menu;

import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.log.TransactionLogEntry;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.platform.inventory.CommonSlotItemHandler;
import de.bigbull.marketblocks.platform.inventory.ICommonItemHandler;
import de.bigbull.marketblocks.util.MenuTransferHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Container menu for single-offer shops across all tabs.
 */
public class SingleOfferShopMenu extends AbstractSingleOfferShopMenu implements ShopMenu {
    private final SingleOfferShopBlockEntity blockEntity;
    private final Player player;

    private final ICommonItemHandler paymentHandler;
    private final ICommonItemHandler offerHandler;
    private final ICommonItemHandler inputHandler;
    private final ICommonItemHandler outputHandler;

    private final ContainerData flags;
    private final ContainerData tabData = new SimpleContainerData(1);
    private final ContainerData economyData;

    private List<TransactionLogEntry> transactionLogEntries = List.of();
    private boolean transactionLogLoaded = false;

    private static final int PAYMENT_SLOTS = 2;
    private static final int OFFER_SLOTS = 1;
    private static final int INPUT_SLOTS = 12;
    private static final int OUTPUT_SLOTS = 12;
    private static final int TOTAL_SLOTS = PAYMENT_SLOTS + OFFER_SLOTS + INPUT_SLOTS + OUTPUT_SLOTS;
    private static final int OFFER_SLOT_INDEX = PAYMENT_SLOTS;

    private static SingleOfferShopBlockEntity createClientFallbackBlockEntity() {
        return new SingleOfferShopBlockEntity(BlockPos.ZERO,
                RegistriesInit.TRADE_STAND_BLOCK.get().defaultBlockState());
    }

    public SingleOfferShopMenu(int containerId, Inventory inv, SingleOfferShopBlockEntity be) {
        super(RegistriesInit.SINGLE_OFFER_SHOP_MENU.get(), containerId);
        this.blockEntity = be;
        this.player = inv.player;
        this.paymentHandler = be.getPaymentHandler();
        this.offerHandler = be.getOfferHandler();
        this.inputHandler = be.getInputHandler();
        this.outputHandler = be.getOutputHandler();
        this.flags = be.createMenuFlags(player);
        this.economyData = be.createEconomyViewData(player);

        addDataSlots(this.flags);
        addDataSlots(this.tabData);
        addDataSlots(this.economyData);
        initSlots(inv);
    }

    public SingleOfferShopMenu(int containerId, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(containerId, inv, getBlockEntity(inv, buf));
        if (buf.isReadable()) {
            String syncedShopId = buf.readUtf();
            if (this.blockEntity != null && syncedShopId != null && !syncedShopId.isEmpty()) {
                this.blockEntity.setShopId(syncedShopId);
            }
        }
        if (buf.isReadable()) {
            this.flags.set(0, buf.readVarInt());
        }
    }

    private static SingleOfferShopBlockEntity getBlockEntity(Inventory inv, RegistryFriendlyByteBuf buf) {
        SingleOfferShopBlockEntity be = readBlockEntity(inv, buf);
        return be != null ? be : createClientFallbackBlockEntity();
    }

    @Override
    protected void addCustomSlots(Inventory playerInventory) {
        addSlot(new GatedSlot(paymentHandler, 0, 36, 52, ShopTab.OFFERS));
        addSlot(new GatedSlot(paymentHandler, 1, 62, 52, ShopTab.OFFERS));

        addSlot(new OfferSlot(offerHandler, 0, 120, 52));

        int index = 0;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 4; col++) {
                addSlot(new OwnerGatedSlot(inputHandler, index++, 8 + col * 18, 18 + row * 18, ShopTab.INVENTORY));
            }
        }

        index = 0;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 4; col++) {
                addSlot(new OutputGatedSlot(outputHandler, index++, 98 + col * 18, 18 + row * 18, ShopTab.INVENTORY));
            }
        }
    }

    @Override
    protected void addPlayerInventory(Inventory playerInventory, int startY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new PlayerSlot(playerInventory, col + row * 9 + 9, 8 + col * 18, startY + row * 18, Slot.Section.INVENTORY));
            }
        }

        int hotbarY = startY + 58;
        for (int col = 0; col < 9; col++) {
            addSlot(new PlayerSlot(playerInventory, col, 8 + col * 18, hotbarY, Slot.Section.HOTBAR));
        }
    }

    private int calculateMaxFitInPlayerInventory(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        int perTradeCount = stack.getCount();
        if (perTradeCount <= 0) {
            return 0;
        }
        int totalCapacity = calculatePlayerTransferCapacity(stack);
        return totalCapacity / perTradeCount;
    }

    private int calculatePlayerTransferCapacity(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        int totalSpace = 0;
        for (int i = TOTAL_SLOTS; i < this.slots.size(); i++) {
            Slot slot = this.slots.get(i);
            int slotLimit = Math.min(slot.getMaxStackSize(stack), stack.getMaxStackSize());
            if (slotLimit <= 0) {
                continue;
            }
            if (!slot.hasItem()) {
                totalSpace += slotLimit;
                continue;
            }
            ItemStack invStack = slot.getItem();
            if (!invStack.isEmpty() && ItemStack.isSameItemSameComponents(invStack, stack)) {
                int freeSpace = slotLimit - invStack.getCount();
                if (freeSpace > 0) {
                    totalSpace += freeSpace;
                }
            }
        }
        return totalSpace;
    }

    public ShopTab getActiveTab() {
        return ShopTab.fromId(tabData.get(0));
    }

    public boolean isTab(ShopTab tab) {
        return getActiveTab() == tab;
    }

    @Override
    public void broadcastChanges() {
        if (!canUseTab(getActiveTab())) {
            setActiveTabServer(ShopTab.OFFERS);
        }
        super.broadcastChanges();
    }

    /** Sets the active tab on the server side and broadcasts changes. */
    public void setActiveTabServer(ShopTab tab) {
        tabData.set(0, sanitizeRequestedTab(tab).ordinal());
        broadcastChanges();
    }

    /** Sets the active tab on the client side without notifying the server. */
    public void setActiveTabClient(ShopTab tab) {
        tabData.set(0, sanitizeRequestedTab(tab).ordinal());
    }

    public boolean canUseTab(ShopTab tab) {
        return tab != null && sanitizeRequestedTab(tab) == tab;
    }

    private ShopTab sanitizeRequestedTab(ShopTab tab) {
        if (tab == null) {
            return ShopTab.OFFERS;
        }
        return switch (tab) {
            case OFFERS -> ShopTab.OFFERS;
            case INVENTORY -> canUseInventoryTab() ? ShopTab.INVENTORY : ShopTab.OFFERS;
            case SETTINGS -> canUseSettingsTab() ? ShopTab.SETTINGS : ShopTab.OFFERS;
            case LOG -> canUseLogTab() ? ShopTab.LOG : ShopTab.OFFERS;
        };
    }

    private boolean canUseInventoryTab() {
        return isOwner() && !blockEntity.isAdminShopEnabled();
    }

    private boolean canUseSettingsTab() {
        return isOwner() || (isOperator() && isGlobalAdminModeEnabled());
    }

    private boolean canUseLogTab() {
        return isOwner();
    }

    public List<TransactionLogEntry> getTransactionLogEntries() {
        return transactionLogEntries;
    }

    public boolean isTransactionLogLoaded() {
        return transactionLogLoaded;
    }

    public String getShopId() {
        return blockEntity != null ? blockEntity.getShopId() : "";
    }

    public void setTransactionLogEntries(List<TransactionLogEntry> entries) {
        this.transactionLogEntries = entries == null ? List.of() : List.copyOf(entries);
        this.transactionLogLoaded = true;
    }

    @Override
    public boolean canPlayerBuy() {
        if (!player.level().isClientSide()) {
            return blockEntity.canPlayerBuy(player);
        }
        return hasFlag(SingleOfferShopBlockEntity.CAN_BUY_FLAG);
    }

    @Override
    public boolean isClosed() {
        if (!player.level().isClientSide()) {
            return blockEntity.getGeneralSettings().isClosed();
        }
        return hasFlag(SingleOfferShopBlockEntity.CLOSED_FLAG);
    }

    @Override
    public boolean canManageOffer() {
        if (blockEntity != null && !blockEntity.isAdminShopEnabled() && blockEntity.getOwnerId() == null) {
            return true;
        }
        return hasFlag(SingleOfferShopBlockEntity.CAN_MANAGE_OFFER_FLAG) || isOwner();
    }

    public void fillPaymentSlots(ItemStack... required) {
        if (!canPlayerBuy()) {
            return;
        }
        clearPaymentSlots();
        for (int i = 0; i < PAYMENT_SLOTS && i < required.length; i++) {
            ItemStack req = required[i];
            if (req.isEmpty()) {
                continue;
            }
            transferRequiredItems(req, i);
        }
    }

    private void clearPaymentSlots() {
        for (int i = 0; i < PAYMENT_SLOTS; i++) {
            Slot s = this.slots.get(i);
            ItemStack stack = s.getItem();
            if (!stack.isEmpty() && this.moveItemStackTo(stack, TOTAL_SLOTS, this.slots.size(), true)) {
                s.set(stack);
                s.setChanged();
            }
        }
    }

    private void transferRequiredItems(ItemStack required, int slotIndex) {
        if (required == null || required.isEmpty())
            return;

        Slot targetSlot = this.slots.get(slotIndex);
        ItemStack cur = targetSlot.getItem();
        int maxTargetStack = Math.min(required.getMaxStackSize(), targetSlot.getMaxStackSize());

        if (!cur.isEmpty() && cur.getCount() >= maxTargetStack) {
            return;
        }

        for (int i = TOTAL_SLOTS; i < this.slots.size(); i++) {
            Slot sourceSlot = this.slots.get(i);
            ItemStack invStack = sourceSlot.getItem();

            if (!invStack.isEmpty() && ItemStack.isSameItemSameComponents(invStack, required)) {
                if (cur.isEmpty() || ItemStack.isSameItemSameComponents(invStack, cur)) {
                    int space = maxTargetStack - cur.getCount();
                    if (space <= 0)
                        break;

                    int move = Math.min(space, invStack.getCount());
                    if (move > 0) {
                        ItemStack newStack = invStack.copy();
                        newStack.setCount(cur.getCount() + move);
                        invStack.shrink(move);
                        sourceSlot.set(invStack);
                        targetSlot.set(newStack);
                        cur = newStack;

                        if (cur.getCount() >= maxTargetStack) {
                            break;
                        }
                    }
                }
            }
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (isTab(ShopTab.SETTINGS) || isTab(ShopTab.LOG))
            return ItemStack.EMPTY;
        if (isTab(ShopTab.INVENTORY) && blockEntity.isAdminShopEnabled())
            return ItemStack.EMPTY;
        if (index < 0 || index >= this.slots.size())
            return ItemStack.EMPTY;

        if (index == OFFER_SLOT_INDEX && isTab(ShopTab.OFFERS)) {
            Slot slot = this.slots.get(index);

            if (!blockEntity.hasOffer()) {
                if (!canManageOffer()) {
                    return ItemStack.EMPTY;
                }
                ItemStack stack = slot.getItem();
                if (stack.isEmpty()) {
                    return ItemStack.EMPTY;
                }

                ItemStack ret = stack.copy();
                if (!this.moveItemStackTo(stack, TOTAL_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
                if (stack.isEmpty()) {
                    slot.setByPlayer(ItemStack.EMPTY);
                } else {
                    slot.setChanged();
                }
                blockEntity.updateOfferSlot();
                return ret;
            }

            if (!canPlayerBuy() || !checkStockAndOutputSpace(player)) {
                return ItemStack.EMPTY;
            }

            ItemStack offerResult = blockEntity.getOfferResult();
            if (offerResult.isEmpty())
                return ItemStack.EMPTY;

            int maxPlayerFit = calculateMaxFitInPlayerInventory(offerResult);
            if (maxPlayerFit <= 0)
                return ItemStack.EMPTY;

            int bought = blockEntity.processBulkPurchase(maxPlayerFit, player, true);

            if (bought > 0) {
                ItemStack totalBoughtCopy = MenuTransferHelper.handlePurchaseTransfer(player, offerResult, bought,
                        chunk -> this.moveItemStackTo(chunk, TOTAL_SLOTS, this.slots.size(), true));
                blockEntity.updateOfferSlot();
                return totalBoughtCopy;
            } else {
                return ItemStack.EMPTY;
            }
        }

        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack ret = stack.copy();

        if (index < TOTAL_SLOTS) {
            if (!this.moveItemStackTo(stack, TOTAL_SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (isTab(ShopTab.OFFERS)) {
                if (!blockEntity.hasOffer()) {
                    if (!canManageOffer()) {
                        return ItemStack.EMPTY;
                    }
                    this.moveItemStackTo(stack, 0, PAYMENT_SLOTS, false);
                    if (!stack.isEmpty()) {
                        Slot offerSlot = this.slots.get(OFFER_SLOT_INDEX);
                        if (offerSlot.getItem().isEmpty()) {
                            this.moveItemStackTo(stack, OFFER_SLOT_INDEX, OFFER_SLOT_INDEX + 1, false);
                        }
                    }
                    if (!stack.isEmpty()) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    if (!canPlayerBuy()) {
                        return ItemStack.EMPTY;
                    }
                    if (!this.moveItemStackTo(stack, 0, PAYMENT_SLOTS, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            } else if (isTab(ShopTab.INVENTORY) && isOwner()) {
                int start = PAYMENT_SLOTS + OFFER_SLOTS;
                int end = start + INPUT_SLOTS;
                if (!this.moveItemStackTo(stack, start, end, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (stack.getCount() == ret.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);
        return ret;
    }

    private boolean checkStockAndOutputSpace(Player player) {
        if (blockEntity.isAdminShopEnabled()) {
            blockEntity.runEconomyUpkeepIfServer();
            if (blockEntity.getEconomyManager().getRemainingPurchases(player.getUUID()) <= 0
                    || (player.level().isClientSide() && isAdminLimitBlocked())) {
                if (!player.level().isClientSide()) {
                    boolean dailyEmpty = blockEntity.getEconomyManager().getRemainingDaily(player.getUUID()) == 0;
                    player.sendSystemMessage(Component.translatable(dailyEmpty
                            ? "message.marketblocks.marketplace.daily_limit_reached"
                            : "gui.marketblocks.out_of_stock"));
                }
                return false;
            }
            return true;
        }
        if (!blockEntity.hasResultItemInInput(false)) {
            if (!player.level().isClientSide()) {
                player.sendSystemMessage(Component.translatable("gui.marketblocks.out_of_stock"));
            }
            return false;
        }
        if (blockEntity.isOutputSpaceMissing()) {
            if (!player.level().isClientSide()) {
                player.sendSystemMessage(Component.translatable("gui.marketblocks.output_full"));
            }
            return false;
        }
        return true;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player player) {
        // Convert rapid double-clicks on the active offer slot into regular purchases
        if (slotId == OFFER_SLOT_INDEX && blockEntity.hasOffer() && type == ContainerInput.PICKUP_ALL) {
            type = ContainerInput.PICKUP;
            button = 0;
        }
        boolean trackBuyerContext = !player.level().isClientSide()
                && slotId == OFFER_SLOT_INDEX
                && (type == ContainerInput.PICKUP || type == ContainerInput.SWAP)
                && blockEntity.hasOffer();
        if (trackBuyerContext) {
            blockEntity.beginPurchaseContext(player);
        }

        try {
            if (!player.level().isClientSide()
                    && slotId == OFFER_SLOT_INDEX
                    && (type == ContainerInput.PICKUP || type == ContainerInput.SWAP)
                    && blockEntity.hasOffer()) {
                if (!canPlayerBuy()) {
                    return;
                }
                if ((blockEntity.getOfferHandler().getStackInSlot(0).isEmpty() || isAdminLimitBlocked())
                        && !checkStockAndOutputSpace(player)) {
                    return;
                }
            }

            // Block PICKUP_ALL on payment/template slots so double-clicking does not clear an offer setup
            if (type == ContainerInput.PICKUP_ALL && (slotId >= 0 && slotId <= OFFER_SLOT_INDEX)) {
                return;
            }
            super.clicked(slotId, button, type, player);
        } finally {
            if (trackBuyerContext) {
                blockEntity.clearPurchaseContext();
            }
        }
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        if (slot instanceof OfferSlot || slot instanceof GatedSlot) {
            return false;
        }
        if (slot == null || !slot.isActive()) {
            return false;
        }
        return super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public SingleOfferShopBlockEntity getBlockEntity() {
        return blockEntity;
    }

    @Override
    public int getFlags() {
        return flags.get(0);
    }

    private static int readInt32(ContainerData data, int lowIdx, int highIdx) {
        return (data.get(lowIdx) & 0xFFFF) | ((data.get(highIdx) & 0xFFFF) << 16);
    }

    private int getEconomyFlags() {
        return economyData.get(7);
    }

    private boolean isEconomyDataSynced() {
        return (getEconomyFlags() & SingleOfferShopBlockEntity.ECONOMY_FLAG_SYNCED) != 0;
    }

    public int getRemainingDaily() {
        if (!blockEntity.isAdminShopEnabled() || !blockEntity.hasOffer()
                || blockEntity.getOfferLimit().isUnlimited()
                || blockEntity.getOfferLimit().dailyLimit().isEmpty()) {
            return -1;
        }
        if (!player.level().isClientSide()) {
            blockEntity.runEconomyUpkeepIfServer();
            return blockEntity.getEconomyManager().getRemainingDaily(player.getUUID());
        }
        if (!isEconomyDataSynced()) {
            return blockEntity.getOfferLimit().dailyLimit().get();
        }
        return readInt32(economyData, 0, 1);
    }

    public int getRemainingStock() {
        if (!blockEntity.isAdminShopEnabled() || !blockEntity.hasOffer()
                || blockEntity.getOfferLimit().isUnlimited()
                || blockEntity.getOfferLimit().stockLimit().isEmpty()) {
            return -1;
        }
        if (!player.level().isClientSide()) {
            blockEntity.runEconomyUpkeepIfServer();
            return blockEntity.getEconomyManager().getRemainingStock();
        }
        if (!isEconomyDataSynced()) {
            return blockEntity.getEconomyManager().getRemainingStock();
        }
        return readInt32(economyData, 2, 3);
    }

    public int getRestockSeconds() {
        if (!blockEntity.isAdminShopEnabled() || !blockEntity.hasOffer()
                || blockEntity.getOfferLimit().isUnlimited()
                || blockEntity.getOfferLimit().stockLimit().isEmpty()
                || blockEntity.getOfferLimit().restockSeconds().isEmpty()) {
            return -1;
        }
        if (!player.level().isClientSide()) {
            blockEntity.runEconomyUpkeepIfServer();
            return blockEntity.getEconomyManager().getSecondsUntilRestock(player.level().getGameTime());
        }
        if (!isEconomyDataSynced()) {
            return -1;
        }
        return readInt32(economyData, 4, 5);
    }

    public double getEffectivePriceMultiplier() {
        if (!blockEntity.isAdminShopEnabled() || !blockEntity.hasOffer()) {
            return 1.0d;
        }
        if (!player.level().isClientSide()) {
            blockEntity.runEconomyUpkeepIfServer();
            return blockEntity.getEconomyManager().getEffectivePriceMultiplier();
        }
        if (!isEconomyDataSynced()) {
            return blockEntity.getEconomyManager().getEffectivePriceMultiplier();
        }
        int percent = economyData.get(6);
        return percent > 0 ? (percent / 100.0d) : 1.0d;
    }

    public boolean isAdminLimitBlocked() {
        if (!blockEntity.isAdminShopEnabled() || !blockEntity.hasOffer()) {
            return false;
        }
        if (!player.level().isClientSide()) {
            blockEntity.runEconomyUpkeepIfServer();
            return blockEntity.getEconomyManager().getRemainingPurchases(player.getUUID()) <= 0;
        }
        if (!isEconomyDataSynced()) {
            return !blockEntity.hasAdminVirtualStock();
        }
        return (getEconomyFlags() & SingleOfferShopBlockEntity.ECONOMY_FLAG_BLOCKED) != 0;
    }

    public boolean isDailyLimitReached() {
        if (getRemainingDaily() == 0) {
            return true;
        }
        return player.level().isClientSide() && isEconomyDataSynced()
                && (getEconomyFlags() & SingleOfferShopBlockEntity.ECONOMY_FLAG_DAILY_EMPTY) != 0;
    }

    public boolean isStockLimitReached() {
        if (getRemainingStock() == 0) {
            return true;
        }
        return player.level().isClientSide() && isEconomyDataSynced()
                && (getEconomyFlags() & SingleOfferShopBlockEntity.ECONOMY_FLAG_STOCK_EMPTY) != 0;
    }

    public boolean hasRestockTimer() {
        if (getRestockSeconds() >= 0) {
            return true;
        }
        return player.level().isClientSide() && isEconomyDataSynced()
                && (getEconomyFlags() & SingleOfferShopBlockEntity.ECONOMY_FLAG_HAS_RESTOCK) != 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity.stillValid(player);
    }

    private abstract class BaseSlot extends CommonSlotItemHandler {
        private final ShopTab tab;

        BaseSlot(ICommonItemHandler handler, int slot, int x, int y, ShopTab tab) {
            super(handler, slot, x, y);
            this.tab = tab;
        }

        @Override
        public boolean isActive() {
            return isTab(tab);
        }
    }

    private class GatedSlot extends BaseSlot {
        GatedSlot(ICommonItemHandler handler, int slot, int x, int y, ShopTab tab) {
            super(handler, slot, x, y, tab);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (!blockEntity.hasOffer()) {
                return canManageOffer();
            }
            return canPlayerBuy();
        }

        @Override
        public boolean mayPickup(Player player) {
            if (!blockEntity.hasOffer()) {
                return canManageOffer();
            }
            return true;
        }
    }

    private class OwnerGatedSlot extends BaseSlot {
        OwnerGatedSlot(ICommonItemHandler handler, int slot, int x, int y, ShopTab tab) {
            super(handler, slot, x, y, tab);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isOwner();
        }

        @Override
        public boolean mayPickup(Player player) {
            return isOwner();
        }
    }

    private class OfferSlot extends BaseSlot {
        OfferSlot(ICommonItemHandler handler, int slot, int x, int y) {
            super(handler, slot, x, y, ShopTab.OFFERS);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (blockEntity.hasOffer())
                return false;
            return canManageOffer();
        }

        @Override
        public boolean mayPickup(Player player) {
            if (!blockEntity.hasOffer()) {
                return canManageOffer();
            }

            if (!canPlayerBuy() || isAdminLimitBlocked() || !checkStockAndOutputSpace(player)) {
                return false;
            }
            return blockEntity.isOfferAvailable();
        }

        @Override
        public ItemStack remove(int amount) {
            if (!blockEntity.hasOffer()) {
                return canManageOffer() ? super.remove(amount) : ItemStack.EMPTY;
            }
            if (!canPlayerBuy() || isAdminLimitBlocked()) {
                return ItemStack.EMPTY;
            }
            return blockEntity.isOfferAvailable() ? super.remove(amount) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack getItem() {
            if (blockEntity.hasOffer() && (!canPlayerBuy() || isAdminLimitBlocked())) {
                return ItemStack.EMPTY;
            }
            return super.getItem();
        }

        @Override
        public boolean hasItem() {
            return !getItem().isEmpty();
        }

        @Override
        public void set(ItemStack stack) {
            if (blockEntity.hasOffer())
                return;
            super.set(stack);
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            super.onTake(player, stack);
            blockEntity.updateOfferSlot();
        }

    }

    private class OutputGatedSlot extends BaseSlot {
        OutputGatedSlot(ICommonItemHandler handler, int slot, int x, int y, ShopTab tab) {
            super(handler, slot, x, y, tab);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return isOwner();
        }
    }

    private class PlayerSlot extends Slot {
        PlayerSlot(Inventory inv, int index, int x, int y, Slot.Section section) {
            super(inv, index, x, y, section);
        }

        @Override
        public boolean isActive() {
            return !isTab(ShopTab.SETTINGS) && !isTab(ShopTab.LOG);
        }
    }
}
