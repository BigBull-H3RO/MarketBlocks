package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Toggle button for switching a shop between player and admin mode.
 */
public class AdminModeToggleButton extends AbstractButton {
    private static final WidgetSprites BUTTON_SPRITES = new WidgetSprites(
            Identifier.withDefaultNamespace("widget/button"),
            Identifier.withDefaultNamespace("widget/button_disabled"),
            Identifier.withDefaultNamespace("widget/button_highlighted"));

    private static final int STAR_SIZE = 8;
    private static final int STAR_GAP = 4;

    private static final int COLOR_ACTIVE_TEXT = 0xFFFFE57F;
    private static final int COLOR_INACTIVE_TEXT = 0xFFE0E0E0;
    private static final int COLOR_DISABLED_TEXT = 0xFFA0A0A0;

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

    public static void drawAdminStar(GuiGraphicsExtractor graphics, int x, int y, boolean highlighted, boolean disabled) {
        int primary = disabled ? 0xFF7A7A7A : (highlighted ? 0xFFFFE57F : 0xFFB0B0B0);
        int secondary = disabled ? 0xFF5A5A5A : (highlighted ? 0xFFE5A93B : 0xFF808080);
        graphics.fill(x + 3, y + 1, x + 5, y + 3, primary);
        graphics.fill(x + 1, y + 3, x + 7, y + 4, primary);
        graphics.fill(x + 2, y + 4, x + 6, y + 5, primary);
        graphics.fill(x + 2, y + 5, x + 4, y + 6, secondary);
        graphics.fill(x + 4, y + 5, x + 6, y + 6, secondary);
        graphics.fill(x + 1, y + 6, x + 3, y + 7, secondary);
        graphics.fill(x + 5, y + 6, x + 7, y + 7, secondary);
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
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean hovered = this.active && isHoveredOrFocused();

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BUTTON_SPRITES.get(this.active, hovered), x, y, w, h);

        int textColor = !this.active ? COLOR_DISABLED_TEXT : (this.adminMode ? COLOR_ACTIVE_TEXT : COLOR_INACTIVE_TEXT);
        Component label = getStateLabel(this.adminMode);
        int maxTextWidth = Math.max(0, w - STAR_SIZE - STAR_GAP - 10);
        if (font.width(label) > maxTextWidth) {
            int dotsWidth = font.width("...");
            FormattedText head = font.getSplitter().headByWidth(label, Math.max(0, maxTextWidth - dotsWidth), Style.EMPTY);
            label = Component.literal(head.getString() + "...");
        }

        int totalContentWidth = STAR_SIZE + STAR_GAP + font.width(label);
        int contentX = x + (w - totalContentWidth) / 2;
        int starY = y + (h - STAR_SIZE) / 2;
        int textY = y + (h - font.lineHeight) / 2 + 1;

        drawAdminStar(graphics, contentX, starY, this.adminMode, !this.active);
        graphics.text(font, label, contentX + STAR_SIZE + STAR_GAP, textY, textColor, true);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        defaultButtonNarrationText(narrationElementOutput);
    }
}
