package de.bigbull.marketblocks.feature.marketplace.menu;

import de.bigbull.marketblocks.core.config.MarketplaceConfig;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOfferViewState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplacePage;
import de.bigbull.marketblocks.util.MenuTransferHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Container menu for the blockless marketplace.
 */
public class MarketplaceMenu extends AbstractContainerMenu {
    private static final int TEMPLATE_SLOTS = 3;
    private static final int PAYMENT_SLOT_0 = 0;
    private static final int PAYMENT_SLOT_1 = 1;
    private static final int PAYMENT_SLOTS_END_EXCLUSIVE = PAYMENT_SLOT_1 + 1;
    private static final int RESULT_SLOT = 2;
    private static final int PLAYER_INV_ROWS = 3;
    private static final int PLAYER_INV_COLS = 9;
    private static final int PLAYER_INV_START_Y = 125;
    private static final int MAX_DYNAMIC_BULK_TRADES = 64;

    private final Container tradeContainer = new SimpleContainer(TEMPLATE_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            MarketplaceMenu.this.slotsChanged(this);
        }
    };

    private boolean hasEditPermission;
    private boolean globalEditModeEnabled;
    private boolean isEditMode = false;
    private boolean updatingResultSlot = false;
    private final DataSlot selectedPage;
    private final Inventory inventory;

    private MarketplaceOffer currentTradingOffer;

    public MarketplaceMenu(int containerId, Inventory inventory, boolean canEdit, boolean editModeEnabled) {
        this(RegistriesInit.MARKETPLACE_MENU.get(), containerId, inventory, canEdit, editModeEnabled);
    }

    public MarketplaceMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBoolean(), buf.readBoolean());
    }

    private MarketplaceMenu(MenuType<?> menuType, int containerId, Inventory inventory, boolean canEdit, boolean editModeEnabled) {
        super(menuType, containerId);
        this.inventory = inventory;
        this.hasEditPermission = canEdit;
        this.globalEditModeEnabled = editModeEnabled;
        this.selectedPage = new DataSlot() {
            private int value = 0;

            @Override
            public int get() {
                return value;
            }

            @Override
            public void set(int newValue) {
                this.value = Math.max(0, newValue);
            }
        };
        addDataSlot(this.selectedPage);

        addTemplateSlots();
        addPlayerInventory(inventory);
    }

    private void addTemplateSlots() {
        addSlot(new Slot(tradeContainer, PAYMENT_SLOT_0, 136, 78, Slot.Section.INPUT));
        addSlot(new Slot(tradeContainer, PAYMENT_SLOT_1, 162, 78, Slot.Section.SECOND_INPUT));
        addSlot(new MarketplaceResultSlot(tradeContainer, RESULT_SLOT, 220, 78));
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < PLAYER_INV_ROWS; row++) {
            for (int col = 0; col < PLAYER_INV_COLS; col++) {
                addSlot(new Slot(inventory, col + row * PLAYER_INV_COLS + 9, 108 + col * 18,
                        PLAYER_INV_START_Y + row * 18, Slot.Section.INVENTORY));
            }
        }
        int hotbarY = PLAYER_INV_START_Y + 58;
        for (int col = 0; col < PLAYER_INV_COLS; col++) {
            addSlot(new Slot(inventory, col, 108 + col * 18, hotbarY, Slot.Section.HOTBAR));
        }
    }

    private int calculateMaxFitInPlayerInventory(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getCount() <= 0) {
            return 0;
        }
        int end = this.slots.size();
        int totalSpace = 0;
        int maxStackSize = stack.getMaxStackSize();

        for (int i = TEMPLATE_SLOTS; i < end; i++) {
            Slot s = this.slots.get(i);
            if (!s.hasItem()) {
                totalSpace += maxStackSize;
            } else {
                ItemStack invStack = s.getItem();
                if (ItemStack.isSameItemSameComponents(invStack, stack)) {
                    int space = maxStackSize - invStack.getCount();
                    if (space > 0) {
                        totalSpace += space;
                    }
                }
            }
        }

        return totalSpace / stack.getCount();
    }

    public void setSelectedOffer(UUID offerId) {
        if (offerId == null || !MarketplaceManager.get().isOfferOnPage(offerId, selectedPage())) {
            setCurrentTradingOffer(null);
            return;
        }
        setCurrentTradingOffer(MarketplaceManager.get().findOffer(offerId));
    }

    public void setCurrentTradingOffer(MarketplaceOffer offer) {
        this.currentTradingOffer = offer;
        clearResultIfNeeded();
        slotsChanged(tradeContainer);
    }

    public void refreshCurrentTradingOffer() {
        if (currentTradingOffer == null) {
            return;
        }
        UUID offerId = currentTradingOffer.id();
        if (inventory.player instanceof ServerPlayer) {
            if (!MarketplaceManager.get().isOfferOnPage(offerId, selectedPage())) {
                currentTradingOffer = null;
            } else {
                currentTradingOffer = MarketplaceManager.get().findOffer(offerId);
            }
        } else {
            currentTradingOffer = findOfferInClientData(offerId);
        }
        clearResultIfNeeded();
        slotsChanged(tradeContainer);
    }

    private MarketplaceOffer findOfferInClientData(UUID offerId) {
        for (MarketplacePage page : MarketplaceClientState.data().pages()) {
            for (MarketplaceOffer offer : page.offers()) {
                if (offer.id().equals(offerId)) {
                    return offer;
                }
            }
        }
        return null;
    }

    private MarketplaceOffer getLiveTradingOffer() {
        if (currentTradingOffer == null) {
            return null;
        }
        if (inventory.player instanceof ServerPlayer) {
            UUID offerId = currentTradingOffer.id();
            if (!MarketplaceManager.get().isOfferOnPage(offerId, selectedPage())) {
                currentTradingOffer = null;
                return null;
            }
            currentTradingOffer = MarketplaceManager.get().findOffer(offerId);
            return currentTradingOffer;
        }
        return currentTradingOffer;
    }

    public void setEditMode(boolean enable) {
        if (enable && !canUseEditMode()) {
            return;
        }
        if (this.isEditMode != enable) {
            if (inventory.player instanceof ServerPlayer player) {
                clearTemplate(player);
            }
            setCurrentTradingOffer(null);
            this.isEditMode = enable;
            slotsChanged(tradeContainer);
        }
    }

    public void updateEditPermissions(boolean canEdit, boolean editModeEnabled) {
        this.hasEditPermission = canEdit;
        this.globalEditModeEnabled = editModeEnabled;
        if (!canUseEditMode() && isEditMode) {
            setEditMode(false);
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput ContainerInput, Player player) {
        if (ContainerInput == ContainerInput.PICKUP_ALL && slotId >= 0 && slotId < TEMPLATE_SLOTS) {
            return;
        }
        if (!isEditMode && slotId == RESULT_SLOT) {
            // Treat rapid double-clicks and right-clicks on the result slot as full single purchases.
            if (ContainerInput == ContainerInput.PICKUP_ALL || (ContainerInput == ContainerInput.PICKUP && button == 1)) {
                ContainerInput = ContainerInput.PICKUP;
                button = 0;
            }
            // Validate purchase preconditions on the server before container movement mutates hotbar/cursor/world.
            if (player instanceof ServerPlayer serverPlayer
                    && (ContainerInput == ContainerInput.PICKUP || ContainerInput == ContainerInput.SWAP || ContainerInput == ContainerInput.THROW)) {
                MarketplaceOffer offer = getLiveTradingOffer();
                if (offer == null
                        || tradeContainer.getItem(RESULT_SLOT).isEmpty()
                        || resolvePaymentMatch(offer) == null
                        || MarketplaceManager.get().getMaximumPurchasableNow(offer.id(), serverPlayer.getUUID()) <= 0) {
                    slotsChanged(tradeContainer);
                    broadcastChanges();
                    playFailFeedback(serverPlayer);
                    return;
                }
            }
        }
        super.clicked(slotId, button, ContainerInput, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        if (slot.container == tradeContainer) {
            return false;
        }
        return super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public void slotsChanged(Container container) {
        if (isEditMode || updatingResultSlot) {
            return;
        }

        updatingResultSlot = true;
        try {
            MarketplaceOffer offer = getLiveTradingOffer();
            if (offer == null) {
                clearResultIfNeeded();
                return;
            }

            PaymentMatch paymentMatch = resolvePaymentMatch(offer);
            int maxPurchasesByLimit = getCurrentMaxPurchasable(offer);
            ItemStack currentResult = container.getItem(RESULT_SLOT);
            if (paymentMatch != null && paymentMatch.maxPurchases() > 0 && maxPurchasesByLimit > 0) {
                ItemStack expectedResult = offer.result();
                if (currentResult.isEmpty() || !ItemStack.isSameItemSameComponents(currentResult, expectedResult)
                        || currentResult.getCount() != expectedResult.getCount()) {
                    container.setItem(RESULT_SLOT, expectedResult.copy());
                }
            } else if (!currentResult.isEmpty()) {
                container.setItem(RESULT_SLOT, ItemStack.EMPTY);
            }
        } finally {
            updatingResultSlot = false;
        }
    }

    public void autoFillPayment(MarketplaceOffer offer) {
        if (offer == null || isEditMode) {
            return;
        }

        clearPaymentSlots();

        List<ItemStack> effectivePayments = offer.effectivePayments();
        if (!effectivePayments.isEmpty()) {
            transferRequiredItems(effectivePayments.getFirst(), PAYMENT_SLOT_0);
        }
        if (effectivePayments.size() > 1) {
            transferRequiredItems(effectivePayments.get(1), PAYMENT_SLOT_1);
        }
        slotsChanged(tradeContainer);
        broadcastChanges();
    }

    private void clearPaymentSlots() {
        for (int i = PAYMENT_SLOT_0; i < PAYMENT_SLOTS_END_EXCLUSIVE; i++) {
            Slot s = this.slots.get(i);
            ItemStack stack = s.getItem();
            if (!stack.isEmpty() && this.moveItemStackTo(stack, TEMPLATE_SLOTS, this.slots.size(), true)) {
                s.set(stack);
                s.setChanged();
            }
        }
        clearResultIfNeeded();
    }

    private void transferRequiredItems(ItemStack required, int slotIndex) {
        if (required == null || required.isEmpty()) {
            return;
        }

        Slot targetSlot = this.slots.get(slotIndex);
        ItemStack cur = targetSlot.getItem();
        int maxTargetStack = Math.min(required.getMaxStackSize(), targetSlot.getMaxStackSize());

        if (!cur.isEmpty() && cur.getCount() >= maxTargetStack) {
            return;
        }

        for (int i = TEMPLATE_SLOTS; i < this.slots.size(); i++) {
            Slot sourceSlot = this.slots.get(i);
            ItemStack invStack = sourceSlot.getItem();

            if (!invStack.isEmpty() && ItemStack.isSameItemSameComponents(invStack, required)) {
                if (cur.isEmpty() || ItemStack.isSameItemSameComponents(invStack, cur)) {
                    int space = maxTargetStack - cur.getCount();
                    if (space <= 0) {
                        break;
                    }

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

    private PaymentMatch resolvePaymentMatch(MarketplaceOffer offer) {
        if (offer == null) {
            return null;
        }

        List<ItemStack> requiredPayments = new ArrayList<>(2);
        for (ItemStack payment : offer.effectivePayments()) {
            if (!payment.isEmpty()) {
                requiredPayments.add(payment);
            }
        }

        ItemStack slot0 = tradeContainer.getItem(PAYMENT_SLOT_0);
        ItemStack slot1 = tradeContainer.getItem(PAYMENT_SLOT_1);

        if (requiredPayments.isEmpty()) {
            return new PaymentMatch(ItemStack.EMPTY, ItemStack.EMPTY, Integer.MAX_VALUE);
        }

        if (requiredPayments.size() == 1) {
            ItemStack required = requiredPayments.getFirst();
            PaymentMatch slot0Match = buildSingleSlotMatch(slot0, required, PAYMENT_SLOT_0);
            PaymentMatch slot1Match = buildSingleSlotMatch(slot1, required, PAYMENT_SLOT_1);
            return selectBetterMatch(slot0Match, slot1Match);
        }

        PaymentMatch directMatch = buildTwoSlotMatch(slot0, slot1, requiredPayments.get(0), requiredPayments.get(1));
        PaymentMatch swappedMatch = buildTwoSlotMatch(slot0, slot1, requiredPayments.get(1), requiredPayments.get(0));
        return selectBetterMatch(directMatch, swappedMatch);
    }

    private PaymentMatch buildSingleSlotMatch(ItemStack slotStack, ItemStack required, int slotIndex) {
        if (required.isEmpty() || slotStack.isEmpty() || !ItemStack.isSameItemSameComponents(slotStack, required)
                || slotStack.getCount() < required.getCount()) {
            return null;
        }
        return slotIndex == PAYMENT_SLOT_0
                ? new PaymentMatch(required, ItemStack.EMPTY, slotStack.getCount() / required.getCount())
                : new PaymentMatch(ItemStack.EMPTY, required, slotStack.getCount() / required.getCount());
    }

    private PaymentMatch buildTwoSlotMatch(ItemStack slot0, ItemStack slot1, ItemStack requiredForSlot0, ItemStack requiredForSlot1) {
        if (requiredForSlot0.isEmpty() || requiredForSlot1.isEmpty()) {
            return null;
        }
        if (slot0.isEmpty() || slot1.isEmpty()) {
            return null;
        }
        if (!ItemStack.isSameItemSameComponents(slot0, requiredForSlot0) || slot0.getCount() < requiredForSlot0.getCount()) {
            return null;
        }
        if (!ItemStack.isSameItemSameComponents(slot1, requiredForSlot1) || slot1.getCount() < requiredForSlot1.getCount()) {
            return null;
        }
        int maxPurchases = Math.min(slot0.getCount() / requiredForSlot0.getCount(), slot1.getCount() / requiredForSlot1.getCount());
        return new PaymentMatch(requiredForSlot0, requiredForSlot1, maxPurchases);
    }

    private PaymentMatch selectBetterMatch(PaymentMatch first, PaymentMatch second) {
        if (first == null) {
            return second;
        }
        if (second == null) {
            return first;
        }
        return second.maxPurchases() > first.maxPurchases() ? second : first;
    }

    private void removeMatchedPayments(PaymentMatch match, int amount) {
        if (match == null || amount <= 0) {
            return;
        }
        removePayment(PAYMENT_SLOT_0, match.slot0Payment(), amount);
        removePayment(PAYMENT_SLOT_1, match.slot1Payment(), amount);
    }

    public void clearTemplate(Player player) {
        for (int i = 0; i < tradeContainer.getContainerSize(); i++) {
            if (!isEditMode && i == RESULT_SLOT) {
                tradeContainer.setItem(i, ItemStack.EMPTY);
                continue;
            }
            ItemStack stack = tradeContainer.removeItemNoUpdate(i);
            if (!stack.isEmpty()) {
                player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            }
        }
        broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            clearTemplate(player);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack newStack = slot.getItem();
        ItemStack originalStack = newStack.copy();

        if (index == RESULT_SLOT) {
            if (isEditMode) {
                if (!this.moveItemStackTo(newStack, TEMPLATE_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!(player instanceof ServerPlayer serverPlayer)) {
                    return ItemStack.EMPTY;
                }
                MarketplaceOffer offer = getLiveTradingOffer();
                if (offer == null) {
                    return ItemStack.EMPTY;
                }
                return handleQuickMovePurchase(serverPlayer, offer);
            }
        } else if (index < TEMPLATE_SLOTS) {
            if (!this.moveItemStackTo(newStack, TEMPLATE_SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (isEditMode) {
                this.moveItemStackTo(newStack, PAYMENT_SLOT_0, PAYMENT_SLOTS_END_EXCLUSIVE, false);
                if (!newStack.isEmpty()) {
                    Slot offerSlot = this.slots.get(RESULT_SLOT);
                    if (offerSlot.getItem().isEmpty()) {
                        this.moveItemStackTo(newStack, RESULT_SLOT, RESULT_SLOT + 1, false);
                    }
                }
            } else {
                if (!this.moveItemStackTo(newStack, PAYMENT_SLOT_0, PAYMENT_SLOTS_END_EXCLUSIVE, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (newStack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (newStack.getCount() == originalStack.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, newStack);
        return originalStack;
    }

    private ItemStack handleQuickMovePurchase(ServerPlayer serverPlayer, MarketplaceOffer offer) {
        ItemStack resultProto = offer.result();
        if (resultProto.isEmpty()) {
            return ItemStack.EMPTY;
        }

        // Dynamic-priced offers re-price after each purchase, so execute trades individually to keep pricing accurate.
        if (offer.pricing().enabled()) {
            int maxTrades = Math.min(calculateMaxFitInPlayerInventory(resultProto), MAX_DYNAMIC_BULK_TRADES);
            int bought = 0;
            for (int i = 0; i < maxTrades; i++) {
                MarketplaceOffer live = getLiveTradingOffer();
                if (live == null) {
                    break;
                }
                PaymentMatch match = resolvePaymentMatch(live);
                if (match == null || match.maxPurchases() <= 0) {
                    break;
                }
                if (!MarketplaceManager.get().processPurchaseTransactionSlotBased(serverPlayer, live.id(), 1)) {
                    if (bought == 0) {
                        playFailFeedback(serverPlayer);
                    }
                    break;
                }
                removeMatchedPayments(match, 1);
                bought++;
            }
            if (bought <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack totalBought = MenuTransferHelper.handlePurchaseTransfer(serverPlayer, resultProto, bought,
                    chunk -> this.moveItemStackTo(chunk, TEMPLATE_SLOTS, this.slots.size(), true));
            playPurchaseFeedback(serverPlayer);
            slotsChanged(tradeContainer);
            return totalBought;
        }

        PaymentMatch paymentMatch = resolvePaymentMatch(offer);
        if (paymentMatch == null) {
            return ItemStack.EMPTY;
        }

        int affordable = paymentMatch.maxPurchases();
        int fit = calculateMaxFitInPlayerInventory(resultProto);
        int maxByLimit = MarketplaceManager.get().getMaximumPurchasableNow(offer.id(), serverPlayer.getUUID());
        int amount = Math.min(Math.min(affordable, fit), maxByLimit);
        if (amount <= 0) {
            return ItemStack.EMPTY;
        }

        if (MarketplaceManager.get().processPurchaseTransactionSlotBased(serverPlayer, offer.id(), amount)) {
            removeMatchedPayments(paymentMatch, amount);
            ItemStack totalBoughtCopy = MenuTransferHelper.handlePurchaseTransfer(serverPlayer, resultProto, amount,
                    chunk -> this.moveItemStackTo(chunk, TEMPLATE_SLOTS, this.slots.size(), true));
            playPurchaseFeedback(serverPlayer);
            slotsChanged(tradeContainer);
            return totalBoughtCopy;
        }
        playFailFeedback(serverPlayer);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player != null && player.isAlive() && MarketplaceConfig.ENABLE_MARKETPLACE.get();
    }

    public boolean hasEditPermission() {
        return hasEditPermission;
    }

    public boolean isGlobalEditModeEnabled() {
        return globalEditModeEnabled;
    }

    public boolean canUseEditMode() {
        return hasEditPermission && globalEditModeEnabled;
    }

    public boolean isEditor() {
        return isEditMode;
    }

    public int selectedPage() {
        return selectedPage.get();
    }

    public void setSelectedPageServer(int page) {
        selectedPage.set(page);
        broadcastChanges();
    }

    public void setSelectedPageClient(int page) {
        selectedPage.set(page);
    }
    public void clampSelectedPage(int pageCount) {
        if (pageCount <= 0) {
            selectedPage.set(0);
            return;
        }
        selectedPage.set(Math.min(selectedPage.get(), pageCount - 1));
    }

    public Container templateContainer() {
        return tradeContainer;
    }

    public ItemStack getTemplateStack(int slot) {
        return tradeContainer.getItem(slot);
    }

    private MarketplaceOfferViewState currentOfferViewState(MarketplaceOffer offer) {
        return offer == null ? MarketplaceOfferViewState.empty() : MarketplaceClientState.offerViewState(offer.id());
    }

    private int getCurrentMaxPurchasable(MarketplaceOffer offer) {
        if (offer == null) {
            return 0;
        }
        if (inventory.player instanceof ServerPlayer serverPlayer) {
            return MarketplaceManager.get().getMaximumPurchasableNow(offer.id(), serverPlayer.getUUID());
        }
        return currentOfferViewState(offer).maxPurchasable();
    }

    private void removePayment(int slotIndex, ItemStack required, int amount) {
        if (required.isEmpty() || amount <= 0) {
            return;
        }
        ItemStack inSlot = tradeContainer.getItem(slotIndex);
        if (!inSlot.isEmpty()) {
            int toRemove = Math.min(required.getCount() * amount, inSlot.getCount());
            tradeContainer.removeItem(slotIndex, toRemove);
        }
    }

    private void clearResultIfNeeded() {
        if (!isEditMode && !tradeContainer.getItem(RESULT_SLOT).isEmpty()) {
            tradeContainer.setItem(RESULT_SLOT, ItemStack.EMPTY);
        }
    }

    private void playPurchaseFeedback(ServerPlayer player) {
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    player.getX(), player.getY() + 1.0D, player.getZ(),
                    10, 0.4D, 0.4D, 0.4D, 0.0D);
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS, 0.6F, 1.0F);
        }
    }

    private void playFailFeedback(ServerPlayer player) {
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP,
                    SoundSource.PLAYERS, 0.4F, 0.5F);
        }
    }

    private record PaymentMatch(ItemStack slot0Payment, ItemStack slot1Payment, int maxPurchases) {
    }

    private class MarketplaceResultSlot extends Slot {
        public MarketplaceResultSlot(Container container, int index, int x, int y) {
            super(container, index, x, y, Slot.Section.RESULT);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isEditMode;
        }

        @Override
        public boolean mayPickup(Player player) {
            if (isEditMode) {
                return true;
            }
            MarketplaceOffer offer = getLiveTradingOffer();
            return offer != null
                    && !this.getItem().isEmpty()
                    && resolvePaymentMatch(offer) != null
                    && getCurrentMaxPurchasable(offer) > 0;
        }

        @Override
        public ItemStack remove(int amount) {
            if (isEditMode) {
                return super.remove(amount);
            }
            if (amount <= 0 || !this.hasItem()) {
                return ItemStack.EMPTY;
            }
            // Trade results are always taken as a full offer stack.
            ItemStack full = this.getItem().copy();
            this.set(ItemStack.EMPTY);
            return full;
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            if (!isEditMode && player instanceof ServerPlayer serverPlayer) {
                MarketplaceOffer offer = getLiveTradingOffer();
                PaymentMatch paymentMatch = resolvePaymentMatch(offer);
                if (offer == null
                        || paymentMatch == null
                        || MarketplaceManager.get().getMaximumPurchasableNow(offer.id(), serverPlayer.getUUID()) <= 0
                        || !MarketplaceManager.get().processPurchaseTransactionSlotBased(serverPlayer, offer.id(), 1)) {
                    ItemStack carried = player.containerMenu.getCarried();
                    if (!carried.isEmpty() && ItemStack.isSameItemSameComponents(carried, stack)) {
                        carried.shrink(stack.getCount());
                    }
                    playFailFeedback(serverPlayer);
                    slotsChanged(tradeContainer);
                    broadcastChanges();
                    return;
                }
                removeMatchedPayments(paymentMatch, 1);
                playPurchaseFeedback(serverPlayer);
                slotsChanged(tradeContainer);
            }
            super.onTake(player, stack);
        }
    }
}
