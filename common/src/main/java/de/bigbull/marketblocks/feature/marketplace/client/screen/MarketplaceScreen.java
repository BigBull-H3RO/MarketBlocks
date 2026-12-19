package de.bigbull.marketblocks.feature.marketplace.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.GuiExtraAreaProvider;
import de.bigbull.marketblocks.client.gui.IconButton;
import de.bigbull.marketblocks.client.gui.OfferTemplateButton;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOfferViewState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplacePage;
import de.bigbull.marketblocks.feature.marketplace.menu.MarketplaceMenu;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceAutoFillPacket;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceClearTemplatePacket;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceSelectPagePacket;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceSetOfferPacket;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceToggleEditModePacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
/**
 * Main container screen for the blockless marketplace.
 */
public class MarketplaceScreen extends AbstractContainerScreen<MarketplaceMenu> implements GuiExtraAreaProvider {
    private static final Identifier BACKGROUND_TEXTURE = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/marketplace.png");
    private static final int RIGHT_SIDE_GAP = 2;
    private static final int RIGHT_BUTTON_SIZE = 20;
    private static final int RIGHT_BUTTON_GAP = 4;

    private static final int ROW_HEIGHT = 20;
    private static final int MAX_VISIBLE_ROWS = 9;
    private static final int LIST_X_OFFSET = 5;
    private static final int LIST_Y_OFFSET = 19;
    private static final int LIST_WIDTH = 88;
    private static final int LIST_HEIGHT = ROW_HEIGHT * MAX_VISIBLE_ROWS + 7;

    private static final int SCROLLER_X_OFFSET = 94;
    private static final int SCROLLER_WIDTH = 6;
    private static final int SCROLLER_HEIGHT = 27;
    private static final int SCROLLER_BOTTOM_INSET = 7;
    private static final Identifier SCROLLER_SPRITE = Identifier
            .withDefaultNamespace("container/villager/scroller");
    private static final Identifier SCROLLER_DISABLED_SPRITE = Identifier
            .withDefaultNamespace("container/villager/scroller_disabled");

    private static final int PREVIEW_X_OFFSET = 144;
    private static final int PREVIEW_Y_OFFSET = 43;

    private static final WidgetSprites BUTTON_SPRITES = new WidgetSprites(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button_disabled"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button_highlighted"),
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "button_selected"));

    private static final Identifier ADD_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/create.png");
    private static final Identifier DELETE_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/delete.png");
    private static final Identifier SETTINGS_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/settings.png");
    private static final Identifier ADD_PAGE_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/marketplace/add_page.png");
    private static final Identifier DELETE_PAGE_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/marketplace/delete_page.png");
    private static final Identifier RENAME_PAGE_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/marketplace/rename_page.png");
    private static final Identifier MOVE_UP_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/move_up_mini.png");
    private static final Identifier MOVE_DOWN_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/move_down_mini.png");
    private static final Identifier LIMITS_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/edit_limits.png");
    private static final Identifier PRICING_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/edit_pricing.png");

    private final List<AbstractWidget> dynamicWidgets = new ArrayList<>();
    private final List<MarketplaceOffer> visibleOffers = new ArrayList<>();

    private int scrollOffset;
    private int maxVisibleRows = MAX_VISIBLE_ROWS;
    private boolean isDragging;

    private MarketplaceData cachedData = MarketplaceClientState.data();
    private boolean isLocalEditMode;
    private int lastSelectedPage = -1;

    private OfferTemplateButton offerPreviewButton;
    private UUID selectedOfferId = null;
    private int clearTemplateDelay = 0;
    private final MarketplaceEditorControls editorControls = new MarketplaceEditorControls();
    private final MarketplaceEditorControls.Callbacks editorCallbacks = new ScreenEditorCallbacks();
    private final MarketplacePageSidebar pageSidebar = new MarketplacePageSidebar();
    private final MarketplacePageSidebar.Callbacks pageSidebarCallbacks = new ScreenPageSidebarCallbacks();
    private final MarketplaceOverlayRenderer overlayRenderer = new MarketplaceOverlayRenderer();

    public MarketplaceScreen(MarketplaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 276, 207);
        this.inventoryLabelY = this.imageHeight - 94;
        this.inventoryLabelX = 108;

        initializeLocalEditMode();
    }

    private void initializeLocalEditMode() {
        boolean initialMode = menu.canUseEditMode() && MarketplaceClientState.getLastEditMode();
        this.isLocalEditMode = initialMode;
        if (!initialMode) {
            return;
        }

        menu.setEditMode(true);
        NetworkHandler.sendToServer(new MarketplaceToggleEditModePacket(true));
    }

    @Override
    protected void init() {
        super.init();
        if (!applyPendingFocusOffer()) {
            rebuildUi();
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.clearTemplateDelay > 0) {
            this.clearTemplateDelay--;
        } else if (isLocalEditMode && selectedOfferId != null && !isPreviewMatchingSelectedOffer()) {
            boolean allEmpty = menu.getTemplateStack(0).isEmpty() && menu.getTemplateStack(1).isEmpty()
                    && menu.getTemplateStack(2).isEmpty();
            if (!allEmpty) {
                clearSelectedOffer();
                rebuildUi();
            }
        }
        MarketplaceData current = MarketplaceClientState.data();
        boolean canUseEditMode = menu.canUseEditMode();
        boolean dataChanged = current != cachedData;

        if (!canUseEditMode && isLocalEditMode) {
            setEditMode(false);
        }

        if (dataChanged) {
            if (isLocalEditMode && cachedData != null && current.size() > cachedData.size()) {
                int newPageIndex = current.size() - 1;
                menu.setSelectedPageClient(newPageIndex);
                NetworkHandler.sendToServer(new MarketplaceSelectPagePacket(newPageIndex));
            }
            cachedData = current;
        }

        if (applyPendingFocusOffer()) {
            return;
        }

        boolean pageChanged = menu.selectedPage() != lastSelectedPage;
        if (pageChanged) {
            scrollOffset = 0;
        }
        if (dataChanged || pageChanged) {
            rebuildUi();
        } else {
            sanitizeSelectionState();
            updatePreview();
        }
    }

    private boolean applyPendingFocusOffer() {
        UUID targetOfferId = MarketplaceClientState.peekPendingFocusOffer();
        if (targetOfferId == null) {
            return false;
        }
        List<MarketplacePage> pages = cachedData.pages();
        for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
            List<MarketplaceOffer> offers = pages.get(pageIndex).offers();
            for (int offerIndex = 0; offerIndex < offers.size(); offerIndex++) {
                MarketplaceOffer offer = offers.get(offerIndex);
                if (targetOfferId.equals(offer.id())) {
                    MarketplaceClientState.clearPendingFocusOffer();
                    menu.setSelectedPageClient(pageIndex);
                    lastSelectedPage = pageIndex;
                    NetworkHandler.sendToServer(new MarketplaceSelectPagePacket(pageIndex));

                    this.selectedOfferId = offer.id();
                    if (!isLocalEditMode) {
                        menu.setCurrentTradingOffer(offer);
                        NetworkHandler.sendToServer(new MarketplaceSetOfferPacket(offer.id()));
                    } else {
                        boolean allEmpty = menu.getTemplateStack(0).isEmpty() && menu.getTemplateStack(1).isEmpty()
                                && menu.getTemplateStack(2).isEmpty();
                        if (!allEmpty) {
                            this.clearTemplateDelay = 10;
                            NetworkHandler.sendToServer(new MarketplaceClearTemplatePacket());
                        }
                    }

                    int maxRows = Math.max(1, LIST_HEIGHT / ROW_HEIGHT);
                    this.scrollOffset = Math.max(0, offerIndex - (maxRows / 2));
                    rebuildUi();
                    return true;
                }
            }
        }
        if (MarketplaceClientState.lastSyncTimeMillis() >= MarketplaceClientState.pendingFocusSetAtMillis()) {
            MarketplaceClientState.clearPendingFocusOffer();
        }
        return false;
    }

    private void updatePreview() {
        if (this.offerPreviewButton == null) {
            return;
        }

        MarketplaceOffer offer = selectedOfferId != null ? findOfferOnSelectedPage(selectedOfferId) : null;
        if (offer != null) {
            displayOfferInPreview(offer);
            return;
        }

        if (selectedOfferId != null) {
            clearSelectedOffer();
        }

        if (isLocalEditMode) {
            showTemplateSlotsInPreview();
        } else {
            this.offerPreviewButton.visible = false;
        }
    }

    private void displayOfferInPreview(MarketplaceOffer offer) {
        MarketplaceOfferViewState viewState = MarketplaceClientState.offerViewState(offer.id());
        boolean available = viewState.maxPurchasable() > 0;
        ItemStack[] payments = normalizePaymentPair(offer.effectivePayments());
        ItemStack[] originalPayments = normalizePaymentPair(offer.originalPayments());

        this.offerPreviewButton.visible = true;
        this.offerPreviewButton.update(payments[0], payments[1], originalPayments[0], originalPayments[1],
                offer.result(), available, !available);
    }

    private void showTemplateSlotsInPreview() {
        ItemStack[] payments = normalizePaymentPair(menu.getTemplateStack(0), menu.getTemplateStack(1));
        ItemStack res = menu.getTemplateStack(2);

        if (!payments[0].isEmpty() || !res.isEmpty()) {
            this.offerPreviewButton.visible = true;
            this.offerPreviewButton.update(payments[0], payments[1], res, true);
        } else {
            this.offerPreviewButton.visible = false;
        }
    }

    private ItemStack[] normalizePaymentPair(List<ItemStack> effectivePayments) {
        ItemStack p1 = effectivePayments.isEmpty() ? ItemStack.EMPTY : effectivePayments.get(0);
        ItemStack p2 = effectivePayments.size() > 1 ? effectivePayments.get(1) : ItemStack.EMPTY;
        return normalizePaymentPair(p1, p2);
    }

    private ItemStack[] normalizePaymentPair(ItemStack p1, ItemStack p2) {
        if (p1.isEmpty() && !p2.isEmpty()) {
            return new ItemStack[] { p2, ItemStack.EMPTY };
        }
        return new ItemStack[] { p1, p2 };
    }

    private boolean isPreviewMatchingSelectedOffer() {
        if (selectedOfferId == null) {
            return false;
        }
        MarketplaceOffer selectedOffer = findOfferOnSelectedPage(selectedOfferId);
        if (selectedOffer == null) {
            return false;
        }

        ItemStack[] normPayments = normalizePaymentPair(selectedOffer.effectivePayments());
        return ItemStack.matches(normPayments[0], menu.getTemplateStack(0))
                && ItemStack.matches(normPayments[1], menu.getTemplateStack(1))
                && ItemStack.matches(selectedOffer.result(), menu.getTemplateStack(2));
    }

    private void sanitizeSelectionState() {
        menu.clampSelectedPage(cachedData.size());

        if (selectedOfferId != null && !hasOfferOnSelectedPage(selectedOfferId)) {
            clearSelectedOffer();
        } else if (!isLocalEditMode && selectedOfferId == null) {
            menu.setCurrentTradingOffer(null);
        }
    }

    private void clearSelectedOffer() {
        this.selectedOfferId = null;
        menu.setCurrentTradingOffer(null);
    }

    private MarketplaceOffer findOfferOnSelectedPage(UUID offerId) {
        if (offerId == null || cachedData == null) {
            return null;
        }

        List<MarketplacePage> pages = cachedData.pages();
        if (pages.isEmpty()) {
            return null;
        }

        int pageIndex = Math.min(Math.max(menu.selectedPage(), 0), pages.size() - 1);
        for (MarketplaceOffer offer : pages.get(pageIndex).offers()) {
            if (offer.id().equals(offerId)) {
                return offer;
            }
        }
        return null;
    }

    private boolean hasOfferOnSelectedPage(UUID offerId) {
        return findOfferOnSelectedPage(offerId) != null;
    }

    private static String normalizeTextInput(String value) {
        return value == null ? "" : value.trim();
    }

    private void setEditMode(boolean active) {
        if (active && !menu.canUseEditMode()) {
            return;
        }
        this.isLocalEditMode = active;
        menu.setEditMode(active);
        MarketplaceClientState.setLastEditMode(active);
        clearSelectedOffer();
        rebuildUi();
    }

    private void rebuildUi() {
        resetDynamicUi();
        sanitizeSelectionState();
        updateVisibleOffersForSelectedPage();
        buildPageSidebar();
        buildPreviewButton();
        buildEditModeToggleButton();

        if (isLocalEditMode) {
            buildEditorControls();
        }

        updateScrollLimits();
        updatePreview();
        lastSelectedPage = menu.selectedPage();
    }

    private void resetDynamicUi() {
        dynamicWidgets.forEach(this::removeWidget);
        dynamicWidgets.clear();
        visibleOffers.clear();
        pageSidebar.reset();
    }

    private void updateVisibleOffersForSelectedPage() {
        if (cachedData.pages().isEmpty()) {
            return;
        }
        MarketplacePage page = cachedData.pages().get(Math.min(menu.selectedPage(), cachedData.pages().size() - 1));
        visibleOffers.addAll(page.offers());
    }

    private void buildPreviewButton() {
        this.offerPreviewButton = new OfferTemplateButton(this.leftPos + PREVIEW_X_OFFSET,
                this.topPos + PREVIEW_Y_OFFSET, ignored -> {
                    if (!isLocalEditMode && selectedOfferId != null && minecraft != null && minecraft.player != null) {
                        NetworkHandler.sendToServer(new MarketplaceAutoFillPacket(selectedOfferId));
                    }
                });
        this.offerPreviewButton.active = !isLocalEditMode;
        this.offerPreviewButton.visible = false;
        addDynamic(this.offerPreviewButton);
    }

    private void buildEditModeToggleButton() {
        if (!menu.canUseEditMode()) {
            return;
        }

        int toggleX = leftPos + imageWidth - 27;
        int toggleY = topPos + 5;
        IconButton toggleBtn = new IconButton(toggleX, toggleY, 22, 22, BUTTON_SPRITES, SETTINGS_ICON, ignored -> {
            NetworkHandler.sendToServer(new MarketplaceToggleEditModePacket(!isLocalEditMode));
            setEditMode(!isLocalEditMode);
        }, Component.translatable(isLocalEditMode
                ? "gui.marketblocks.marketplace.mode.view"
                : "gui.marketblocks.marketplace.mode.edit"), () -> isLocalEditMode)
                .allowClickWhenSelected();
        addDynamic(toggleBtn);
    }

    private void buildEditorControls() {
        editorControls.build(createEditorControlsContext(), editorCallbacks);
    }

    private MarketplaceEditorControls.Context createEditorControlsContext() {
        return new MarketplaceEditorControls.Context(
                this.leftPos,
                this.topPos,
                menu.selectedPage(),
                this.cachedData.pages(),
                this.selectedOfferId,
                ROW_HEIGHT,
                PREVIEW_X_OFFSET,
                PREVIEW_Y_OFFSET,
                RIGHT_BUTTON_SIZE,
                RIGHT_BUTTON_GAP,
                BUTTON_SPRITES,
                ADD_ICON,
                DELETE_ICON,
                ADD_PAGE_ICON,
                DELETE_PAGE_ICON,
                RENAME_PAGE_ICON,
                MOVE_UP_ICON,
                MOVE_DOWN_ICON,
                LIMITS_ICON,
                PRICING_ICON);
    }

    private void openOfferLimitsEditor(MarketplaceOffer offer) {
        if (minecraft != null) {
            boolean effectiveGlobal = offer.limits().isGlobalDailyLimit();
            minecraft.gui.setScreen(new OfferLimitsEditor(this, offer.id(), offer.limits(), effectiveGlobal));
        }
    }

    private void openOfferPricingEditor(MarketplaceOffer offer) {
        if (minecraft != null) {
            minecraft.gui.setScreen(new OfferPricingEditor(this, offer.id(), offer.pricing()));
        }
    }

    private int rightEditorButtonsX() {
        int desiredX = leftPos + imageWidth + RIGHT_SIDE_GAP;
        return Math.min(desiredX, this.width - RIGHT_BUTTON_SIZE - 8);
    }

    private int rightEditorButtonsY() {
        int totalButtonsHeight = (RIGHT_BUTTON_SIZE * 2) + RIGHT_BUTTON_GAP;
        return topPos + (imageHeight - totalButtonsHeight) / 2 - 16;
    }

    private void buildPageSidebar() {
        pageSidebar.buildButtons(createPageSidebarContext(), pageSidebarCallbacks);
    }

    private MarketplacePageSidebar.Context createPageSidebarContext() {
        return new MarketplacePageSidebar.Context(
                this.leftPos,
                this.topPos,
                menu.selectedPage(),
                this.cachedData.pages(),
                this.font);
    }

    private void onPageSelected(int index) {
        if (menu.selectedPage() == index) {
            return;
        }

        menu.setSelectedPageClient(index);
        clearSelectedOffer();
        scrollOffset = 0;
        rebuildUi();
        NetworkHandler.sendToServer(new MarketplaceSelectPagePacket(index));
    }

    private void openTextInput(Component title, String initial, Consumer<String> onConfirm) {
        if (minecraft != null) {
            minecraft.gui.setScreen(new TextInputScreen(this, title, initial, onConfirm));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        this.extractTooltip(guiGraphics, mouseX, mouseY);
        overlayRenderer.renderTooltips(guiGraphics, createOverlayContext(mouseX, mouseY));
        pageSidebar.renderDelayedTooltip(createPageSidebarContext(), guiGraphics, mouseX, mouseY);
    }

    public void renderModalBackdrop(GuiGraphicsExtractor guiGraphics, float partialTick) {
        super.extractRenderState(guiGraphics, BaseModalScreen.BACKGROUND_MOUSE_OFFSCREEN,
                BaseModalScreen.BACKGROUND_MOUSE_OFFSCREEN, partialTick);
    }

    private MarketplaceOverlayRenderer.Context createOverlayContext(int mouseX, int mouseY) {
        return new MarketplaceOverlayRenderer.Context(
                this.font,
                mouseX,
                mouseY,
                this.leftPos,
                this.topPos,
                !this.cachedData.pages().isEmpty(),
                this.isLocalEditMode,
                LIST_X_OFFSET,
                LIST_Y_OFFSET,
                LIST_WIDTH,
                LIST_HEIGHT,
                ROW_HEIGHT,
                PREVIEW_X_OFFSET,
                PREVIEW_Y_OFFSET,
                this.scrollOffset,
                this.maxVisibleRows,
                this.visibleOffers,
                this.selectedOfferId,
                this::findOfferOnSelectedPage,
                this::normalizePaymentPair,
                this::getDisplayRestockSeconds,
                this::getDisplaySaleSeconds);
    }
    private Optional<Integer> getDisplayRestockSeconds(MarketplaceOfferViewState viewState) {
        if (viewState == null || viewState.restockSecondsRemaining().isEmpty()) {
            return Optional.empty();
        }
        long elapsedMillis = Math.max(0L, System.currentTimeMillis() - MarketplaceClientState.lastSyncTimeMillis());
        int elapsedSeconds = (int) (elapsedMillis / 1000L);
        return Optional.of(Math.max(0, viewState.restockSecondsRemaining().get() - elapsedSeconds));
    }

    private Optional<Integer> getDisplaySaleSeconds(MarketplaceOfferViewState viewState) {
        if (viewState == null || viewState.saleSecondsRemaining().isEmpty()) {
            return Optional.empty();
        }
        long elapsedMillis = Math.max(0L, System.currentTimeMillis() - MarketplaceClientState.lastSyncTimeMillis());
        int elapsedSeconds = (int) (elapsedMillis / 1000L);
        return Optional.of(Math.max(0, viewState.saleSecondsRemaining().get() - elapsedSeconds));
    }

    private int listStartX() {
        return leftPos + LIST_X_OFFSET;
    }

    private int listStartY() {
        return topPos + LIST_Y_OFFSET;
    }

    private int listInteractiveHeight() {
        return maxVisibleRows * ROW_HEIGHT;
    }

    private int scrollerX() {
        return leftPos + SCROLLER_X_OFFSET;
    }

    private int scrollerY() {
        return topPos + LIST_Y_OFFSET;
    }

    private int scrollerHeight() {
        return Math.max(SCROLLER_HEIGHT, LIST_HEIGHT - SCROLLER_BOTTOM_INSET);
    }

    private boolean isWithinOfferList(double mouseX, double mouseY) {
        int listStartX = listStartX();
        int listStartY = listStartY();
        return mouseX >= listStartX
                && mouseX < listStartX + LIST_WIDTH
                && mouseY >= listStartY
                && mouseY < listStartY + listInteractiveHeight();
    }

    private int offerIndexAt(double mouseY) {
        int clickedOffset = (int) ((mouseY - listStartY()) / ROW_HEIGHT);
        return scrollOffset + clickedOffset;
    }

    private boolean trySelectOfferAt(double mouseX, double mouseY) {
        if (!isWithinOfferList(mouseX, mouseY)) {
            return false;
        }

        int index = offerIndexAt(mouseY);
        if (index < 0 || index >= visibleOffers.size()) {
            return false;
        }

        MarketplaceOffer clickedOffer = visibleOffers.get(index);
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));

        this.selectedOfferId = clickedOffer.id();
        if (!isLocalEditMode) {
            menu.setCurrentTradingOffer(clickedOffer);
            NetworkHandler.sendToServer(new MarketplaceSetOfferPacket(clickedOffer.id()));
        } else {
            boolean allEmpty = menu.getTemplateStack(0).isEmpty() && menu.getTemplateStack(1).isEmpty()
                    && menu.getTemplateStack(2).isEmpty();
            if (!allEmpty) {
                this.clearTemplateDelay = 10;
                NetworkHandler.sendToServer(new MarketplaceClearTemplatePacket());
            }
        }

        rebuildUi();
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == InputConstants.MOUSE_BUTTON_LEFT && isScrollBarActive() && isWithinScroller(mouseX, mouseY)) {
            isDragging = true;
            this.setDragging(true);
            updateScrollFromMouseY(mouseY);
            return true;
        }
        if (button == InputConstants.MOUSE_BUTTON_LEFT && trySelectOfferAt(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void updateScrollLimits() {
        int totalRows = visibleOffers.size();
        maxVisibleRows = Math.max(1, LIST_HEIGHT / ROW_HEIGHT);
        int maxScroll = Math.max(0, totalRows - maxVisibleRows);
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);
    }

    private void updateScrollOffset(int newOffset) {
        int maxScroll = Math.max(0, visibleOffers.size() - maxVisibleRows);
        scrollOffset = Mth.clamp(newOffset, 0, maxScroll);
    }

    private void updateScrollFromMouseY(double mouseY) {
        int handleTravel = scrollerHeight() - SCROLLER_HEIGHT;
        if (handleTravel <= 0) {
            return;
        }
        double relative = (mouseY - scrollerY() - (SCROLLER_HEIGHT / 2.0D)) / handleTravel;
        relative = Mth.clamp(relative, 0.0D, 1.0D);
        int maxScroll = visibleOffers.size() - maxVisibleRows;
        updateScrollOffset(Mth.floor(relative * maxScroll + 0.5D));
    }

    private void addDynamic(AbstractWidget widget) {
        addRenderableWidget(widget);
        dynamicWidgets.add(widget);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.extractTransparentBackground(guiGraphics);
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND_TEXTURE, this.leftPos, this.topPos, 0.0F, 0.0F,
                this.imageWidth, this.imageHeight, 512, 256);

        if (isLocalEditMode) {
            guiGraphics.text(font, Component.translatable("gui.marketblocks.mode.edit_active"), leftPos + 166,
                    topPos + 6, 0xFFFF5555, false);
        }

        overlayRenderer.render(guiGraphics, createOverlayContext(mouseX, mouseY));
        renderScroller(guiGraphics);
    }

    private void renderScroller(GuiGraphicsExtractor guiGraphics) {
        int scrollerX = scrollerX();
        int scrollerY = scrollerY();
        int scrollerH = scrollerHeight();
        int maxScroll = Math.max(0, visibleOffers.size() - maxVisibleRows);

        if (maxScroll <= 0) {
            guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER_DISABLED_SPRITE, scrollerX, scrollerY, SCROLLER_WIDTH, SCROLLER_HEIGHT);
            return;
        }

        float progress = (float) scrollOffset / (float) maxScroll;
        int handleTravel = Math.max(0, scrollerH - SCROLLER_HEIGHT);
        int handleY = scrollerY + Mth.floor(progress * handleTravel);
        guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER_SPRITE, scrollerX, handleY, SCROLLER_WIDTH, SCROLLER_HEIGHT);
    }

    private boolean isScrollBarActive() {
        return visibleOffers.size() > maxVisibleRows;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (pageSidebar.handleMouseScrolled(mouseX, mouseY, scrollY, createPageSidebarContext(), pageSidebarCallbacks)) {
            return true;
        }
        if (isScrollBarActive() && (isWithinOfferList(mouseX, mouseY) || isWithinScroller(mouseX, mouseY))) {
            int direction = (int) Math.signum(scrollY);
            if (direction != 0) {
                updateScrollOffset(scrollOffset - direction);
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseY = event.y();
        if (isDragging && isScrollBarActive()) {
            updateScrollFromMouseY(mouseY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            isDragging = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public List<Rect2i> getExtraAreas() {
        List<Rect2i> areas = new ArrayList<>();
        areas.addAll(this.pageSidebar.getExtraAreas(this.leftPos, this.height));

        if (isLocalEditMode && selectedOfferId != null && findOfferOnSelectedPage(selectedOfferId) != null) {
            int controlsX = rightEditorButtonsX();
            int controlsY = rightEditorButtonsY();
            int totalHeight = (RIGHT_BUTTON_SIZE * 2) + RIGHT_BUTTON_GAP;
            areas.add(new Rect2i(controlsX, controlsY, RIGHT_BUTTON_SIZE, totalHeight));
        }

        if (isLocalEditMode && menu.canUseEditMode()) {
            int headerX = this.leftPos + MarketplaceEditorControls.HEADER_X_OFFSET;
            int headerY = this.topPos + MarketplaceEditorControls.HEADER_Y_OFFSET;
            int clampedY = Math.max(0, headerY);
            int height = (headerY + 20) - clampedY;
            if (height > 0) {
                int width = (this.cachedData == null || this.cachedData.pages().isEmpty()) ? 20 : 68;
                areas.add(new Rect2i(headerX, clampedY, width, height));
            }
        }
        return areas;
    }

    private boolean isWithinScroller(double mouseX, double mouseY) {
        int scrollerX = scrollerX();
        int scrollerY = scrollerY();
        int scrollerHeight = scrollerHeight();
        return mouseX >= scrollerX && mouseX < scrollerX + SCROLLER_WIDTH && mouseY >= scrollerY
                && mouseY < scrollerY + scrollerHeight;
    }

    private final class ScreenEditorCallbacks implements MarketplaceEditorControls.Callbacks {
        @Override
        public void addWidget(AbstractWidget widget) {
            addDynamic(widget);
        }

        @Override
        public void openTextInput(Component title, String initialValue, Consumer<String> onConfirm) {
            MarketplaceScreen.this.openTextInput(title, initialValue, onConfirm);
        }

        @Override
        public void openOfferLimitsEditor(MarketplaceOffer offer) {
            MarketplaceScreen.this.openOfferLimitsEditor(offer);
        }

        @Override
        public void openOfferPricingEditor(MarketplaceOffer offer) {
            MarketplaceScreen.this.openOfferPricingEditor(offer);
        }

        @Override
        public void clearSelectedOffer() {
            MarketplaceScreen.this.clearSelectedOffer();
        }

        @Override
        public void rebuildUi() {
            MarketplaceScreen.this.rebuildUi();
        }

        @Override
        public MarketplaceOffer findOfferOnSelectedPage(UUID offerId) {
            return MarketplaceScreen.this.findOfferOnSelectedPage(offerId);
        }

        @Override
        public int rightEditorButtonsX() {
            return MarketplaceScreen.this.rightEditorButtonsX();
        }

        @Override
        public int rightEditorButtonsY() {
            return MarketplaceScreen.this.rightEditorButtonsY();
        }
    }

    private final class ScreenPageSidebarCallbacks implements MarketplacePageSidebar.Callbacks {
        @Override
        public void addWidget(AbstractWidget widget) {
            addDynamic(widget);
        }

        @Override
        public void onPageSelected(int pageIndex) {
            MarketplaceScreen.this.onPageSelected(pageIndex);
        }

        @Override
        public void rebuildUi() {
            MarketplaceScreen.this.rebuildUi();
        }
    }

    private static class TextInputScreen extends BaseModalScreen {
        private static final int PANEL_WIDTH = 236;
        private static final int PANEL_HEIGHT = 98;
        private final Consumer<String> onConfirm;
        private String currentValue;
        private EditBox input;
        private Button confirmButton;

        protected TextInputScreen(MarketplaceScreen parent, Component title, String initialValue,
                Consumer<String> onConfirm) {
            super(title, parent, PANEL_WIDTH, PANEL_HEIGHT);
            this.currentValue = initialValue == null ? "" : initialValue;
            this.onConfirm = onConfirm;
        }

        @Override
        protected void init() {
            initModalBounds();

            this.input = new EditBox(this.font, this.panelLeft + 18, this.panelTop + 30, 200, 20, Component.empty());
            this.input.setMaxLength(MarketplaceManager.MAX_PAGE_NAME_LENGTH);
            this.input.setValue(currentValue);
            this.input.setResponder(value -> {
                currentValue = value;
                updateConfirmState();
            });
            addRenderableWidget(input);
            this.confirmButton = createActionButtons(18, 96, 56, CommonComponents.GUI_OK, this::confirmInput);
            updateConfirmState();
            this.setInitialFocus(input);
        }

        private void updateConfirmState() {
            if (confirmButton != null) {
                confirmButton.active = !MarketplaceScreen.normalizeTextInput(input.getValue()).isEmpty();
            }
        }

        private void confirmInput() {
            String normalizedValue = MarketplaceScreen.normalizeTextInput(input.getValue());
            if (normalizedValue.isEmpty()) {
                return;
            }
            onConfirm.accept(normalizedValue);
            this.onClose();
        }

        @Override
        protected void renderPanelForeground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (isConfirmKey(event.key())) {
                if (confirmButton != null && confirmButton.active) {
                    confirmInput();
                    return true;
                }
                return false;
            }
            return super.keyPressed(event);
        }
    }
}
