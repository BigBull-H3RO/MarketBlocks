package de.bigbull.marketblocks.feature.singleoffer.client.screen;

import com.mojang.authlib.GameProfile;
import de.bigbull.marketblocks.client.gui.GuiConstants;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/**
 * Shared drawing helpers for single-offer shop screens and panels.
 */
final class ShopUiHelper {
    private ShopUiHelper() {
    }

    static void drawInsetBox(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int bgColor, int borderColor) {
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
        return GuiConstants.truncateCompact(font, text, maxWidth);
    }

    static void renderPlayerHead(GuiGraphicsExtractor graphics, UUID id, String name, int x, int y) {
        UUID resolvedId = (id == null || (id.getLeastSignificantBits() == 0L && id.getMostSignificantBits() == 0L))
                ? Util.NIL_UUID
                : id;
        GameProfile profile = new GameProfile(resolvedId, name != null ? name : "");
        PlayerSkin skin = Minecraft.getInstance().getSkinManager().createLookup(profile, false).get();
        PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, 8);
    }
}
