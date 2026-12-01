package de.bigbull.marketblocks.feature.singleoffer.client.screen;

import com.mojang.authlib.GameProfile;
import de.bigbull.marketblocks.client.gui.GuiConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Shared drawing helpers for single-offer shop screens and panels.
 */
final class ShopUiHelper {
    private ShopUiHelper() {
    }

    static void drawInsetBox(GuiGraphics graphics, int x, int y, int width, int height, int bgColor, int borderColor) {
        graphics.fill(x, y, x + width, y + height, bgColor);
        graphics.fill(x, y, x + width, y + 1, borderColor);
        graphics.fill(x, y + height - 1, x + width, y + height, borderColor);
        graphics.fill(x, y, x + 1, y + height, borderColor);
        graphics.fill(x + width - 1, y, x + width, y + height, borderColor);
    }

    static String truncate(Font font, String text, int maxWidth) {
        if (text == null || maxWidth <= 0 || font.width(text) <= maxWidth) {
            return text == null ? "" : text;
        }
        int ellipsisWidth = font.width("...");
        if (maxWidth <= ellipsisWidth) {
            return "...";
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + "...";
    }

    static Component truncateCompact(Font font, Component text, int maxWidth) {
        Component compact = GuiConstants.compact(text);
        if (font.width(compact) <= maxWidth) {
            return compact;
        }
        int dotsWidth = font.width(GuiConstants.compact("..."));
        FormattedText head = font.getSplitter().headByWidth(compact, Math.max(0, maxWidth - dotsWidth), Style.EMPTY);
        return GuiConstants.compact(head.getString() + "...");
    }

    static void renderPlayerHead(GuiGraphics graphics, UUID id, String name, int x, int y) {
        UUID resolvedId = (id == null || (id.getLeastSignificantBits() == 0L && id.getMostSignificantBits() == 0L))
                ? Util.NIL_UUID
                : id;
        GameProfile profile = new GameProfile(resolvedId, name != null ? name : "");
        ResourceLocation skin = Minecraft.getInstance().getSkinManager().getInsecureSkin(profile).texture();
        graphics.blit(skin, x, y, 8, 8, 8.0F, 8.0F, 8, 8, 64, 64);
        graphics.blit(skin, x, y, 8, 8, 40.0F, 8.0F, 8, 8, 64, 64);
    }
}
