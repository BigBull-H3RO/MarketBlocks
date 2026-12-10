package de.bigbull.marketblocks.client.gui;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.feature.singleoffer.menu.AbstractSingleOfferShopMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Client-side GUI layout constants and compact micro-font text helpers.
 */
public final class GuiConstants {
    public static final int IMAGE_HEIGHT = 166;
    public static final int IMAGE_WIDTH = 176;
    public static final int PLAYER_INV_Y_START = AbstractSingleOfferShopMenu.PLAYER_INV_Y_START;
    public static final int PLAYER_INV_LABEL_Y = PLAYER_INV_Y_START - 11;

    /** Compact pixel-art micro font for subheadings, group boxes, and slider labels. */
    public static final Identifier COMPACT_FONT_ID = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "compact");
    public static final FontDescription COMPACT_FONT = new FontDescription.Resource(COMPACT_FONT_ID);

    private GuiConstants() {
    }

    public static MutableComponent compact(Component component) {
        if (component == null) {
            return Component.empty();
        }
        return Component.empty().append(component).withStyle(style -> style.withFont(COMPACT_FONT));
    }

    public static MutableComponent compact(String text) {
        if (text == null) {
            return Component.empty();
        }
        return Component.literal(text).withStyle(style -> style.withFont(COMPACT_FONT));
    }

    public static Component truncateCompact(Font font, Component text, int maxWidth) {
        Component compact = compact(text);
        if (maxWidth <= 0) {
            return Component.empty();
        }
        if (font.width(compact) <= maxWidth) {
            return compact;
        }
        int dotsWidth = font.width(compact("..."));
        FormattedText head = font.getSplitter().headByWidth(compact, Math.max(0, maxWidth - dotsWidth), Style.EMPTY);
        return compact(head.getString(FormattedText.DEFAULT_MAX_ITERATION) + "...");
    }
}
