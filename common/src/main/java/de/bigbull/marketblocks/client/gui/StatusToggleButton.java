package de.bigbull.marketblocks.client.gui;

import de.bigbull.marketblocks.Constants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Toggle button displaying whether a shop is currently open or paused.
 */
public class StatusToggleButton extends AbstractButton {
    private static final Identifier PLAY_ICON = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/status_play.png");
    private static final Identifier PAUSE_ICON = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/status_pause.png");
    private static final Identifier PLAY_DISABLED_ICON = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/status_play_disabled.png");
    private static final Identifier PAUSE_DISABLED_ICON = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/icon/status_pause_disabled.png");

    private static final int COLOR_ACTIVE_BG = 0xFF223822;
    private static final int COLOR_ACTIVE_BORDER = 0xFF388038;
    private static final int COLOR_ACTIVE_BORDER_HOVER = 0xFF60E060;

    private static final int COLOR_PAUSED_BG = 0xFF442816;
    private static final int COLOR_PAUSED_BORDER = 0xFFD07020;
    private static final int COLOR_PAUSED_BORDER_HOVER = 0xFFFFB030;

    private static final int COLOR_DISABLED_BG = 0xFF202020;
    private static final int COLOR_DISABLED_BORDER = 0xFF454545;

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
        if (!this.active) {
            border = COLOR_DISABLED_BORDER;
            bg = COLOR_DISABLED_BG;
        } else if (!this.paused) {
            border = hovered ? COLOR_ACTIVE_BORDER_HOVER : COLOR_ACTIVE_BORDER;
            bg = COLOR_ACTIVE_BG;
        } else {
            border = hovered ? COLOR_PAUSED_BORDER_HOVER : COLOR_PAUSED_BORDER;
            bg = COLOR_PAUSED_BG;
        }

        graphics.fill(x, y, x + w, y + h, border);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

        int iconW = this.paused ? 5 : 4;
        int iconH = 7;
        int iconX = x + (w - iconW) / 2;
        int iconY = y + (h - iconH) / 2;
        Identifier icon = this.paused
                ? (this.active ? PAUSE_ICON : PAUSE_DISABLED_ICON)
                : (this.active ? PLAY_ICON : PLAY_DISABLED_ICON);
        graphics.blit(RenderPipelines.GUI_TEXTURED, icon, iconX, iconY, 0.0f, 0.0f, iconW, iconH, 1, 1, 1, 1);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        defaultButtonNarrationText(narrationElementOutput);
    }
}
