package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Compact checkbox widget with an optional right-aligned box and truncated label.
 */
public class CompactCheckbox extends AbstractButton {
    private static final int DEFAULT_BOX_SIZE = 12;

    private static final int COLOR_BORDER_NORMAL = 0xFF555555;
    private static final int COLOR_BORDER_HOVERED = 0xFFFFFFFF;
    private static final int COLOR_BORDER_DISABLED = 0xFF303030;
    private static final int COLOR_BG = 0xFF282828;
    private static final int COLOR_BG_DISABLED = 0xFF1C1C1C;
    private static final int COLOR_GREEN_BRIGHT = 0xFF3FE33F;
    private static final int COLOR_GREEN_DARK = 0xFF1F8B1F;
    private static final int COLOR_GREEN_DISABLED_BRIGHT = 0xFF1E6E1E;
    private static final int COLOR_GREEN_DISABLED_DARK = 0xFF103A10;
    private static final int COLOR_LABEL = 0xFF404040;
    private static final int COLOR_LABEL_DISABLED = 0xFF808080;

    private boolean selected;
    private final OnValueChange onValueChange;
    private final Font font;
    private final int boxSize;
    private boolean textOnLeft = false;
    private boolean compactText = false;
    private boolean boxOnRightEdge = false;
    private boolean customWidthSet = false;
    private int maxTextWidth = -1;
    private Tooltip boxTooltip;
    private Tooltip fullTextTooltip;
    private boolean isTextTruncated = false;
    private Component cachedMessageSource;
    private Component cachedEffectiveMessage;
    private int cachedTextWidth;

    public interface OnValueChange {
        void onValueChange(CompactCheckbox checkbox, boolean value);
    }

    public CompactCheckbox(int x, int y, Component message, Font font, boolean initialSelected,
            OnValueChange onValueChange) {
        this(x, y, message, font, initialSelected, DEFAULT_BOX_SIZE, onValueChange);
    }

    public CompactCheckbox(int x, int y, Component message, Font font, boolean initialSelected, int boxSize,
            OnValueChange onValueChange) {
        super(x, y, boxSize + 4 + font.width(message), Math.max(boxSize, font.lineHeight), message);
        this.font = font;
        this.selected = initialSelected;
        this.boxSize = boxSize;
        this.onValueChange = onValueChange;
    }

    public CompactCheckbox setTextOnLeft(boolean textOnLeft) {
        this.textOnLeft = textOnLeft;
        recalculateWidth();
        return this;
    }

    public CompactCheckbox setCompactText(boolean compactText) {
        this.compactText = compactText;
        invalidateMessageCache();
        recalculateWidth();
        return this;
    }

    public CompactCheckbox setBoxOnRightEdge(boolean boxOnRightEdge) {
        this.boxOnRightEdge = boxOnRightEdge;
        return this;
    }

    public CompactCheckbox setCustomWidth(int width) {
        this.customWidthSet = true;
        this.width = width;
        return this;
    }

    public CompactCheckbox setMaxTextWidth(int maxTextWidth) {
        this.maxTextWidth = maxTextWidth;
        invalidateMessageCache();
        recalculateWidth();
        return this;
    }

    @Override
    public void setTooltip(@Nullable Tooltip tooltip) {
        super.setTooltip(null);
        this.boxTooltip = tooltip;
    }

    @Override
    public void setMessage(Component message) {
        super.setMessage(message);
        invalidateMessageCache();
        recalculateWidth();
    }

    private void invalidateMessageCache() {
        this.cachedMessageSource = null;
        this.cachedEffectiveMessage = null;
        this.fullTextTooltip = null;
    }

    private void recalculateWidth() {
        if (this.boxOnRightEdge || this.customWidthSet) {
            return;
        }
        getEffectiveMessage();
        this.width = this.cachedTextWidth > 0 ? (this.cachedTextWidth + 4 + this.boxSize) : this.boxSize;
    }

    private Component getEffectiveMessage() {
        Component msg = getMessage();
        if (this.cachedEffectiveMessage != null && this.cachedMessageSource == msg) {
            return this.cachedEffectiveMessage;
        }
        this.cachedMessageSource = msg;
        if (msg == null || msg.getString().isEmpty()) {
            this.isTextTruncated = false;
            this.cachedEffectiveMessage = Component.empty();
            this.cachedTextWidth = 0;
            return this.cachedEffectiveMessage;
        }

        Component result;
        if (this.compactText) {
            Component upper = Component.literal(msg.getString().toUpperCase(Locale.ROOT));
            if (this.maxTextWidth > 0) {
                Component compactFull = GuiConstants.compact(upper);
                this.isTextTruncated = this.font.width(compactFull) > this.maxTextWidth;
                result = this.isTextTruncated ? GuiConstants.truncateCompact(this.font, upper, this.maxTextWidth) : compactFull;
            } else {
                this.isTextTruncated = false;
                result = GuiConstants.compact(upper);
            }
        } else if (this.maxTextWidth > 0 && this.font.width(msg) > this.maxTextWidth) {
            this.isTextTruncated = true;
            String dots = "...";
            int maxW = Math.max(0, this.maxTextWidth - this.font.width(dots));
            FormattedText head = this.font.getSplitter().headByWidth(msg, maxW, Style.EMPTY);
            result = Component.literal(head.getString(FormattedText.DEFAULT_MAX_ITERATION) + dots);
        } else {
            this.isTextTruncated = false;
            result = msg;
        }

        if (this.isTextTruncated && this.fullTextTooltip == null) {
            this.fullTextTooltip = Tooltip.create(msg);
        }
        this.cachedEffectiveMessage = result;
        this.cachedTextWidth = this.font.width(result);
        return result;
    }

    private ScreenRectangle getTextRectangle() {
        getEffectiveMessage();
        int bx = getBoxX();
        int by = getBoxY();
        int textX = (this.textOnLeft || this.boxOnRightEdge) ? getX() : bx + this.boxSize + 4;
        int textY = this.compactText
                ? by + 2
                : getY() + (getHeight() - this.font.lineHeight) / 2 + 1;
        return new ScreenRectangle(textX, textY, this.cachedTextWidth, this.font.lineHeight);
    }

    private boolean isTextHovered(double mouseX, double mouseY) {
        if (!this.active || !this.visible) {
            return false;
        }
        ScreenRectangle rect = getTextRectangle();
        return mouseX >= rect.left() && mouseX < rect.left() + rect.width()
                && mouseY >= rect.top() && mouseY < rect.top() + rect.height();
    }

    private int getBoxX() {
        if (this.boxOnRightEdge) {
            return getX() + getWidth() - this.boxSize;
        } else if (this.textOnLeft) {
            getEffectiveMessage();
            return this.cachedTextWidth > 0 ? getX() + this.cachedTextWidth + 4 : getX();
        }
        return getX();
    }

    private int getBoxY() {
        return getY() + (getHeight() - this.boxSize) / 2;
    }

    private boolean isBoxHovered(double mouseX, double mouseY) {
        if (!this.active || !this.visible) {
            return false;
        }
        int bx = getBoxX();
        int by = getBoxY();
        return mouseX >= bx && mouseX < bx + this.boxSize
                && mouseY >= by && mouseY < by + this.boxSize;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return isBoxHovered(mouseX, mouseY);
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers input) {
        this.selected = !this.selected;
        if (this.onValueChange != null) {
            this.onValueChange.onValueChange(this, this.selected);
        }
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        Component msg = getEffectiveMessage();
        int bx = getBoxX();
        int by = getBoxY();
        int textX = (this.textOnLeft || this.boxOnRightEdge) ? getX() : bx + this.boxSize + 4;
        boolean boxHovered = isBoxHovered(mouseX, mouseY);
        boolean focused = isFocused();

        int borderColor;
        int bgColor;
        if (!this.active) {
            borderColor = COLOR_BORDER_DISABLED;
            bgColor = COLOR_BG_DISABLED;
        } else {
            borderColor = (boxHovered || focused) ? COLOR_BORDER_HOVERED : COLOR_BORDER_NORMAL;
            bgColor = COLOR_BG;
        }
        graphics.fill(bx, by, bx + this.boxSize, by + this.boxSize, borderColor);
        graphics.fill(bx + 1, by + 1, bx + this.boxSize - 1, by + this.boxSize - 1, bgColor);

        if (this.selected) {
            renderCheckmark(graphics, bx, by, this.active);
        }

        if (this.cachedTextWidth > 0) {
            int textY = this.compactText
                    ? by + 2
                    : getY() + (getHeight() - this.font.lineHeight) / 2 + 1;
            int textColor = this.active ? COLOR_LABEL : COLOR_LABEL_DISABLED;
            graphics.text(this.font, msg, textX, textY, textColor, false);
        }

        Minecraft mc = Minecraft.getInstance();
        if ((boxHovered || focused) && this.boxTooltip != null) {
            graphics.setTooltipForNextFrame(this.font, this.boxTooltip.toCharSequence(mc), mouseX, mouseY);
        } else if (isTextHovered(mouseX, mouseY) && this.isTextTruncated && this.fullTextTooltip != null) {
            graphics.setTooltipForNextFrame(this.font, this.fullTextTooltip.toCharSequence(mc), mouseX, mouseY);
        }
    }

    private void renderCheckmark(GuiGraphicsExtractor graphics, int bx, int by, boolean active) {
        int brightColor = active ? COLOR_GREEN_BRIGHT : COLOR_GREEN_DISABLED_BRIGHT;
        int shadowColor = active ? COLOR_GREEN_DARK : COLOR_GREEN_DISABLED_DARK;
        int ox = bx + (this.boxSize - DEFAULT_BOX_SIZE) / 2;
        int oy = by + (this.boxSize - DEFAULT_BOX_SIZE) / 2;

        int[][] bright = {
                { 2, 5 }, { 2, 6 },
                { 3, 6 }, { 3, 7 },
                { 4, 7 }, { 4, 8 },
                { 5, 6 }, { 5, 7 },
                { 6, 5 }, { 6, 6 },
                { 7, 4 }, { 7, 5 },
                { 8, 3 }, { 8, 4 },
                { 9, 2 }, { 9, 3 }
        };
        for (int[] p : bright) {
            graphics.fill(ox + p[0], oy + p[1], ox + p[0] + 1, oy + p[1] + 1, brightColor);
        }

        int[][] shadow = {
                { 2, 7 },
                { 3, 8 },
                { 4, 9 },
                { 5, 8 },
                { 6, 7 },
                { 7, 6 },
                { 8, 5 },
                { 9, 4 }
        };
        for (int[] p : shadow) {
            graphics.fill(ox + p[0], oy + p[1], ox + p[0] + 1, oy + p[1] + 1, shadowColor);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {
        narration.add(NarratedElementType.TITLE, createNarrationMessage());
        if (this.active) {
            narration.add(NarratedElementType.USAGE, Component.translatable(
                    this.isFocused() ? "narration.checkbox.usage.focused" : "narration.checkbox.usage.hovered"));
        }
    }
}
