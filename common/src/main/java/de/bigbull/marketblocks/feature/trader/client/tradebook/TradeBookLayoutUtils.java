package de.bigbull.marketblocks.feature.trader.client.tradebook;

import com.mojang.authlib.GameProfile;
import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.client.gui.AdminModeToggleButton;
import de.bigbull.marketblocks.client.gui.OfferTemplateButton;
import de.bigbull.marketblocks.feature.trader.network.TradeBookOpenPacket.ShopOfferData;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Shared layout and rendering helpers for Trade Book elements.
 */
public class TradeBookLayoutUtils {
    public static final Identifier OFFER_GUI = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/tradebook/offer_gui.png");
    private static final int OFFER_INNER_BG = 0xFF918573;
    private static final Identifier TRADE_ARROW = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/trade_arrow.png");
    private static final Identifier TRADE_ARROW_DISABLED = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/trade_arrow_disabled.png");

    public static final int TEXT_WIDTH = 114;
    public static final float TEXT_SCALE = 0.75f;

    public static void renderPlayerHead(GuiGraphicsExtractor graphics, String username, int x, int y, float scale, int size) {
        renderPlayerHead(graphics, null, username, x, y, scale, size, false);
    }

    public static void renderPlayerHead(GuiGraphicsExtractor graphics, String username, int x, int y, float scale, int size, boolean withBorder) {
        renderPlayerHead(graphics, null, username, x, y, scale, size, withBorder);
    }

    public static void renderPlayerHead(GuiGraphicsExtractor graphics, UUID id, String username, int x, int y, float scale, int size, boolean withBorder) {
        Minecraft minecraft = Minecraft.getInstance();
        PlayerSkin skin = null;
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null) {
            PlayerInfo info = id != null ? connection.getPlayerInfo(id) : null;
            if (info == null && username != null && !username.isEmpty()) {
                info = connection.getPlayerInfo(username);
            }
            if (info != null) {
                skin = info.getSkin();
            }
        }
        if (skin == null) {
            GameProfile profile = new GameProfile(id != null ? id : Util.NIL_UUID, username != null ? username : "");
            skin = minecraft.getSkinManager().createLookup(profile, false).get();
        }

        graphics.pose().pushMatrix();
        float inverseScale = 1.0f / scale;
        graphics.pose().translate(x, y - 1);
        graphics.pose().scale(inverseScale, inverseScale);

        if (withBorder) {
            graphics.fill(-1, -1, size + 1, size + 1, 0xFF2A2A2A);
            graphics.fill(0, 0, size, size, 0xFF181818);
        }

        PlayerFaceExtractor.extractRenderState(graphics, skin, 0, 0, size);

        graphics.pose().popMatrix();
    }

    public static void renderAdminStar(GuiGraphicsExtractor graphics, int x, int y, float scale, int size) {
        graphics.pose().pushMatrix();
        float starScale = (size / 8.0f) / scale;
        graphics.pose().translate(x, y - 1);
        graphics.pose().scale(starScale, starScale);
        AdminModeToggleButton.drawAdminStar(graphics, 0, 0, true, false);
        graphics.pose().popMatrix();
    }

    public static void renderScaledIcon(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y - 1);
        graphics.pose().scale(scale, scale);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    public static void drawCenteredString(GuiGraphicsExtractor graphics, TradeBookRenderContext context, String text, int startX, int currentY, int areaWidth, int color, boolean dropShadow) {
        int width = context.getFont().width(text);
        int x = startX + (areaWidth - width) / 2;
        int effectiveColor = (color & 0xFF000000) == 0 ? (0xFF000000 | color) : color;
        graphics.text(context.getFont(), text, x, currentY, effectiveColor, dropShadow);
    }

    public static void drawRightAlignedString(GuiGraphicsExtractor graphics, TradeBookRenderContext context, String text, int startX, int currentY, int areaWidth, int color, boolean dropShadow) {
        int width = context.getFont().width(text);
        int x = startX + areaWidth - width;
        int effectiveColor = (color & 0xFF000000) == 0 ? (0xFF000000 | color) : color;
        graphics.text(context.getFont(), text, x, currentY, effectiveColor, dropShadow);
    }

    public static String truncate(String text, int maxLength) {
        if (text == null || maxLength <= 0) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        if (maxLength < 2) {
            return text.substring(0, maxLength);
        }
        return text.substring(0, maxLength - 2) + "..";
    }

    public static String truncateByWidth(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "..";
        int ellipsisWidth = font.width(ellipsis);
        if (maxWidth <= ellipsisWidth) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + ellipsis;
    }

    public static void renderOfferFrame(GuiGraphicsExtractor graphics, int frameX, int frameY) {
        // Fill 1px under the 5px opaque border of offer_gui.png to avoid subpixel gaps at 0.75 scale.
        graphics.fill(frameX + 4, frameY + 4, frameX + 92, frameY + 24, OFFER_INNER_BG);
        graphics.blit(RenderPipelines.GUI_TEXTURED, OFFER_GUI, frameX, frameY, 0.0f, 2.0f, 96, 28, 96, 32);
    }

    public static void renderInlineOffer(GuiGraphicsExtractor graphics, ShopOfferData offer, int x, int y, String status, int mouseX, int mouseY, float scale, TradeBookRenderContext context) {
        int itemY = y - 5;
        renderOfferFrame(graphics, x - 3, itemY - 6);

        boolean hasPriceChange1 = !offer.payment1().isEmpty()
                && !offer.originalPayment1().isEmpty()
                && offer.payment1().getCount() != offer.originalPayment1().getCount();
        boolean hasPriceChange2 = !offer.payment2().isEmpty()
                && !offer.originalPayment2().isEmpty()
                && offer.payment2().getCount() != offer.originalPayment2().getCount();

        int p1x = x + (hasPriceChange1 ? OfferTemplateButton.PAYMENT_1_X_OFFSET_DISCOUNTED : OfferTemplateButton.PAYMENT_1_X_OFFSET);
        int p2x = x + (hasPriceChange2 ? OfferTemplateButton.PAYMENT_2_X_OFFSET_DISCOUNTED : OfferTemplateButton.PAYMENT_2_X_OFFSET);
        int arrX = x + OfferTemplateButton.ARROW_X_OFFSET;
        int resX = x + OfferTemplateButton.RESULT_X_OFFSET;

        if (!offer.payment1().isEmpty()) {
            OfferTemplateButton.renderPaymentItem(graphics, context.getFont(), offer.payment1(), offer.originalPayment1(), p1x, itemY);
        }
        if (!offer.payment2().isEmpty()) {
            OfferTemplateButton.renderPaymentItem(graphics, context.getFont(), offer.payment2(), offer.originalPayment2(), p2x, itemY);
        }

        boolean okStatus = "OK".equals(status);
        Identifier arrowTexture = okStatus ? TRADE_ARROW : TRADE_ARROW_DISABLED;
        graphics.blit(RenderPipelines.GUI_TEXTURED, arrowTexture, arrX, itemY + 4, 0.0f, 0.0f, 10, 9, 10, 9);

        if (!offer.result().isEmpty()) {
            graphics.item(offer.result(), resX, itemY);
            graphics.itemDecorations(context.getFont(), offer.result(), resX, itemY);
        }

        double scaledMouseX = mouseX / scale;
        double scaledMouseY = mouseY / scale;

        if (scaledMouseX >= p1x && scaledMouseX < p1x + 16 && scaledMouseY >= itemY && scaledMouseY < itemY + 16
                && !offer.payment1().isEmpty()) {
            context.setNextHoveredObject("item_" + offer.payment1().getItem().toString());
            context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), offer.payment1(), mouseX, mouseY));
        } else if (scaledMouseX >= p2x && scaledMouseX < p2x + 16 && scaledMouseY >= itemY && scaledMouseY < itemY + 16
                && !offer.payment2().isEmpty()) {
            context.setNextHoveredObject("item_" + offer.payment2().getItem().toString());
            context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), offer.payment2(), mouseX, mouseY));
        } else if (scaledMouseX >= resX && scaledMouseX < resX + 16 && scaledMouseY >= itemY
                && scaledMouseY < itemY + 16 && !offer.result().isEmpty()) {
            context.setNextHoveredObject("item_" + offer.result().getItem().toString());
            context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), offer.result(), mouseX, mouseY));
        } else if (!okStatus && scaledMouseX >= arrX && scaledMouseX < arrX + 10 && scaledMouseY >= itemY + 4
                && scaledMouseY < itemY + 13) {
            context.setNextHoveredObject("status_" + status);
            Component tooltip = "OUT_OF_STOCK".equals(status)
                    ? Component.translatable("gui.marketblocks.trade_book.status.out_of_stock")
                            .withStyle(ChatFormatting.RED)
                    : Component.translatable("gui.marketblocks.trade_book.status.output_full")
                            .withStyle(ChatFormatting.RED);
            context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), tooltip, mouseX, mouseY));
        }
    }
}
