package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/**
 * Toggle button for switching a shop between player and admin mode.
 */
public class AdminModeToggleButton extends AbstractButton {
    private static final int COLOR_ACTIVE_BG = 0xFF2E1840;
    private static final int COLOR_ACTIVE_BORDER = 0xFF8A38D0;
    private static final int COLOR_ACTIVE_BORDER_HOVER = 0xFFB050FF;
    private static final int COLOR_ACTIVE_ACCENT = 0xFFE0A0FF;

    private static final int COLOR_INACTIVE_BG = 0xFF242424;
    private static final int COLOR_INACTIVE_BORDER = 0xFF505050;
    private static final int COLOR_INACTIVE_BORDER_HOVER = 0xFF707070;
    private static final int COLOR_INACTIVE_TEXT = 0xFF909090;

    private static final int COLOR_DISABLED_BG = 0xFF1C1C1C;
    private static final int COLOR_DISABLED_BORDER = 0xFF383838;
    private static final int COLOR_DISABLED_TEXT = 0xFF606060;

    private final Font font;
    private final OnToggle onToggle;
    private boolean adminMode;

    public interface OnToggle {
        void onToggle(AdminModeToggleButton button, boolean adminMode);
    }

    public AdminModeToggleButton(int x, int y, int width, int height, Font font, boolean initialAdminMode,
            OnToggle onToggle) {
        super(x, y, width, height, getStateLabel(initialAdminMode));
        this.font = font;
        this.adminMode = initialAdminMode;
        this.onToggle = onToggle;
        setTooltip(Tooltip.create(Component.translatable("gui.marketblocks.admin_shop.button.tooltip")));
    }

    private static Component getStateLabel(boolean adminMode) {
        return Component.translatable(adminMode
                ? "gui.marketblocks.admin_shop.button.active"
                : "gui.marketblocks.admin_shop.button.inactive");
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers input) {
        this.adminMode = !this.adminMode;
        setMessage(getStateLabel(this.adminMode));
        if (this.onToggle != null) {
            this.onToggle.onToggle(this, this.adminMode);
        }
    }

    @Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean hovered = this.active && isHoveredOrFocused();

        int border;
        int bg;
        int textColor;
        if (!this.active) {
            border = COLOR_DISABLED_BORDER;
            bg = COLOR_DISABLED_BG;
            textColor = COLOR_DISABLED_TEXT;
        } else if (this.adminMode) {
            border = hovered ? COLOR_ACTIVE_BORDER_HOVER : COLOR_ACTIVE_BORDER;
            bg = COLOR_ACTIVE_BG;
            textColor = COLOR_ACTIVE_ACCENT;
        } else {
            border = hovered ? COLOR_INACTIVE_BORDER_HOVER : COLOR_INACTIVE_BORDER;
            bg = COLOR_INACTIVE_BG;
            textColor = COLOR_INACTIVE_TEXT;
        }

        graphics.fill(x, y, x + w, y + h, border);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

        Component label = getStateLabel(this.adminMode);
        int maxTextWidth = Math.max(0, w - 4);
        if (font.width(label) > maxTextWidth) {
            int dotsWidth = font.width("...");
            FormattedText head = font.getSplitter().headByWidth(label, Math.max(0, maxTextWidth - dotsWidth), Style.EMPTY);
            label = Component.literal(head.getString() + "...");
        }
        int textX = x + (w - font.width(label)) / 2;
        int textY = y + (h - font.lineHeight) / 2;
        graphics.drawString(font, label, textX, textY, textColor, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        defaultButtonNarrationText(narrationElementOutput);
    }
}
