package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.InteractiveZone;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import de.bigbull.marketblocks.feature.trader.network.TeleportRequestPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Renders an active Marketplace or Admin Shop sale entry inside the Trade Book.
 */
public class SaleEntryElement implements ITradeBookElement {

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("SALE_ENTRY||");
    }

    @Override
    public int getExtraHeight(String insertion) {
        return 36;
    }

    @Override
    public void render(GuiGraphics graphics, String insertion, int startX, int startY, int mouseX, int mouseY,
            float scale, TradeBookRenderContext context) {
        String[] parts = insertion.split("\\|\\|", -1);
        if (parts.length < 10) {
            return;
        }

        String sourceType = parts[1];
        boolean isShop = "SHOP".equals(sourceType);
        String titleFull = parts[2].isEmpty() && !isShop
                ? Component.translatable("gui.marketblocks.trade_book.sales.marketplace").getString()
                : parts[2];
        String percentText = parts[3];
        boolean isDiscount = Boolean.parseBoolean(parts[4]);
        String timeText = "PERMANENT".equals(parts[5])
                ? Component.translatable("gui.marketblocks.trade_book.sales.permanent").getString()
                : parts[5];
        String offerId = parts[6];
        String shopId = parts[7];
        String coordsText = parts[8];
        boolean canTeleport = Boolean.parseBoolean(parts[9]);

        int lineWidth = (int) (TradeBookLayoutUtils.TEXT_WIDTH / scale);
        int percentColor = isDiscount ? 0x008800 : 0xAA0000;
        int percentWidth = context.getFont().width(percentText);
        TradeBookLayoutUtils.drawRightAlignedString(graphics, context, percentText, startX, startY,
                lineWidth, percentColor, false);

        String prefix = isShop
                ? "★ "
                : Component.translatable("gui.marketblocks.trade_book.sales.market_tag").getString() + " ";
        int prefixColor = isShop ? 0xD48800 : 0x7722AA;
        graphics.drawString(context.getFont(), prefix, startX, startY, prefixColor, false);

        int prefixWidth = context.getFont().width(prefix);
        int titleX = startX + prefixWidth;
        int maxTitleWidth = Math.max(10, lineWidth - prefixWidth - percentWidth - 6);
        String title = TradeBookLayoutUtils.truncateByWidth(context.getFont(), titleFull, maxTitleWidth);
        graphics.drawString(context.getFont(), title, titleX, startY, 0x222222, false);

        if (!title.equals(titleFull)) {
            int titleW = context.getFont().width(title);
            context.addActiveZone(new InteractiveZone(
                    (int) (titleX * scale),
                    (int) (startY * scale),
                    (int) (titleW * scale),
                    Math.max(1, (int) (9 * scale)),
                    () -> {
                        context.setNextHoveredObject("sale_title_" + offerId);
                        context.addTooltip(() -> graphics.renderTooltip(context.getFont(),
                                Component.literal(titleFull), mouseX, mouseY));
                    }, null));
        }

        var offer = context.getOffers().get(offerId);
        if (offer != null) {
            TradeBookLayoutUtils.renderInlineOffer(graphics, offer, startX + 3, startY + 21, "OK",
                    mouseX, mouseY, scale, context);
        }

        int rightX = startX + 100;
        int rightMaxW = Math.max(10, lineWidth - 100);
        String displayTime = TradeBookLayoutUtils.truncateByWidth(context.getFont(), timeText, rightMaxW);
        graphics.drawString(context.getFont(), displayTime, rightX, startY + 14, 0x555555, false);

        if (isShop && !coordsText.isEmpty()) {
            int coordsY = startY + 25;
            String displayCoords = TradeBookLayoutUtils.truncateByWidth(context.getFont(), coordsText, rightMaxW);
            graphics.drawString(context.getFont(), displayCoords, rightX, coordsY,
                    canTeleport ? 0x5555FF : 0x555555, false);

            if (canTeleport && !shopId.isEmpty()) {
                int coordsW = context.getFont().width(displayCoords);
                context.addActiveZone(new InteractiveZone(
                        (int) (rightX * scale),
                        (int) (coordsY * scale),
                        (int) (coordsW * scale),
                        Math.max(1, (int) (9 * scale)),
                        () -> {
                            context.setNextHoveredObject("sale_tp_" + shopId);
                            context.addTooltip(() -> graphics.renderTooltip(context.getFont(),
                                    Component.translatable("gui.marketblocks.trade_book.active.hover_tp"),
                                    mouseX, mouseY));
                        },
                        () -> {
                            NetworkHandler.sendToServer(new TeleportRequestPacket(shopId));
                            Minecraft.getInstance().setScreen(null);
                        }));
            }
        }

        int lineY = startY + 41;
        if (lineY <= (int) (156 / scale)) {
            graphics.fill(startX, lineY, startX + lineWidth, lineY + 1, 0x33000000);
        }
    }
}
