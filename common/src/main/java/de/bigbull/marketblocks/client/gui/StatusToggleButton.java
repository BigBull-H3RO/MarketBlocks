package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * Toggle button displaying whether a shop is currently open or paused.
 */
public class StatusToggleButton extends AbstractButton {
    private static final int COLOR_ACTIVE_BG = 0xFF223822;
    private static final int COLOR_ACTIVE_BORDER = 0xFF388038;
    private static final int COLOR_ACTIVE_BORDER_HOVER = 0xFF60E060;
    private static final int COLOR_ACTIVE_ICON = 0xFF40E040;

    private static final int COLOR_PAUSED_BG = 0xFF442816;
    private static final int COLOR_PAUSED_BORDER = 0xFFD07020;
    private static final int COLOR_PAUSED_BORDER_HOVER = 0xFFFFB030;
    private static final int COLOR_PAUSED_ICON = 0xFFFFA030;

    private static final int COLOR_DISABLED_BG = 0xFF202020;
    private static final int COLOR_DISABLED_BORDER = 0xFF454545;
    private static final int COLOR_DISABLED_ICON = 0xFF808080;

    private final OnStatusChange onStatusChange;
    private boolean paused;

    public interface OnStatusChange {
        void onStatusChange(StatusToggleButton button, boolean paused);
    }

    public StatusToggleButton(int x, int y, int width, int height, boolean initialPaused,
            OnStatusChange onStatusChange) {
        super(x, y, width, height, getTooltipText(initialPaused));
        this.paused = initialPaused;
        this.onStatusChange = onStatusChange;
        updateTooltip();
    }

    private static Component getTooltipText(boolean paused) {
        return Component.translatable(paused
                ? "gui.marketblocks.general.status.paused.tooltip"
                : "gui.marketblocks.general.status.active.tooltip");
    }

    private void updateTooltip() {
        Component text = getTooltipText(this.paused);
        setMessage(text);
        setTooltip(Tooltip.create(text));
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers input) {
        this.paused = !this.paused;
        updateTooltip();
        if (this.onStatusChange != null) {
            this.onStatusChange.onStatusChange(this, this.paused);
        }
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean hovered = this.active && isHoveredOrFocused();

        int border;
        int bg;
        int iconColor;
        if (!this.active) {
            border = COLOR_DISABLED_BORDER;
            bg = COLOR_DISABLED_BG;
            iconColor = COLOR_DISABLED_ICON;
        } else if (!this.paused) {
            border = hovered ? COLOR_ACTIVE_BORDER_HOVER : COLOR_ACTIVE_BORDER;
            bg = COLOR_ACTIVE_BG;
            iconColor = COLOR_ACTIVE_ICON;
        } else {
            border = hovered ? COLOR_PAUSED_BORDER_HOVER : COLOR_PAUSED_BORDER;
            bg = COLOR_PAUSED_BG;
            iconColor = COLOR_PAUSED_ICON;
        }

        graphics.fill(x, y, x + w, y + h, border);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

        if (!this.paused) {
            int iconX = x + (w - 4) / 2;
            int iconY = y + (h - 7) / 2;
            graphics.fill(iconX, iconY, iconX + 1, iconY + 7, iconColor);
            graphics.fill(iconX + 1, iconY + 1, iconX + 2, iconY + 6, iconColor);
            graphics.fill(iconX + 2, iconY + 2, iconX + 3, iconY + 5, iconColor);
            graphics.fill(iconX + 3, iconY + 3, iconX + 4, iconY + 4, iconColor);
        } else {
            int iconX = x + (w - 5) / 2;
            int iconY = y + (h - 7) / 2;
            graphics.fill(iconX, iconY, iconX + 2, iconY + 7, iconColor);
            graphics.fill(iconX + 3, iconY, iconX + 5, iconY + 7, iconColor);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        defaultButtonNarrationText(narrationElementOutput);
    }
}
