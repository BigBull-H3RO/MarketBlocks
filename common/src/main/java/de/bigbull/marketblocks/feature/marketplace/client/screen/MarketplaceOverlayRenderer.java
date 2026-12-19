package de.bigbull.marketblocks.feature.marketplace.client.screen;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.OfferEconomyOverlayRenderer;
import de.bigbull.marketblocks.client.gui.OfferTemplateButton;
import de.bigbull.marketblocks.core.config.ClientConfig;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOfferViewState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Renders the offer list, status indicators, and hover tooltips for {@link MarketplaceScreen}.
 */
public final class MarketplaceOverlayRenderer {
    private static final Identifier OUT_OF_STOCK_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID,
            "textures/gui/icon/out_of_stock.png");
    private static final int STATUS_ICON_X = 182;
    private static final int STATUS_ICON_Y = 76;
    private static final int STATUS_ICON_WIDTH = 28;
    private static final int STATUS_ICON_HEIGHT = 21;

    private static final int ECONOMY_PRICE_CENTER_X_OFFSET = 122;
    private static final int ECONOMY_PRICE_Y_OFFSET = 48;
    private static final int ECONOMY_PRICE_EDIT_CENTER_X_OFFSET = 118;
    private static final int ECONOMY_PRICE_EDIT_Y_OFFSET = 81;
    private static final int ECONOMY_BARS_START_X_OFFSET = 243;
    private static final int ECONOMY_BARS_Y_OFFSET = 74;

    private final OfferTemplateButton rowRenderButton = new OfferTemplateButton(0, 0, ignored -> {
    });
    private final List<OfferEconomyOverlayRenderer.HoverRegion> economyHoverRegions = new java.util.ArrayList<>();

    public void render(GuiGraphicsExtractor guiGraphics, Context context) {
        renderEmptyState(guiGraphics, context);
        renderOfferRows(guiGraphics, context);
        renderSelectedOfferStatus(guiGraphics, context);
    }

    public void renderTooltips(GuiGraphicsExtractor guiGraphics, Context context) {
        renderHoveredRowTooltip(guiGraphics, context, context.listStartX(), context.listStartY());
        renderSelectedOfferStatusTooltips(guiGraphics, context);
    }

    private void renderEmptyState(GuiGraphicsExtractor guiGraphics, Context context) {
        if (!context.hasPages()) {
            Component noPagesText = Component.translatable("gui.marketblocks.marketplace.no_pages");
            List<FormattedCharSequence> lines = context.font().split(noPagesText, context.listWidth());
            int totalHeight = lines.size() * context.font().lineHeight;
            int startY = context.listStartY() + (context.listHeight() - totalHeight) / 2;
            for (int i = 0; i < lines.size(); i++) {
                FormattedCharSequence line = lines.get(i);
                int lineX = context.listStartX() + (context.listWidth() - context.font().width(line)) / 2;
                int lineY = startY + (i * context.font().lineHeight);
                guiGraphics.text(context.font(), line, lineX, lineY, 0xFF555555, false);
            }
        } else if (context.visibleOffers().isEmpty()) {
            Component noOffersText = Component.translatable("gui.marketblocks.marketplace.no_offers");
            int textX = context.listStartX() + (context.listWidth() - context.font().width(noOffersText)) / 2;
            int textY = context.listStartY() + (context.listHeight() - context.font().lineHeight) / 2;
            guiGraphics.text(context.font(), noOffersText, textX, textY, 0xFF555555, false);
        }
    }

    private void renderOfferRows(GuiGraphicsExtractor guiGraphics, Context context) {
        int listStartX = context.listStartX();
        int listStartY = context.listStartY();
        guiGraphics.enableScissor(listStartX, listStartY, listStartX + context.listWidth() + 2,
                listStartY + context.listHeight());

        int end = Math.min(context.scrollOffset() + context.maxVisibleRows(), context.visibleOffers().size());
        int currentY = listStartY;
        for (int i = context.scrollOffset(); i < end; i++) {
            MarketplaceOffer offer = context.visibleOffers().get(i);
            boolean isSelected = offer.id().equals(context.selectedOfferId());
            renderOfferRow(guiGraphics, context, offer, listStartX, currentY, isSelected);
            currentY += context.rowHeight();
        }
        guiGraphics.disableScissor();
    }
    private void renderSelectedOfferStatus(GuiGraphicsExtractor guiGraphics, Context context) {
        UUID selectedOfferId = context.selectedOfferId();
        if (selectedOfferId == null) {
            economyHoverRegions.clear();
            return;
        }
        MarketplaceOffer offer = context.offerLookup().apply(selectedOfferId);
        if (offer == null) {
            economyHoverRegions.clear();
            return;
        }

        MarketplaceOfferViewState viewState = MarketplaceClientState.offerViewState(selectedOfferId);

        if (viewState.maxPurchasable() <= 0) {
            int slotIconX = context.leftPos() + STATUS_ICON_X;
            int slotIconY = context.topPos() + STATUS_ICON_Y;
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, OUT_OF_STOCK_ICON, slotIconX, slotIconY, 0.0F, 0.0F, STATUS_ICON_WIDTH, STATUS_ICON_HEIGHT,
                    STATUS_ICON_WIDTH, STATUS_ICON_HEIGHT);
        }

        int priceCenterX = context.leftPos()
                + (context.isLocalEditMode() ? ECONOMY_PRICE_EDIT_CENTER_X_OFFSET : ECONOMY_PRICE_CENTER_X_OFFSET);
        int priceY = context.topPos()
                + (context.isLocalEditMode() ? ECONOMY_PRICE_EDIT_Y_OFFSET : ECONOMY_PRICE_Y_OFFSET);

        Optional<Integer> displaySaleSeconds = context.displaySaleSecondsResolver().apply(viewState);
        boolean saleActive = isDisplaySaleActive(viewState, displaySaleSeconds);

        OfferEconomyOverlayRenderer.RenderInput input = new OfferEconomyOverlayRenderer.RenderInput(
                priceCenterX,
                priceY,
                context.leftPos() + ECONOMY_BARS_START_X_OFFSET,
                context.topPos() + ECONOMY_BARS_Y_OFFSET,
                ClientConfig.SHOW_MARKETPLACE_PRICE_FACTOR.get(),
                ClientConfig.SHOW_MARKETPLACE_LIMIT_BARS.get(),
                offer.pricing() != null && offer.pricing().enabled(),
                viewState.priceMultiplier(),
                viewState.remainingDailyPurchases(),
                offer.limits().dailyLimit(),
                viewState.globalDailyLimit(),
                viewState.remainingStock(),
                offer.limits().stockLimit(),
                context.displayRestockSecondsResolver().apply(viewState),
                offer.limits().restockSeconds(),
                saleActive,
                saleActive ? viewState.salePercent() : Optional.empty(),
                saleActive ? displaySaleSeconds : Optional.empty());
        OfferEconomyOverlayRenderer.render(guiGraphics, context.font(), input, economyHoverRegions);
    }

    private void renderSelectedOfferStatusTooltips(GuiGraphicsExtractor guiGraphics, Context context) {
        UUID selectedOfferId = context.selectedOfferId();
        if (selectedOfferId == null) {
            return;
        }
        MarketplaceOffer offer = context.offerLookup().apply(selectedOfferId);
        if (offer == null) {
            return;
        }

        MarketplaceOfferViewState viewState = MarketplaceClientState.offerViewState(selectedOfferId);

        if (viewState.maxPurchasable() <= 0) {
            int slotIconX = context.leftPos() + STATUS_ICON_X;
            int slotIconY = context.topPos() + STATUS_ICON_Y;
            if (context.mouseX() >= slotIconX && context.mouseX() <= slotIconX + STATUS_ICON_WIDTH
                    && context.mouseY() >= slotIconY && context.mouseY() <= slotIconY + STATUS_ICON_HEIGHT) {
                guiGraphics.setTooltipForNextFrame(context.font(), buildUnavailableOfferTooltip(context, viewState),
                        context.mouseX(), context.mouseY());
                return;
            }

            int previewArrowX = context.previewX() + OfferTemplateButton.ARROW_X_OFFSET;
            int previewArrowY = context.previewY() + OfferTemplateButton.ARROW_Y_OFFSET;
            if (isHoveringArrow(context.mouseX(), context.mouseY(), previewArrowX, previewArrowY)) {
                guiGraphics.setTooltipForNextFrame(context.font(), buildUnavailableOfferTooltip(context, viewState),
                        context.mouseX(), context.mouseY());
                return;
            }
        }

        OfferEconomyOverlayRenderer.renderTooltip(guiGraphics, context.font(), economyHoverRegions, context.mouseX(),
                context.mouseY());
    }

    private void renderOfferRow(GuiGraphicsExtractor graphics, Context context, MarketplaceOffer offer, int x, int y,
            boolean isSelected) {
        MarketplaceOfferViewState viewState = MarketplaceClientState.offerViewState(offer.id());
        ItemStack[] payments = context.paymentNormalizer().apply(offer.effectivePayments());
        ItemStack[] originalPayments = context.paymentNormalizer().apply(offer.originalPayments());

        boolean offerAvailable = viewState.maxPurchasable() > 0;
        boolean rowSaleActive = isDisplaySaleActive(viewState, context.displaySaleSecondsResolver().apply(viewState));
        rowRenderButton.setPosition(x, y);
        rowRenderButton.update(payments[0], payments[1], originalPayments[0], originalPayments[1],
                offer.result(), offerAvailable, !offerAvailable);
        rowRenderButton.setSaleHighlight(rowSaleActive);
        int renderMouseX = isSelected ? x + 1 : context.mouseX();
        int renderMouseY = isSelected ? y + 1 : context.mouseY();
        rowRenderButton.extractRenderState(graphics, renderMouseX, renderMouseY, 0.0F);
    }

    private static boolean isDisplaySaleActive(MarketplaceOfferViewState viewState,
            Optional<Integer> displaySaleSeconds) {
        return viewState != null && viewState.isSaleActive()
                && (viewState.saleSecondsRemaining().isEmpty() || displaySaleSeconds.orElse(0) > 0);
    }

    private void renderHoveredRowTooltip(GuiGraphicsExtractor graphics, Context context, int listStartX, int listStartY) {
        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        if (mouseX < listStartX
                || mouseX >= listStartX + context.listWidth()
                || mouseY < listStartY
                || mouseY >= listStartY + context.listHeight()) {
            return;
        }

        int interactiveHeight = context.maxVisibleRows() * context.rowHeight();
        if (mouseY >= listStartY + interactiveHeight) {
            return;
        }

        int hoveredRow = (mouseY - listStartY) / context.rowHeight();
        int offerIndex = context.scrollOffset() + hoveredRow;
        if (offerIndex < 0 || offerIndex >= context.visibleOffers().size()) {
            return;
        }

        MarketplaceOffer offer = context.visibleOffers().get(offerIndex);
        MarketplaceOfferViewState viewState = MarketplaceClientState.offerViewState(offer.id());
        ItemStack[] payments = context.paymentNormalizer().apply(offer.effectivePayments());
        ItemStack[] originalPayments = context.paymentNormalizer().apply(offer.originalPayments());

        ItemStack p1 = payments[0];
        ItemStack p2 = payments[1];
        ItemStack origP1 = originalPayments[0];
        ItemStack origP2 = originalPayments[1];

        boolean hasDiscount1 = !origP1.isEmpty() && p1.getCount() != origP1.getCount();
        boolean hasDiscount2 = !origP2.isEmpty() && p2.getCount() != origP2.getCount();

        int payment1X = listStartX + (hasDiscount1 ? OfferTemplateButton.PAYMENT_1_X_OFFSET_DISCOUNTED
                : OfferTemplateButton.PAYMENT_1_X_OFFSET);
        int payment2X = listStartX + (hasDiscount2 ? OfferTemplateButton.PAYMENT_2_X_OFFSET_DISCOUNTED
                : OfferTemplateButton.PAYMENT_2_X_OFFSET);
        int resultX = listStartX + OfferTemplateButton.RESULT_X_OFFSET;

        int rowY = listStartY + (hoveredRow * context.rowHeight());
        int arrowX = listStartX + OfferTemplateButton.ARROW_X_OFFSET;
        int arrowY = rowY + OfferTemplateButton.ARROW_Y_OFFSET;

        renderRowTooltips(graphics, context, p1, p2, offer.result(), viewState, payment1X, payment2X, resultX,
                rowY, arrowX, arrowY);
    }

    private void renderRowTooltips(GuiGraphicsExtractor graphics, Context context, ItemStack p1, ItemStack p2, ItemStack result,
            MarketplaceOfferViewState viewState,
            int p1X, int p2X, int resultX, int rowY, int arrowX, int arrowY) {
        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        boolean withinItemY = mouseY >= rowY + 1 && mouseY < rowY + 17;

        if (withinItemY && mouseX >= p1X && mouseX < p1X + 16 && !p1.isEmpty()) {
            graphics.setTooltipForNextFrame(context.font(), p1, mouseX, mouseY);
        } else if (withinItemY && mouseX >= p2X && mouseX < p2X + 16 && !p2.isEmpty()) {
            graphics.setTooltipForNextFrame(context.font(), p2, mouseX, mouseY);
        } else if (withinItemY && mouseX >= resultX && mouseX < resultX + 16 && !result.isEmpty()) {
            graphics.setTooltipForNextFrame(context.font(), result, mouseX, mouseY);
        } else if (isHoveringArrow(mouseX, mouseY, arrowX, arrowY) && viewState.maxPurchasable() <= 0) {
            graphics.setTooltipForNextFrame(context.font(), buildUnavailableOfferTooltip(context, viewState), mouseX, mouseY);
        }
    }

    private static boolean isHoveringArrow(int mouseX, int mouseY, int arrowX, int arrowY) {
        return mouseX >= arrowX - 1 && mouseX <= arrowX + 11 && mouseY >= arrowY - 1 && mouseY <= arrowY + 10;
    }

    private Component buildUnavailableOfferTooltip(Context context, MarketplaceOfferViewState viewState) {
        if (viewState.remainingDailyPurchases().isPresent() && viewState.remainingDailyPurchases().get() <= 0) {
            return Component.translatable(viewState.globalDailyLimit()
                    ? "gui.marketblocks.marketplace.tooltip.unavailable_daily_global"
                    : "gui.marketblocks.marketplace.tooltip.unavailable_daily");
        }
        if (viewState.remainingStock().isPresent() && viewState.remainingStock().get() <= 0) {
            if (context.displayRestockSecondsResolver().apply(viewState).isPresent()) {
                return Component.translatable("gui.marketblocks.marketplace.tooltip.unavailable_restock");
            }
            return Component.translatable("gui.marketblocks.marketplace.tooltip.unavailable_stock");
        }
        return Component.translatable("gui.marketblocks.marketplace.tooltip.unavailable_generic");
    }

    public record Context(
            Font font,
            int mouseX,
            int mouseY,
            int leftPos,
            int topPos,
            boolean hasPages,
            boolean isLocalEditMode,
            int listXOffset,
            int listYOffset,
            int listWidth,
            int listHeight,
            int rowHeight,
            int previewXOffset,
            int previewYOffset,
            int scrollOffset,
            int maxVisibleRows,
            List<MarketplaceOffer> visibleOffers,
            UUID selectedOfferId,
            Function<UUID, MarketplaceOffer> offerLookup,
            Function<List<ItemStack>, ItemStack[]> paymentNormalizer,
            Function<MarketplaceOfferViewState, Optional<Integer>> displayRestockSecondsResolver,
            Function<MarketplaceOfferViewState, Optional<Integer>> displaySaleSecondsResolver) {
        int listStartX() {
            return leftPos + listXOffset;
        }

        int listStartY() {
            return topPos + listYOffset;
        }

        int previewX() {
            return leftPos + previewXOffset;
        }

        int previewY() {
            return topPos + previewYOffset;
        }
    }
}
