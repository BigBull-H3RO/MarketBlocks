package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Renders a top-selling marketplace entry row inside the Trade Book.
 */
public class MarketTopElement implements ITradeBookElement {

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("MARKET_TOP_ENTRY||");
    }

    @Override
    public int getExtraHeight(String insertion) {
        String[] parts = insertion.split("\\|\\|", -1);
        boolean saleActive = parts.length > 5 && Boolean.parseBoolean(parts[5]);
        return saleActive ? 35 : 25;
    }

    @Override
    public void render(GuiGraphics graphics, String insertion, int startX, int startY, int mouseX, int mouseY, float scale, TradeBookRenderContext context) {
        String[] parts = insertion.split("\\|\\|", -1);
        if (parts.length < 7) {
            return;
        }

        int rankIndex;
        int lifetimePurchases;
        double salePercent;
        try {
            rankIndex = Integer.parseInt(parts[1]);
            lifetimePurchases = Integer.parseInt(parts[3]);
            salePercent = Double.parseDouble(parts[6]);
        } catch (NumberFormatException e) {
            return;
        }

        String itemName = parts[2];
        String offerId = parts[4];
        boolean saleActive = Boolean.parseBoolean(parts[5]);

        boolean isTopThree = rankIndex < 3;
        String rankPrefix = switch (rankIndex) {
            case 0 -> "🥇";
            case 1 -> "🥈";
            case 2 -> "🥉";
            default -> (rankIndex + 1) + ".";
        };

        float rankScale = isTopThree ? 1.4f : 1.0f;
        graphics.pose().pushMatrix();
        int yOffset = isTopThree ? -2 : 0;
        graphics.pose().translate(startX, startY + yOffset);
        graphics.pose().scale(rankScale, rankScale);
        graphics.drawString(context.getFont(), rankPrefix, 0, 0, isTopThree ? 0xFFFFAA00 : 0xFFAA00AA, false);
        graphics.pose().popMatrix();

        int rankWidth = (int) (context.getFont().width(rankPrefix) * rankScale);
        int lineWidth = (int) (TradeBookLayoutUtils.TEXT_WIDTH / scale);

        Component salesComp = Component.translatable("gui.marketblocks.trade_book.marketplace.sales", lifetimePurchases);
        int salesWidth = context.getFont().width(salesComp);
        int rightX = startX + lineWidth - salesWidth;
        graphics.drawString(context.getFont(), salesComp.getVisualOrderText(), rightX, startY, 0xFF000000, false);

        int nameX = startX + rankWidth + 4;
        int maxNameWidth = rightX - nameX - 4;
        String truncatedItemName = TradeBookLayoutUtils.truncateByWidth(context.getFont(), itemName, maxNameWidth);
        graphics.drawString(context.getFont(), truncatedItemName, nameX, startY, isTopThree ? 0xFFFFAA00 : 0xFFAA00AA, false);

        var offer = context.getOffers().get(offerId);
        if (offer != null) {
            int offerWidth = 94;
            int centerX = startX + lineWidth / 2;
            int offerX = centerX - (int) ((offerWidth * 0.5f) / scale / 2);
            int offerY = startY + 16;

            graphics.pose().pushMatrix();
            float relScale = 0.5f / scale;
            graphics.pose().scale(relScale, relScale);
            TradeBookLayoutUtils.renderInlineOffer(graphics, offer, (int) (offerX / relScale), (int) (offerY / relScale), "OK", mouseX, mouseY, 0.5f, context);
            graphics.pose().popMatrix();

            if (saleActive) {
                String saleText = (salePercent < 0 ? "" : "+") + (int) salePercent + "%";
                Component saleComp = Component.translatable("gui.marketblocks.trade_book.marketplace.sale_active", saleText);
                int saleWidth = context.getFont().width(saleComp);
                graphics.drawString(context.getFont(), saleComp.getVisualOrderText(), centerX - saleWidth / 2, offerY + 14, 0xFF55FF55, false);
            }
        }

        int lineY = saleActive ? startY + 39 : startY + 28;
        if (lineY <= (int) (156 / scale)) {
            graphics.fill(startX, lineY, startX + lineWidth, lineY + 1, 0x33000000);
        }
    }
}
