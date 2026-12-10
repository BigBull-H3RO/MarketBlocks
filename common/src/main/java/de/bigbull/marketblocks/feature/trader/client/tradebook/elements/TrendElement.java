package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.InteractiveZone;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Renders an NPC economy demand trend row inside the Trade Book.
 */
public class TrendElement implements ITradeBookElement {

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("TREND_ENTRY||");
    }

    @Override
    public int getExtraHeight(String insertion) {
        return 12;
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, String insertion, int startX, int startY, int mouseX, int mouseY, float scale, TradeBookRenderContext context) {
        String[] parts = insertion.split("\\|\\|", -1);
        if (parts.length < 7) {
            return;
        }

        int color;
        try {
            Integer.parseInt(parts[3]);
            color = Integer.parseInt(parts[4]);
        } catch (NumberFormatException e) {
            return;
        }

        String sign = parts[1];
        String itemName = parts[2];
        String percentText = parts[3] + "%";
        color = (color & 0xFF000000) == 0 ? (0xFF000000 | color) : color;
        String baseValText = parts[5];
        String currentValText = parts[6];

        graphics.text(context.getFont(), sign, startX, startY, color, false);

        int lineWidth = (int) (TradeBookLayoutUtils.TEXT_WIDTH / scale);
        int percentWidth = context.getFont().width(percentText);
        int rightX = startX + lineWidth - percentWidth;
        int maxNameWidth = rightX - (startX + 10) - 6;
        String truncatedName = TradeBookLayoutUtils.truncateByWidth(context.getFont(), itemName, maxNameWidth);
        graphics.text(context.getFont(), truncatedName + ":", startX + 10, startY, 0xFF000000, false);
        graphics.text(context.getFont(), percentText, rightX, startY, color, false);

        int scaledX = (int) (startX * scale);
        int scaledY = (int) (startY * scale);
        int scaledW = (int) (lineWidth * scale);
        int scaledH = Math.max(1, (int) (9 * scale));
        context.addActiveZone(new InteractiveZone(scaledX, scaledY, scaledW, scaledH, () -> {
            context.setNextHoveredObject("trend_" + itemName + "_" + startY);
            Component tooltip = Component.translatable("gui.marketblocks.trade_book.trends.hover",
                    baseValText, currentValText);
            List<Component> lines = Arrays.stream(tooltip.getString().split("\n", -1))
                    .<Component>map(Component::literal)
                    .toList();
            context.addTooltip(() -> graphics.setComponentTooltipForNextFrame(context.getFont(), lines, mouseX, mouseY));
        }, null));
    }
}
