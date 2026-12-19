package de.bigbull.marketblocks.client.gui;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceRuntimeMath;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Renders compact price-factor badges and vertical limit/restock bars next to an offer result slot.
 */
public final class OfferEconomyOverlayRenderer {
    public static final int BAR_WIDTH = 7;
    public static final int RESTOCK_BAR_WIDTH = 4;
    public static final int BAR_HEIGHT = 26;
    public static final int BAR_GAP = 2;
    public static final int RESTOCK_GAP = 1;

    private static final int BEVEL_DARK = 0xFF373737;
    private static final int BEVEL_CORNER = 0xFF8B8B8B;
    private static final int BEVEL_LIGHT = 0xFFFFFFFF;
    private static final int TRACK_BG = 0xFF1A1A1A;
    private static final int BADGE_BG = 0xFF222222;
    private static final int BADGE_HEIGHT = 10;

    private static final int DAILY_FILL = 0xFF2DAFEB;
    private static final int DAILY_HIGHLIGHT = 0xFF6EDCFF;
    private static final int STOCK_FILL = 0xFFEB9114;
    private static final int STOCK_HIGHLIGHT = 0xFFFFC34B;
    private static final int RESTOCK_FILL = 0xFF3BD449;
    private static final int RESTOCK_HIGHLIGHT = 0xFF7CFF8A;

    private static final Identifier SALE_TAG_ICON =
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/sale_tag.png");
    private static final int SALE_ICON_SIZE = 6;
    private static final int SALE_BORDER = 0xFFE0A422;
    private static final int SALE_BG = 0xFF2A2112;
    private static final int SALE_DISCOUNT_TEXT = 0xFF55FF55;
    private static final int SALE_MARKUP_TEXT = 0xFFFF5555;
    private static final ThreadLocal<DecimalFormat> SALE_PERCENT_FORMAT =
            ThreadLocal.withInitial(() -> new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    private OfferEconomyOverlayRenderer() {
    }

    public record HoverRegion(int x, int y, int width, int height, List<Component> tooltipLines) {
        public HoverRegion(int x, int y, int width, int height, Component tooltip) {
            this(x, y, width, height, List.of(tooltip));
        }

        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public record RenderInput(
            int priceBadgeCenterX,
            int priceBadgeY,
            int barsStartX,
            int barsY,
            boolean showPriceFactor,
            boolean showLimitBars,
            boolean hasPricing,
            double priceMultiplier,
            Optional<Integer> remainingDaily,
            Optional<Integer> maxDaily,
            boolean globalDailyLimit,
            Optional<Integer> remainingStock,
            Optional<Integer> maxStock,
            Optional<Integer> remainingRestockSeconds,
            Optional<Integer> maxRestockSeconds,
            boolean saleActive,
            Optional<Double> salePercent,
            Optional<Integer> saleSecondsRemaining) {
    }

    public static void render(GuiGraphicsExtractor graphics, Font font, RenderInput input, List<HoverRegion> hoverRegions) {
        hoverRegions.clear();

        if (input.showPriceFactor() && (input.saleActive() || input.hasPricing() || Math.abs(input.priceMultiplier() - 1.0d) >= 0.01d)) {
            if (input.saleActive() && input.salePercent().isPresent()) {
                renderSaleBadge(graphics, font, input.priceBadgeCenterX(), input.priceBadgeY(),
                        input.salePercent().get(), input.priceMultiplier(), input.saleSecondsRemaining(), hoverRegions);
            } else {
                renderPriceBadge(graphics, font, input.priceBadgeCenterX(), input.priceBadgeY(), input.priceMultiplier(), hoverRegions);
            }
        }

        if (!input.showLimitBars()) {
            return;
        }

        int cursorX = input.barsStartX();
        int barsY = input.barsY();

        if (input.remainingDaily().isPresent() && input.maxDaily().isPresent() && input.maxDaily().get() > 0) {
            int remaining = Math.max(0, input.remainingDaily().get());
            int max = input.maxDaily().get();
            double ratio = Mth.clamp(remaining / (double) max, 0.0d, 1.0d);
            drawVerticalBar(graphics, cursorX, barsY, BAR_WIDTH, BAR_HEIGHT, ratio, DAILY_FILL, DAILY_HIGHLIGHT);
            Component tooltip = Component.translatable(
                    input.globalDailyLimit()
                            ? "gui.marketblocks.economy.tooltip.daily_global"
                            : "gui.marketblocks.economy.tooltip.daily",
                    remaining, max);
            hoverRegions.add(new HoverRegion(cursorX, barsY, BAR_WIDTH, BAR_HEIGHT, tooltip));
            cursorX += BAR_WIDTH + BAR_GAP;
        }

        if (input.remainingStock().isPresent() && input.maxStock().isPresent() && input.maxStock().get() > 0) {
            int remaining = Math.max(0, input.remainingStock().get());
            int max = input.maxStock().get();
            double ratio = Mth.clamp(remaining / (double) max, 0.0d, 1.0d);
            drawVerticalBar(graphics, cursorX, barsY, BAR_WIDTH, BAR_HEIGHT, ratio, STOCK_FILL, STOCK_HIGHLIGHT);
            hoverRegions.add(new HoverRegion(cursorX, barsY, BAR_WIDTH, BAR_HEIGHT,
                    Component.translatable("gui.marketblocks.economy.tooltip.stock", remaining, max)));
            cursorX += BAR_WIDTH;

            if (remaining < max
                    && input.remainingRestockSeconds().isPresent()
                    && input.maxRestockSeconds().isPresent()
                    && input.remainingRestockSeconds().get() > 0
                    && input.maxRestockSeconds().get() > 0) {
                int remSec = input.remainingRestockSeconds().get();
                int maxSec = input.maxRestockSeconds().get();
                double progress = Mth.clamp((maxSec - remSec) / (double) maxSec, 0.0d, 1.0d);
                int restockX = cursorX + RESTOCK_GAP;
                drawVerticalBar(graphics, restockX, barsY, RESTOCK_BAR_WIDTH, BAR_HEIGHT, progress, RESTOCK_FILL,
                        RESTOCK_HIGHLIGHT);
                hoverRegions.add(new HoverRegion(restockX, barsY, RESTOCK_BAR_WIDTH, BAR_HEIGHT,
                        Component.translatable("gui.marketblocks.economy.tooltip.restock",
                                MarketplaceRuntimeMath.formatSecondsAsTimer(remSec))));
            }
        }
    }

    public static boolean renderTooltip(GuiGraphicsExtractor graphics, Font font, List<HoverRegion> hoverRegions, int mouseX,
            int mouseY) {
        for (HoverRegion region : hoverRegions) {
            if (region.contains(mouseX, mouseY)) {
                graphics.setTooltipForNextFrame(font, region.tooltipLines(), Optional.empty(), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    private static void renderSaleBadge(GuiGraphicsExtractor graphics, Font font, int centerX, int y, double salePercent,
            double multiplier, Optional<Integer> saleSecondsRemaining, List<HoverRegion> hoverRegions) {
        String tooltipPercentText = formatSalePercent(salePercent);
        String badgeText = formatSaleBadgeText(salePercent);
        Component text = GuiConstants.compact(badgeText);
        // font.width already includes 1px trailing spacing, giving balanced 1px inner padding on both sides.
        int boxW = Math.max(26, 10 + font.width(text));
        int x = centerX - (boxW / 2);
        int textColor = salePercent < -0.005d ? SALE_DISCOUNT_TEXT : (salePercent > 0.005d ? SALE_MARKUP_TEXT : 0xFFE0E0E0);

        graphics.fill(x, y, x + boxW, y + BADGE_HEIGHT, SALE_BORDER);
        graphics.fill(x + 1, y + 1, x + boxW - 1, y + BADGE_HEIGHT - 1, SALE_BG);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SALE_TAG_ICON, x + 2, y + 2, 0.0f, 0.0f, SALE_ICON_SIZE, SALE_ICON_SIZE, SALE_ICON_SIZE, SALE_ICON_SIZE);
        graphics.text(font, text, x + 9, y + 1, textColor, false);

        List<Component> tooltipLines = new ArrayList<>(3);
        ChatFormatting percentFormatting = salePercent < -0.005d ? ChatFormatting.GREEN
                : (salePercent > 0.005d ? ChatFormatting.RED : ChatFormatting.WHITE);
        tooltipLines.add(Component.translatable("gui.marketblocks.economy.tooltip.sale",
                Component.literal(tooltipPercentText).withStyle(percentFormatting)).withStyle(ChatFormatting.GOLD));
        Component durationText = saleSecondsRemaining.isPresent()
                ? Component.literal(formatSaleDuration(saleSecondsRemaining.get()))
                : Component.translatable("gui.marketblocks.trade_book.sales.permanent");
        tooltipLines.add(Component.translatable("gui.marketblocks.trade_book.sales.hover_time", durationText)
                .withStyle(ChatFormatting.GRAY));
        tooltipLines.add(Component.translatable("gui.marketblocks.economy.tooltip.price",
                String.format(Locale.ROOT, "%.2f", multiplier)).withStyle(ChatFormatting.DARK_GRAY));

        hoverRegions.add(new HoverRegion(x, y, boxW, BADGE_HEIGHT, tooltipLines));
    }

    private static String formatSaleBadgeText(double percent) {
        double normalized = Math.abs(percent) < 0.05d ? 0.0d : percent;
        long rounded = Math.round(normalized);
        return (rounded > 0L ? "+" : "") + rounded + "%";
    }

    private static String formatSalePercent(double percent) {
        double normalized = Math.abs(percent) < 0.05d ? 0.0d : percent;
        String formatted = SALE_PERCENT_FORMAT.get().format(normalized);
        return (normalized > 0.0d ? "+" : "") + formatted + "%";
    }

    private static String formatSaleDuration(int totalSeconds) {
        int safe = Math.max(0, totalSeconds);
        if (safe < 60) {
            return safe + "s";
        }
        int minutes = safe / 60;
        int remSeconds = safe % 60;
        if (minutes < 60) {
            return remSeconds > 0 ? minutes + "m " + remSeconds + "s" : minutes + "m";
        }
        int hours = minutes / 60;
        int remMinutes = minutes % 60;
        if (hours < 24) {
            return remMinutes > 0 ? hours + "h " + remMinutes + "m" : hours + "h";
        }
        int days = hours / 24;
        int remHours = hours % 24;
        return remHours > 0 ? days + "d " + remHours + "h" : days + "d";
    }

    private static void renderPriceBadge(GuiGraphicsExtractor graphics, Font font, int centerX, int y, double multiplier,
            List<HoverRegion> hoverRegions) {
        String formatted = String.format(Locale.ROOT, "%.2f", multiplier);
        Component text = GuiConstants.compact(Component.translatable(
                "gui.marketblocks.marketplace.status.price_short", formatted));
        int boxW = Math.max(24, font.width(text) + 5);
        int x = centerX - (boxW / 2);
        int textColor = multiplier > 1.005d ? 0xFFBA370F : (multiplier < 0.995d ? 0xFF55FF55 : 0xFFE0E0E0);

        graphics.fill(x, y, x + boxW, y + BADGE_HEIGHT, BEVEL_DARK);
        graphics.fill(x + 1, y + 1, x + boxW - 1, y + BADGE_HEIGHT - 1, BADGE_BG);
        graphics.text(font, text, x + 3, y + 1, textColor, false);

        hoverRegions.add(new HoverRegion(x, y, boxW, BADGE_HEIGHT,
                Component.translatable("gui.marketblocks.economy.tooltip.price", formatted)));
    }

    private static void drawVerticalBar(GuiGraphicsExtractor graphics, int x, int y, int w, int h, double ratio, int fillColor,
            int highlightColor) {
        graphics.fill(x, y, x + w - 1, y + 1, BEVEL_DARK);
        graphics.fill(x, y, x + 1, y + h - 1, BEVEL_DARK);
        graphics.fill(x + w - 1, y, x + w, y + 1, BEVEL_CORNER);
        graphics.fill(x, y + h - 1, x + 1, y + h, BEVEL_CORNER);
        graphics.fill(x + 1, y + h - 1, x + w, y + h, BEVEL_LIGHT);
        graphics.fill(x + w - 1, y + 1, x + w, y + h, BEVEL_LIGHT);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, TRACK_BG);

        int innerW = w - 2;
        int innerH = h - 2;
        int fillH = ratio <= 0.0d ? 0 : Math.max(1, (int) Math.round(innerH * ratio));
        if (fillH > 0) {
            int fillY = y + 1 + (innerH - fillH);
            graphics.fill(x + 1, fillY, x + 1 + innerW, fillY + fillH, fillColor);
            if (innerW >= 2) {
                graphics.fill(x + 1, fillY, x + 2, fillY + fillH, highlightColor);
            }
        }
    }
}
