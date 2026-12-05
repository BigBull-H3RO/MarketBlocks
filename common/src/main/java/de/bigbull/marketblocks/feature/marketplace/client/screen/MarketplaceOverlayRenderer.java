package de.bigbull.marketblocks.feature.marketplace.client.screen;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.OfferTemplateButton;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOfferViewState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceRuntimeMath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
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

    private final OfferTemplateButton rowRenderButton = new OfferTemplateButton(0, 0, ignored -> {
    });
    private List<StatusItem> lastStatusItems = Collections.emptyList();

    private record StatusItem(Component text, int color, Component tooltip, int x, int y) {
    }

    public void render(GuiGraphics guiGraphics, Context context) {
        renderEmptyState(guiGraphics, context);
        renderOfferRows(guiGraphics, context);
        renderSelectedOfferStatus(guiGraphics, context);
    }

    public void renderTooltips(GuiGraphics guiGraphics, Context context) {
        renderHoveredRowTooltip(guiGraphics, context, context.listStartX(), context.listStartY());
        renderSelectedOfferStatusTooltips(guiGraphics, context);
    }

    private void renderEmptyState(GuiGraphics guiGraphics, Context context) {
        if (!context.hasPages()) {
            Component noPagesText = Component.translatable("gui.marketblocks.marketplace.no_pages");
            List<FormattedCharSequence> lines = context.font().split(noPagesText, context.listWidth());
            int totalHeight = lines.size() * context.font().lineHeight;
            int startY = context.listStartY() + (context.listHeight() - totalHeight) / 2;
            for (int i = 0; i < lines.size(); i++) {
                FormattedCharSequence line = lines.get(i);
                int lineX = context.listStartX() + (context.listWidth() - context.font().width(line)) / 2;
                int lineY = startY + (i * context.font().lineHeight);
                guiGraphics.drawString(context.font(), line, lineX, lineY, 0xFF555555, false);
            }
        } else if (context.visibleOffers().isEmpty()) {
            Component noOffersText = Component.translatable("gui.marketblocks.marketplace.no_offers");
            int textX = context.listStartX() + (context.listWidth() - context.font().width(noOffersText)) / 2;
            int textY = context.listStartY() + (context.listHeight() - context.font().lineHeight) / 2;
            guiGraphics.drawString(context.font(), noOffersText, textX, textY, 0xFF555555, false);
        }
    }

    private void renderOfferRows(GuiGraphics guiGraphics, Context context) {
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
    private void renderSelectedOfferStatus(GuiGraphics guiGraphics, Context context) {
        UUID selectedOfferId = context.selectedOfferId();
        if (selectedOfferId == null) {
            lastStatusItems = Collections.emptyList();
            return;
        }
        MarketplaceOffer offer = context.offerLookup().apply(selectedOfferId);
        if (offer == null) {
            lastStatusItems = Collections.emptyList();
            return;
        }

        MarketplaceOfferViewState viewState = MarketplaceClientState.offerViewState(selectedOfferId);

        if (viewState.maxPurchasable() <= 0) {
            int slotIconX = context.leftPos() + STATUS_ICON_X;
            int slotIconY = context.topPos() + STATUS_ICON_Y;
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, OUT_OF_STOCK_ICON, slotIconX, slotIconY, 0.0F, 0.0F, STATUS_ICON_WIDTH, STATUS_ICON_HEIGHT,
                    STATUS_ICON_WIDTH, STATUS_ICON_HEIGHT);
        }

        lastStatusItems = buildStatusItems(context, offer, viewState);
        for (StatusItem item : lastStatusItems) {
            int color = (item.color() & 0xFF000000) == 0 ? (0xFF000000 | item.color()) : item.color();
            guiGraphics.drawString(context.font(), item.text(), item.x(), item.y(), color, false);
        }
    }

    private void renderSelectedOfferStatusTooltips(GuiGraphics guiGraphics, Context context) {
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

        for (StatusItem item : lastStatusItems) {
            if (isPointWithinStatusItem(context, item)) {
                guiGraphics.setTooltipForNextFrame(context.font(), item.tooltip(), context.mouseX(), context.mouseY());
                return;
            }
        }
    }

    private boolean isPointWithinStatusItem(Context context, StatusItem item) {
        int width = context.font().width(item.text());
        return context.mouseX() >= item.x()
                && context.mouseX() <= item.x() + width
                && context.mouseY() >= item.y()
                && context.mouseY() <= item.y() + context.font().lineHeight;
    }

    private List<StatusItem> buildStatusItems(Context context, MarketplaceOffer offer,
            MarketplaceOfferViewState viewState) {
        List<StatusItem> items = new ArrayList<>(4);
        int row1Y = context.topPos() + 102;
        int row2Y = context.topPos() + 113;
        int colLeftX = context.leftPos() + 196;
        int colRightX = context.leftPos() + 230;

        boolean hasPricing = offer.pricing() != null && offer.pricing().enabled();
        boolean hasDaily = viewState.remainingDailyPurchases().isPresent();
        boolean hasStock = viewState.remainingStock().isPresent();
        Optional<Integer> displayRestockSeconds = context.displayRestockSecondsResolver().apply(viewState);
        boolean hasRestock = displayRestockSeconds.isPresent();

        if (hasPricing) {
            Component priceText = Component.translatable(
                    "gui.marketblocks.marketplace.status.price_short",
                    String.format(Locale.ROOT, "%.2f", viewState.priceMultiplier()));
            Component priceTooltip = Component.translatable("gui.marketblocks.marketplace.tooltip.price_multiplier");
            addStatusItem(items, priceText, 0xFF404040, priceTooltip, colLeftX, colRightX, row1Y, row2Y);
        }

        if (hasDaily) {
            int remainingDaily = viewState.remainingDailyPurchases().get();
            boolean globalDaily = viewState.globalDailyLimit();
            Component dailyText = Component.translatable("gui.marketblocks.marketplace.status.daily_short", remainingDaily);
            Component dailyTooltip = Component.translatable(remainingDaily == 0
                    ? (globalDaily
                            ? "gui.marketblocks.marketplace.tooltip.remaining_daily_global_empty"
                            : "gui.marketblocks.marketplace.tooltip.remaining_daily_empty")
                    : (globalDaily
                            ? "gui.marketblocks.marketplace.tooltip.remaining_daily_global"
                            : "gui.marketblocks.marketplace.tooltip.remaining_daily"));
            int dailyColor = remainingDaily == 0 ? 0xFFAA3333 : (globalDaily ? 0xFF1E6B8A : 0xFF404040);
            addStatusItem(items, dailyText, dailyColor, dailyTooltip, colLeftX, colRightX, row1Y, row2Y);
        }

        if (hasStock) {
            int remainingStock = viewState.remainingStock().get();
            Component stockText = Component.translatable("gui.marketblocks.marketplace.status.stock_short", remainingStock);
            Component stockTooltip = Component.translatable(remainingStock == 0
                    ? "gui.marketblocks.marketplace.tooltip.remaining_stock_empty"
                    : "gui.marketblocks.marketplace.tooltip.remaining_stock");
            addStatusItem(items, stockText, remainingStock == 0 ? 0xFFAA3333 : 0xFF404040, stockTooltip, colLeftX, colRightX, row1Y, row2Y);
        }

        if (hasRestock) {
            int restockSeconds = displayRestockSeconds.get();
            String restockValue = restockSeconds > 0
                    ? MarketplaceRuntimeMath.formatSecondsAsTimer(restockSeconds)
                    : "0:00";
            Component restockText = Component.translatable("gui.marketblocks.marketplace.status.restock_short", restockValue);
            Component restockTooltip = Component.translatable(restockSeconds > 0
                    ? "gui.marketblocks.marketplace.tooltip.restock_in"
                    : "gui.marketblocks.marketplace.tooltip.restock_ready");
            addStatusItem(items, restockText, restockSeconds > 0 ? 0xFF406080 : 0xFF2E8B57, restockTooltip, colLeftX, colRightX, row1Y, row2Y);
        }

        return items;
    }

    private static void addStatusItem(List<StatusItem> items, Component text, int color, Component tooltip,
            int colLeftX, int colRightX, int row1Y, int row2Y) {
        int slot = items.size();
        int x = (slot % 2 == 0) ? colLeftX : colRightX;
        int y = (slot < 2) ? row1Y : row2Y;
        items.add(new StatusItem(text, color, tooltip, x, y));
    }

    private void renderOfferRow(GuiGraphics graphics, Context context, MarketplaceOffer offer, int x, int y,
            boolean isSelected) {
        MarketplaceOfferViewState viewState = MarketplaceClientState.offerViewState(offer.id());
        ItemStack[] payments = context.paymentNormalizer().apply(offer.effectivePayments());
        ItemStack[] originalPayments = context.paymentNormalizer().apply(offer.originalPayments());

        boolean offerAvailable = viewState.maxPurchasable() > 0;
        rowRenderButton.setPosition(x, y);
        rowRenderButton.update(payments[0], payments[1], originalPayments[0], originalPayments[1],
                offer.result(), offerAvailable, !offerAvailable);
        int renderMouseX = isSelected ? x + 1 : context.mouseX();
        int renderMouseY = isSelected ? y + 1 : context.mouseY();
        rowRenderButton.render(graphics, renderMouseX, renderMouseY, 0.0F);
    }

    private void renderHoveredRowTooltip(GuiGraphics graphics, Context context, int listStartX, int listStartY) {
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

    private void renderRowTooltips(GuiGraphics graphics, Context context, ItemStack p1, ItemStack p2, ItemStack result,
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
            Function<MarketplaceOfferViewState, Optional<Integer>> displayRestockSecondsResolver) {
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
