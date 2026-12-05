package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.InteractiveZone;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.UUID;

/**
 * Renders a top seller leaderboard entry inside the Trade Book.
 */
public class TopSellerElement implements ITradeBookElement {

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("TOP_SELLER_ENTRY||");
    }

    @Override
    public int getExtraHeight(String insertion) {
        return 14;
    }

    @Override
    public void render(GuiGraphics graphics, String insertion, int startX, int startY, int mouseX, int mouseY, float scale, TradeBookRenderContext context) {
        String[] parts = insertion.split("\\|\\|", -1);
        if (parts.length < 5) {
            return;
        }

        int rankIndex;
        try {
            rankIndex = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return;
        }

        String playerNameFull = parts[2];
        String shops = parts[3];
        String sales = parts[4];
        UUID playerUuid = null;
        if (parts.length > 5 && !parts[5].isEmpty()) {
            try {
                playerUuid = UUID.fromString(parts[5]);
            } catch (IllegalArgumentException ignored) {
            }
        }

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
        graphics.drawString(context.getFont(), rankPrefix, 0, 0, isTopThree ? 0xFFFFAA00 : 0xFF0000AA, false);
        graphics.pose().popMatrix();

        int rankWidth = (int) (context.getFont().width(rankPrefix) * rankScale);
        TradeBookLayoutUtils.renderPlayerHead(graphics, playerUuid, playerNameFull, startX + rankWidth + 2, startY - 1, scale, 8, false);

        int lineWidth = (int) (TradeBookLayoutUtils.TEXT_WIDTH / scale);
        int rightMargin = startX + lineWidth;
        int salesWidth = context.getFont().width(sales);
        int salesX = rightMargin - salesWidth;
        graphics.drawString(context.getFont(), sales, salesX, startY, 0xFF555555, false);

        int salesIconWidth = 10;
        int salesIconX = salesX - salesIconWidth;
        TradeBookLayoutUtils.renderScaledIcon(graphics, new ItemStack(Items.EMERALD), salesIconX - 1, startY - 1, 0.5f / scale);

        int spacer = 5;
        int shopsWidth = context.getFont().width(shops);
        int shopsX = salesIconX - spacer - shopsWidth;
        graphics.drawString(context.getFont(), shops, shopsX, startY, 0xFF555555, false);

        int shopsIconWidth = 10;
        int shopsIconX = shopsX - shopsIconWidth;
        TradeBookLayoutUtils.renderScaledIcon(graphics, new ItemStack(RegistriesInit.TRADE_STAND_BLOCK.get()), shopsIconX - 1, startY - 1, 0.5f / scale);

        int nameX = startX + rankWidth + 14;
        int maxNameWidth = shopsIconX - nameX - 4;
        String displayName = TradeBookLayoutUtils.truncateByWidth(context.getFont(), playerNameFull, maxNameWidth);
        graphics.drawString(context.getFont(), displayName, nameX, startY, isTopThree ? 0xFFFFAA00 : 0xFF0000AA, false);

        if (!displayName.equals(playerNameFull)) {
            int nameWidth = context.getFont().width(displayName);
            context.addActiveZone(new InteractiveZone(
                    (int) (nameX * scale),
                    (int) (startY * scale),
                    (int) (nameWidth * scale),
                    Math.max(1, (int) (9 * scale)),
                    () -> {
                        context.setNextHoveredObject("seller_name_" + playerNameFull + "_" + rankIndex);
                        context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(),
                                Component.literal(playerNameFull), mouseX, mouseY));
                    }, null));
        }

        Component statsComp = Component.translatable("gui.marketblocks.trade_book.shops.player_stats", shops, sales);
        double scaledMouseX = mouseX / scale;
        double scaledMouseY = mouseY / scale;
        if (scaledMouseX >= shopsIconX && scaledMouseX <= rightMargin && scaledMouseY >= startY && scaledMouseY <= startY + 12) {
            context.setNextHoveredObject("stats_" + playerNameFull);
            context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), statsComp, mouseX, mouseY));
        }

        int lineY = startY + 12;
        if (lineY <= (int) (156 / scale)) {
            graphics.fill(startX, lineY, startX + lineWidth, lineY + 1, 0x33000000);
        }
    }
}
