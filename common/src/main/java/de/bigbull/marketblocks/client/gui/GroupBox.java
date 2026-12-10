package de.bigbull.marketblocks.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Renders a bordered GUI frame with an optional compact cutout title.
 */
public final class GroupBox {
    public static final int DEFAULT_BORDER_COLOR = 0xFF555555;
    public static final int DEFAULT_BG_COLOR = 0xFFC6C6C6;
    public static final int DEFAULT_TITLE_COLOR = 0xFF303030;
    private static final int DEFAULT_TITLE_INDENT = 6;
    private static final int DEFAULT_TITLE_PADDING = 3;
    private static final int DEFAULT_CORNER_RADIUS = 2;

    private GroupBox() {
    }

    public static void render(GuiGraphicsExtractor graphics, Font font, @Nullable Component title, int x, int y, int width, int height) {
        render(graphics, font, title, x, y, width, height, DEFAULT_BORDER_COLOR, DEFAULT_TITLE_COLOR, DEFAULT_BG_COLOR, 0, DEFAULT_CORNER_RADIUS);
    }

    public static void render(GuiGraphicsExtractor graphics, Font font, @Nullable Component title, int x, int y, int width, int height,
            int borderColor, int titleColor, int bgColor) {
        render(graphics, font, title, x, y, width, height, borderColor, titleColor, bgColor, 0, DEFAULT_CORNER_RADIUS);
    }

    public static void render(GuiGraphicsExtractor graphics, Font font, @Nullable Component title, int x, int y, int width, int height,
            int borderColor, int titleColor, int bgColor, int innerBgColor, int cornerRadius) {
        if (width < 2 || height < 2) {
            return;
        }
        int r = Math.min(Math.max(0, cornerRadius), Math.min(width, height) / 2);

        if ((innerBgColor & 0xFF000000) != 0) {
            if (r >= 2 && width >= 4 && height >= 4) {
                graphics.fill(x + 1, y + 2, x + width - 1, y + height - 2, innerBgColor);
                graphics.fill(x + 2, y + 1, x + width - 2, y + 2, innerBgColor);
                graphics.fill(x + 2, y + height - 2, x + width - 2, y + height - 1, innerBgColor);
            } else {
                graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, innerBgColor);
            }
        }

        graphics.fill(x + r, y + height - 1, x + width - r, y + height, borderColor);
        graphics.fill(x, y + r, x + 1, y + height - r, borderColor);
        graphics.fill(x + width - 1, y + r, x + width, y + height - r, borderColor);

        int maxTitleWidth = width - (DEFAULT_TITLE_INDENT + DEFAULT_TITLE_PADDING) * 2;
        if (title == null || title.getString().isEmpty() || maxTitleWidth <= 0) {
            graphics.fill(x + r, y, x + width - r, y + 1, borderColor);
        } else {
            Component styledTitle = GuiConstants.truncateCompact(font, title, maxTitleWidth);
            int textWidth = font.width(styledTitle);
            int textX = x + DEFAULT_TITLE_INDENT + DEFAULT_TITLE_PADDING;
            int textY = y - (font.lineHeight / 2);

            int cutStart = x + DEFAULT_TITLE_INDENT;
            int cutEnd = textX + textWidth + DEFAULT_TITLE_PADDING;

            if (cutStart > x + r) {
                graphics.fill(x + r, y, cutStart, y + 1, borderColor);
            }
            if (cutEnd < x + width - r) {
                graphics.fill(cutEnd, y, x + width - r, y + 1, borderColor);
            }

            graphics.fill(cutStart, textY, cutEnd, textY + font.lineHeight, bgColor);
            int effectiveTitleColor = (titleColor & 0xFF000000) == 0 ? (0xFF000000 | titleColor) : titleColor;
            graphics.text(font, styledTitle, textX, textY, effectiveTitleColor, false);
        }

        renderCorners(graphics, x, y, width, height, r, borderColor);
    }

    private static void renderCorners(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius, int color) {
        if (radius <= 1) {
            return;
        }
        if (radius == 2) {
            graphics.fill(x + 1, y + 1, x + 2, y + 2, color);
            graphics.fill(x + width - 2, y + 1, x + width - 1, y + 2, color);
            graphics.fill(x + 1, y + height - 2, x + 2, y + height - 1, color);
            graphics.fill(x + width - 2, y + height - 2, x + width - 1, y + height - 1, color);
        } else {
            graphics.fill(x + 2, y + 1, x + 3, y + 2, color);
            graphics.fill(x + 1, y + 2, x + 2, y + 3, color);
            graphics.fill(x + width - 3, y + 1, x + width - 2, y + 2, color);
            graphics.fill(x + width - 2, y + 2, x + width - 1, y + 3, color);
            graphics.fill(x + 1, y + height - 3, x + 2, y + height - 2, color);
            graphics.fill(x + 2, y + height - 2, x + 3, y + height - 1, color);
            graphics.fill(x + width - 2, y + height - 3, x + width - 1, y + height - 2, color);
            graphics.fill(x + width - 3, y + height - 2, x + width - 2, y + height - 1, color);
        }
    }
}
