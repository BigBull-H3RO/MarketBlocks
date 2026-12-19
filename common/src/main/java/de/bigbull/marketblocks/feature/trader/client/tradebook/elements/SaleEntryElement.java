package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.network.MarketplaceOpenRequestPacket;
import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.InteractiveZone;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import de.bigbull.marketblocks.feature.trader.network.TeleportRequestPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Renders an active Marketplace or Admin Shop sale entry inside the Trade Book.
 */
public class SaleEntryElement implements ITradeBookElement {

    public static boolean isExpired(String insertion, long elapsedSeconds) {
        if (insertion == null || !insertion.startsWith("SALE_ENTRY||")) {
            return false;
        }
        String[] parts = insertion.split("\\|\\|", -1);
        if (parts.length <= 5) {
            return false;
        }
        long initialSeconds = parseInitialSeconds(parts[5]);
        return initialSeconds > 0L && elapsedSeconds >= initialSeconds;
    }

    private static long parseInitialSeconds(String raw) {
        if (raw == null || raw.isEmpty() || "PERMANENT".equals(raw)) {
            return -1L;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    private static String formatRemainingSeconds(long totalSeconds) {
        if (totalSeconds < 60L) {
            return Math.max(0L, totalSeconds) + "s";
        }
        long minutes = totalSeconds / 60L;
        if (minutes < 60L) {
            return minutes + "m";
        }
        long hours = minutes / 60L;
        long remMinutes = minutes % 60L;
        if (hours < 24L) {
            return remMinutes > 0 ? hours + "h " + remMinutes + "m" : hours + "h";
        }
        long days = hours / 24L;
        long remHours = hours % 24L;
        return remHours > 0 ? days + "d " + remHours + "h" : days + "d";
    }

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("SALE_ENTRY||");
    }

    @Override
    public int getExtraHeight(String insertion) {
        return 38;
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, String insertion, int startX, int startY, int mouseX, int mouseY,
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
        long initialSeconds = parseInitialSeconds(parts[5]);
        String timeText;
        if (initialSeconds < 0L) {
            timeText = Component.translatable("gui.marketblocks.trade_book.sales.permanent").getString();
        } else {
            long remaining = Math.max(0L, initialSeconds - context.getElapsedSeconds());
            timeText = formatRemainingSeconds(remaining);
        }
        String offerId = parts[6];
        String shopId = parts[7];
        String coordsText = parts[8];
        boolean canTeleport = Boolean.parseBoolean(parts[9]);
        String slotNumber = parts.length > 10 ? parts[10] : "";
        UUID marketOfferUuid = null;
        if (!isShop && parts.length > 11 && !parts[11].isEmpty()) {
            try {
                marketOfferUuid = UUID.fromString(parts[11]);
            } catch (IllegalArgumentException ignored) {
            }
        }

        int lineWidth = (int) (TradeBookLayoutUtils.TEXT_WIDTH / scale);

        String tagText = isShop
                ? Component.translatable("gui.marketblocks.trade_book.sales.shop_tag").getString()
                : Component.translatable("gui.marketblocks.trade_book.sales.market_tag").getString();
        int tagColor = isShop ? 0xFFD48800 : 0xFF7722AA;
        graphics.text(context.getFont(), tagText, startX, startY, tagColor, false);

        int tagWidth = context.getFont().width(tagText);
        List<Component> tagTooltip = new ArrayList<>();
        Runnable onTagClick = null;
        if (isShop) {
            tagTooltip.add(Component.literal(titleFull).withStyle(ChatFormatting.GOLD));
            if (!coordsText.isEmpty()) {
                tagTooltip.add(Component.literal(coordsText).withStyle(ChatFormatting.GRAY));
            }
            if (canTeleport && !shopId.isEmpty()) {
                tagTooltip.add(Component.translatable("gui.marketblocks.trade_book.active.hover_tp")
                        .withStyle(ChatFormatting.BLUE));
                onTagClick = () -> {
                    NetworkHandler.sendToServer(new TeleportRequestPacket(shopId));
                    Minecraft.getInstance().gui.setScreen(null);
                };
            }
        } else {
            if (!slotNumber.isEmpty()) {
                tagTooltip.add(Component.translatable("gui.marketblocks.trade_book.sales.hover_market",
                        titleFull, slotNumber).withStyle(ChatFormatting.LIGHT_PURPLE));
            } else {
                tagTooltip.add(Component.literal(titleFull).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            tagTooltip.add(Component.translatable("gui.marketblocks.trade_book.sales.hover_open_market")
                    .withStyle(ChatFormatting.BLUE));
            final UUID targetUuid = marketOfferUuid;
            onTagClick = () -> {
                if (targetUuid != null) {
                    MarketplaceClientState.setPendingFocusOffer(targetUuid);
                }
                NetworkHandler.sendToServer(new MarketplaceOpenRequestPacket());
                Minecraft.getInstance().gui.setScreen(null);
            };
        }

        context.addActiveZone(new InteractiveZone(
                (int) (startX * scale),
                (int) (startY * scale),
                (int) (tagWidth * scale),
                Math.max(1, (int) (9 * scale)),
                () -> {
                    context.setNextHoveredObject("sale_tag_" + offerId);
                    context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), tagTooltip, Optional.empty(), mouseX, mouseY));
                },
                onTagClick));

        int percentColor = isDiscount ? 0xFF008800 : 0xFFAA0000;
        int percentWidth = context.getFont().width(percentText);
        int percentX = startX + lineWidth - percentWidth;
        graphics.text(context.getFont(), percentText, percentX, startY, percentColor, false);

        if (!timeText.isEmpty()) {
            Component timeTooltip = Component.translatable("gui.marketblocks.trade_book.sales.hover_time", timeText)
                    .withStyle(ChatFormatting.GRAY);
            context.addActiveZone(new InteractiveZone(
                    (int) (percentX * scale),
                    (int) (startY * scale),
                    (int) (percentWidth * scale),
                    Math.max(1, (int) (9 * scale)),
                    () -> {
                        context.setNextHoveredObject("sale_time_" + offerId);
                        context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), timeTooltip, mouseX, mouseY));
                    },
                    null));
        }

        var offer = context.getOffers().get(offerId);
        if (offer != null) {
            int offerX = startX + Math.max(0, (lineWidth - 96) / 2) + 3;
            TradeBookLayoutUtils.renderInlineOffer(graphics, offer, offerX, startY + 22, "OK",
                    mouseX, mouseY, scale, context);
        }

        int lineY = startY + 42;
        if (lineY <= (int) (156 / scale)) {
            graphics.fill(startX, lineY, startX + lineWidth, lineY + 1, 0x33000000);
        }
    }
}
