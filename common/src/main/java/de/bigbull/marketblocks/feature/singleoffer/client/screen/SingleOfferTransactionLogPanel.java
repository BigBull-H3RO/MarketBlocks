package de.bigbull.marketblocks.feature.singleoffer.client.screen;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.OfferTemplateButton;
import de.bigbull.marketblocks.feature.log.TransactionLogEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.util.List;

/**
 * Scrollable transaction log panel rendered in the shop log tab.
 */
public class SingleOfferTransactionLogPanel {
    private static final Identifier TRADE_ARROW_ICON = Identifier
            .fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/trade_arrow.png");
    private static final Identifier MOVE_RIGHT_MINI_ICON = Identifier
            .fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/move_right_mini.png");
    private static final Identifier MOVE_DOWN_MINI_ICON = Identifier
            .fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/move_down_mini.png");

    private static final Identifier SCROLLER_SPRITE = Identifier
            .withDefaultNamespace("container/villager/scroller");
    private static final Identifier SCROLLER_DISABLED_SPRITE = Identifier
            .withDefaultNamespace("container/villager/scroller_disabled");

    private static final int CONTAINER_X_OFFSET = 7;
    private static final int CONTAINER_Y_OFFSET = 19;
    private static final int CONTAINER_WIDTH = 162;
    private static final int CONTAINER_HEIGHT = 120;

    private static final int SCROLLER_TRACK_X_OFFSET = 162;
    private static final int SCROLLER_WIDTH = 6;
    private static final int SCROLLER_HEIGHT = 27;

    private static final int ROW_X_OFFSET = 8;
    private static final int ROW_WIDTH = 153;
    private static final int ROW_HEIGHT_COLLAPSED = 20;
    private static final int ROW_HEIGHT_EXPANDED = 44;

    private int scrollPixelOffset = 0;
    private int expandedLogIndex = -1;
    private boolean isDragging = false;

    public void reset() {
        scrollPixelOffset = 0;
        expandedLogIndex = -1;
        isDragging = false;
    }

    public void renderBackground(GuiGraphics graphics, Font font, int leftPos, int topPos, int mouseX, int mouseY,
            List<TransactionLogEntry> entries, boolean isLoaded) {
        int containerX = leftPos + CONTAINER_X_OFFSET;
        int containerY = topPos + CONTAINER_Y_OFFSET;

        ShopUiHelper.drawInsetBox(graphics, containerX, containerY, CONTAINER_WIDTH, CONTAINER_HEIGHT, 0xFF1B1B1B, 0xFF373737);

        int trackX = leftPos + SCROLLER_TRACK_X_OFFSET;
        int trackY = containerY + 1;
        int trackH = CONTAINER_HEIGHT - 2;
        graphics.fill(trackX - 1, trackY, trackX, trackY + trackH, 0xFF373737);
        graphics.fill(trackX, trackY, trackX + SCROLLER_WIDTH, trackY + trackH, 0xFF141414);

        int maxScroll = isLoaded ? getMaxScroll(entries) : 0;
        scrollPixelOffset = Mth.clamp(scrollPixelOffset, 0, maxScroll);

        if (maxScroll > 0) {
            int travel = Math.max(1, trackH - SCROLLER_HEIGHT);
            float progress = (float) scrollPixelOffset / (float) maxScroll;
            int knobY = trackY + (int) (progress * travel);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER_SPRITE, trackX, knobY, SCROLLER_WIDTH, SCROLLER_HEIGHT);
        } else {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER_DISABLED_SPRITE, trackX, trackY, SCROLLER_WIDTH, SCROLLER_HEIGHT);
        }

        if (!isLoaded) {
            renderCenteredMessage(graphics, font, containerX, containerY, trackX,
                    Component.translatable("gui.marketblocks.log.loading"));
            return;
        }
        if (entries.isEmpty()) {
            renderCenteredMessage(graphics, font, containerX, containerY, trackX,
                    Component.translatable("gui.marketblocks.log.empty"));
            return;
        }

        int rowAreaX = leftPos + ROW_X_OFFSET;
        int rowAreaY = containerY + 1;
        int rowAreaH = CONTAINER_HEIGHT - 2;
        long nowEpochSecond = Instant.now().getEpochSecond();

        graphics.enableScissor(rowAreaX, rowAreaY, rowAreaX + ROW_WIDTH, rowAreaY + rowAreaH);

        int currentY = rowAreaY - scrollPixelOffset;
        for (int i = 0; i < entries.size(); i++) {
            boolean isExpanded = (i == expandedLogIndex);
            int rowHeight = isExpanded ? ROW_HEIGHT_EXPANDED : ROW_HEIGHT_COLLAPSED;

            if (currentY + rowHeight > rowAreaY && currentY < rowAreaY + rowAreaH) {
                renderLogRow(graphics, font, entries.get(i), rowAreaX, currentY, i, isExpanded, mouseX, mouseY,
                        rowAreaY, rowAreaH, nowEpochSecond);
            }
            currentY += rowHeight;
        }

        graphics.disableScissor();
    }

    private void renderCenteredMessage(GuiGraphics graphics, Font font, int containerX, int containerY, int trackX,
            Component message) {
        int contentW = (trackX - 1) - (containerX + 1);
        int maxTextW = Math.max(10, contentW - 8);
        List<FormattedCharSequence> lines = font.split(message, maxTextW);
        int lineHeight = font.lineHeight;
        int lineSpacing = 2;
        int totalH = lines.size() * lineHeight + Math.max(0, lines.size() - 1) * lineSpacing;
        int startY = containerY + (CONTAINER_HEIGHT - totalH) / 2;
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            int lw = font.width(line);
            int textX = containerX + 1 + Math.max(0, (contentW - lw) / 2);
            int textY = startY + i * (lineHeight + lineSpacing);
            graphics.drawString(font, line, textX, textY, 0xFF808080, false);
        }
    }

    private void renderLogRow(GuiGraphics graphics, Font font, TransactionLogEntry entry, int x, int y, int index,
            boolean isExpanded, int mouseX, int mouseY, int clipTop, int clipHeight, long nowEpochSecond) {
        int rowHeight = isExpanded ? ROW_HEIGHT_EXPANDED : ROW_HEIGHT_COLLAPSED;
        boolean rowHovered = mouseX >= x && mouseX < x + ROW_WIDTH && mouseY >= y && mouseY < y + rowHeight
                && mouseY >= clipTop && mouseY < clipTop + clipHeight;

        int rowBg = rowHovered ? 0xFF2A2A2A : ((index % 2 == 1) ? 0xFF242424 : 0xFF1E1E1E);
        graphics.fill(x, y, x + ROW_WIDTH, y + rowHeight, rowBg);
        graphics.fill(x, y + rowHeight - 1, x + ROW_WIDTH, y + rowHeight, 0xFF2D2D2D);

        int textY = y + 6;
        int headX = x + 4;
        ShopUiHelper.renderPlayerHead(graphics, entry.buyerUuid(), entry.buyerName(), headX, y + 6);

        Identifier expandIcon = isExpanded ? MOVE_DOWN_MINI_ICON : MOVE_RIGHT_MINI_ICON;
        int expandX = x + ROW_WIDTH - 14;
        graphics.blit(RenderPipelines.GUI_TEXTURED, expandIcon, expandX, y + 4, 0.0F, 0.0F, 12, 12, 18, 18, 18, 18);

        Component timeText = formatRelativeTime(nowEpochSecond, entry.epochSecond());
        int timeX = expandX - 4 - font.width(timeText);
        graphics.drawString(font, timeText, timeX, textY, 0xFF888888, false);

        int nameX = headX + 12;
        String rawName = entry.buyerName().isBlank() ? "Unknown" : entry.buyerName();
        String buyerName = ShopUiHelper.truncate(font, rawName, timeX - nameX - 4);
        graphics.drawString(font, buyerName, nameX, textY, rowHovered ? 0xFFFFFFFF : 0xFFE0E0E0, false);

        if (isExpanded) {
            int offerFrameW = 88;
            int offerFrameH = 20;
            int offerFrameX = x + ROW_WIDTH - 4 - offerFrameW;
            int offerFrameY = y + 20;

            ShopUiHelper.drawInsetBox(graphics, offerFrameX, offerFrameY, offerFrameW, offerFrameH, 0xFF141414, 0xFF282828);

            int itemY = offerFrameY + 2;
            int arrowY = offerFrameY + 6;

            ItemStack paid1 = entry.paidStacks().size() > 0 ? entry.paidStacks().get(0) : ItemStack.EMPTY;
            ItemStack paid2 = entry.paidStacks().size() > 1 ? entry.paidStacks().get(1) : ItemStack.EMPTY;
            ItemStack bought = entry.boughtStacks().isEmpty() ? ItemStack.EMPTY : entry.boughtStacks().get(0);

            int slot1X = offerFrameX + OfferTemplateButton.PAYMENT_1_X_OFFSET;
            int slot2X = offerFrameX + OfferTemplateButton.PAYMENT_2_X_OFFSET;
            int arrowX = offerFrameX + OfferTemplateButton.ARROW_X_OFFSET;
            int boughtX = offerFrameX + OfferTemplateButton.RESULT_X_OFFSET;

            if (entry.aggregationCount() > 1) {
                String repeatLabel = "x" + entry.aggregationCount();
                int repW = font.width(repeatLabel);
                int repX = offerFrameX - 8 - repW;
                int repY = offerFrameY + (offerFrameH - font.lineHeight) / 2 + 1;
                graphics.drawString(font, repeatLabel, repX, repY, 0xFFFFAA00, false);
            }

            if (!paid1.isEmpty()) {
                graphics.renderItem(paid1, slot1X, itemY);
                graphics.renderItemDecorations(font, paid1, slot1X, itemY);
            }
            if (!paid2.isEmpty()) {
                graphics.renderItem(paid2, slot2X, itemY);
                graphics.renderItemDecorations(font, paid2, slot2X, itemY);
            }
            if (paid1.isEmpty() && paid2.isEmpty()) {
                graphics.drawString(font, Component.translatable("gui.marketblocks.log.none"),
                        slot1X, itemY + 4, 0xFF666666, false);
            }

            graphics.blit(RenderPipelines.GUI_TEXTURED, TRADE_ARROW_ICON, arrowX, arrowY, 0.0F, 0.0F, 10, 9, 10, 9);

            if (!bought.isEmpty()) {
                graphics.renderItem(bought, boughtX, itemY);
                graphics.renderItemDecorations(font, bought, boughtX, itemY);
            }
        }
    }

    public void renderHoverTooltip(GuiGraphics graphics, Font font, int leftPos, int topPos, int mouseX, int mouseY,
            List<TransactionLogEntry> entries) {
        if (expandedLogIndex < 0 || expandedLogIndex >= entries.size()) {
            return;
        }

        int rowAreaY = topPos + CONTAINER_Y_OFFSET + 1;
        int rowAreaH = CONTAINER_HEIGHT - 2;

        int currentY = rowAreaY - scrollPixelOffset;
        for (int i = 0; i < expandedLogIndex; i++) {
            currentY += ROW_HEIGHT_COLLAPSED;
        }

        int offerFrameW = 88;
        int offerFrameX = leftPos + ROW_X_OFFSET + ROW_WIDTH - 4 - offerFrameW;
        int offerFrameY = currentY + 20;
        int itemY = offerFrameY + 2;

        if (mouseY < rowAreaY || mouseY >= rowAreaY + rowAreaH || mouseY < itemY || mouseY >= itemY + 16) {
            return;
        }

        int slot1X = offerFrameX + OfferTemplateButton.PAYMENT_1_X_OFFSET;
        int slot2X = offerFrameX + OfferTemplateButton.PAYMENT_2_X_OFFSET;
        int boughtX = offerFrameX + OfferTemplateButton.RESULT_X_OFFSET;

        TransactionLogEntry entry = entries.get(expandedLogIndex);

        if (entry.paidStacks().size() > 0) {
            ItemStack paid1 = entry.paidStacks().get(0);
            if (!paid1.isEmpty() && mouseX >= slot1X && mouseX < slot1X + 16) {
                graphics.setTooltipForNextFrame(font, paid1, mouseX, mouseY);
                return;
            }
        }
        if (entry.paidStacks().size() > 1) {
            ItemStack paid2 = entry.paidStacks().get(1);
            if (!paid2.isEmpty() && mouseX >= slot2X && mouseX < slot2X + 16) {
                graphics.setTooltipForNextFrame(font, paid2, mouseX, mouseY);
                return;
            }
        }
        if (!entry.boughtStacks().isEmpty()) {
            ItemStack bought = entry.boughtStacks().get(0);
            if (!bought.isEmpty() && mouseX >= boughtX && mouseX < boughtX + 16) {
                graphics.setTooltipForNextFrame(font, bought, mouseX, mouseY);
                return;
            }
        }

        if (entry.aggregationCount() > 1) {
            String repeatLabel = "x" + entry.aggregationCount();
            int repW = font.width(repeatLabel);
            int repX = offerFrameX - 8 - repW;
            if (mouseX >= repX && mouseX < repX + repW) {
                graphics.setTooltipForNextFrame(font, Component.translatable("gui.marketblocks.log.repeat_tooltip",
                        entry.aggregationCount()), mouseX, mouseY);
            }
        }
    }

    public boolean onMouseClicked(double mouseX, double mouseY, int leftPos, int topPos,
            List<TransactionLogEntry> entries) {
        int trackX = leftPos + SCROLLER_TRACK_X_OFFSET;
        int trackY = topPos + CONTAINER_Y_OFFSET + 1;
        int trackH = CONTAINER_HEIGHT - 2;
        int maxScroll = getMaxScroll(entries);

        if (maxScroll > 0 && mouseX >= trackX && mouseX <= trackX + SCROLLER_WIDTH
                && mouseY >= trackY && mouseY <= trackY + trackH) {
            isDragging = true;
            updateScrollFromMouseY(mouseY, trackY, trackH, maxScroll);
            return true;
        }

        int rowAreaX = leftPos + ROW_X_OFFSET;
        int rowAreaY = topPos + CONTAINER_Y_OFFSET + 1;
        int rowAreaH = CONTAINER_HEIGHT - 2;

        if (mouseX >= rowAreaX && mouseX < rowAreaX + ROW_WIDTH
                && mouseY >= rowAreaY && mouseY < rowAreaY + rowAreaH) {
            int currentY = rowAreaY - scrollPixelOffset;
            for (int i = 0; i < entries.size(); i++) {
                int rowHeight = (i == expandedLogIndex) ? ROW_HEIGHT_EXPANDED : ROW_HEIGHT_COLLAPSED;
                if (mouseY >= currentY && mouseY < currentY + rowHeight) {
                    expandedLogIndex = (expandedLogIndex == i) ? -1 : i;
                    Minecraft.getInstance().getSoundManager()
                            .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
                currentY += rowHeight;
            }
        }

        return false;
    }

    public boolean onMouseDragged(double mouseY, int topPos, List<TransactionLogEntry> entries) {
        if (!isDragging) {
            return false;
        }
        int maxScroll = getMaxScroll(entries);
        if (maxScroll <= 0) {
            return false;
        }
        updateScrollFromMouseY(mouseY, topPos + CONTAINER_Y_OFFSET + 1, CONTAINER_HEIGHT - 2, maxScroll);
        return true;
    }

    private void updateScrollFromMouseY(double mouseY, int trackY, int trackH, int maxScroll) {
        int travel = Math.max(1, trackH - SCROLLER_HEIGHT);
        float rel = (float) (mouseY - trackY - SCROLLER_HEIGHT / 2.0F) / (float) travel;
        scrollPixelOffset = Math.round(Mth.clamp(rel, 0.0F, 1.0F) * maxScroll);
    }

    public void onMouseReleased() {
        isDragging = false;
    }

    public boolean onMouseScrolled(double mouseX, double mouseY, double scrollY, int leftPos, int topPos,
            List<TransactionLogEntry> entries) {
        int maxScroll = getMaxScroll(entries);
        if (maxScroll <= 0) {
            return false;
        }

        int containerX = leftPos + CONTAINER_X_OFFSET;
        int containerY = topPos + CONTAINER_Y_OFFSET;
        if (mouseX >= containerX && mouseX <= containerX + CONTAINER_WIDTH
                && mouseY >= containerY && mouseY <= containerY + CONTAINER_HEIGHT) {
            scrollPixelOffset = Mth.clamp(scrollPixelOffset - (int) (scrollY * ROW_HEIGHT_COLLAPSED), 0, maxScroll);
            return true;
        }
        return false;
    }

    private int getTotalHeight(List<TransactionLogEntry> entries) {
        if (entries.isEmpty()) {
            return 0;
        }
        int total = entries.size() * ROW_HEIGHT_COLLAPSED;
        if (expandedLogIndex >= 0 && expandedLogIndex < entries.size()) {
            total += (ROW_HEIGHT_EXPANDED - ROW_HEIGHT_COLLAPSED);
        }
        return total;
    }

    private int getMaxScroll(List<TransactionLogEntry> entries) {
        return Math.max(0, getTotalHeight(entries) - (CONTAINER_HEIGHT - 2));
    }

    private Component formatRelativeTime(long nowEpochSecond, long epochSecond) {
        long deltaSeconds = Math.max(0L, nowEpochSecond - Math.max(0L, epochSecond));
        if (deltaSeconds < 5L)
            return Component.translatable("gui.marketblocks.log.time.just_now");
        if (deltaSeconds < 60L)
            return Component.translatable("gui.marketblocks.log.time.seconds", deltaSeconds);
        if (deltaSeconds < 3600L)
            return Component.translatable("gui.marketblocks.log.time.minutes", deltaSeconds / 60L);
        if (deltaSeconds < 86400L)
            return Component.translatable("gui.marketblocks.log.time.hours", deltaSeconds / 3600L);
        return Component.translatable("gui.marketblocks.log.time.days", deltaSeconds / 86400L);
    }
}
