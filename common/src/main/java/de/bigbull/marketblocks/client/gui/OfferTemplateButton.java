package de.bigbull.marketblocks.client.gui;

import de.bigbull.marketblocks.Constants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Button displaying up to two payment items, a trade arrow, and the result item.
 */
public class OfferTemplateButton extends Button {
    private static final ResourceLocation TRADE_ARROW =
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/trade_arrow.png");
    private static final ResourceLocation TRADE_ARROW_DISABLED =
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/trade_arrow_disabled.png");

    private static final int DISCOUNT_NEW_X_OFFSET = 1;

    public static final int PAYMENT_1_X_OFFSET = 4;
    public static final int PAYMENT_1_X_OFFSET_DISCOUNTED = 2;
    public static final int PAYMENT_1_Y_OFFSET = 1;

    public static final int PAYMENT_2_X_OFFSET = 37;
    public static final int PAYMENT_2_X_OFFSET_DISCOUNTED = 29;
    public static final int PAYMENT_2_Y_OFFSET = 1;

    public static final int ARROW_X_OFFSET = 57;
    public static final int ARROW_Y_OFFSET = 5;

    public static final int RESULT_X_OFFSET = 70;
    public static final int RESULT_Y_OFFSET = 1;

    private ItemStack payment1 = ItemStack.EMPTY;
    private ItemStack payment2 = ItemStack.EMPTY;
    private ItemStack originalPayment1 = ItemStack.EMPTY;
    private ItemStack originalPayment2 = ItemStack.EMPTY;
    private ItemStack result = ItemStack.EMPTY;
    private boolean arrowActive;
    private boolean isLimitReached;

    public OfferTemplateButton(int x, int y, OnPress onPress) {
        super(x, y, 88, 20, Component.empty(), onPress, DEFAULT_NARRATION);
    }

    public void update(ItemStack payment1, ItemStack payment2, ItemStack result, boolean arrowActive) {
        update(payment1, payment2, ItemStack.EMPTY, ItemStack.EMPTY, result, arrowActive, false);
    }

    public void update(ItemStack payment1, ItemStack payment2, ItemStack originalPayment1, ItemStack originalPayment2,
            ItemStack result, boolean arrowActive, boolean isLimitReached) {
        this.payment1 = payment1;
        this.payment2 = payment2;
        this.originalPayment1 = originalPayment1;
        this.originalPayment2 = originalPayment2;
        this.result = result;
        this.arrowActive = arrowActive;
        this.isLimitReached = isLimitReached;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        Font font = Minecraft.getInstance().font;

        if (!payment1.isEmpty()) {
            boolean hasPriceChange1 = !originalPayment1.isEmpty() && payment1.getCount() != originalPayment1.getCount();
            int xOffset = hasPriceChange1 ? PAYMENT_1_X_OFFSET_DISCOUNTED : PAYMENT_1_X_OFFSET;
            renderPaymentItem(graphics, font, payment1, originalPayment1, getX() + xOffset, getY() + PAYMENT_1_Y_OFFSET);
        }

        if (!payment2.isEmpty()) {
            boolean hasPriceChange2 = !originalPayment2.isEmpty() && payment2.getCount() != originalPayment2.getCount();
            int xOffset = hasPriceChange2 ? PAYMENT_2_X_OFFSET_DISCOUNTED : PAYMENT_2_X_OFFSET;
            renderPaymentItem(graphics, font, payment2, originalPayment2, getX() + xOffset, getY() + PAYMENT_2_Y_OFFSET);
        }

        boolean showDisabledArrow = !arrowActive || isLimitReached;
        ResourceLocation arrowTexture = showDisabledArrow ? TRADE_ARROW_DISABLED : TRADE_ARROW;
        int arrowX = getX() + ARROW_X_OFFSET;
        int arrowY = getY() + ARROW_Y_OFFSET;
        graphics.blit(RenderType::guiTextured, arrowTexture, arrowX, arrowY, 0.0F, 0.0F, 10, 9, 10, 9);

        if (!result.isEmpty()) {
            int resultX = getX() + RESULT_X_OFFSET;
            int resultY = getY() + RESULT_Y_OFFSET;
            graphics.renderItem(result, resultX, resultY);
            graphics.renderItemDecorations(font, result, resultX, resultY);
        }
    }

    private void renderPaymentItem(GuiGraphics graphics, Font font, ItemStack effective, ItemStack original, int x, int y) {
        graphics.renderItem(effective, x, y);
        if (!original.isEmpty() && effective.getCount() != original.getCount()) {
            graphics.renderItemDecorations(font, effective, x, y, "");

            String oldStr = String.valueOf(original.getCount());
            String newStr = String.valueOf(effective.getCount());
            boolean discounted = effective.getCount() < original.getCount();

            Component oldText = Component.literal(oldStr).withStyle(
                    ChatFormatting.STRIKETHROUGH, discounted ? ChatFormatting.RED : ChatFormatting.GRAY);
            Component newText = discounted
                    ? Component.literal(newStr)
                    : Component.literal(newStr).withStyle(ChatFormatting.RED);

            int fontWidthOld = font.width(oldStr);
            int fontWidthNew = font.width(newStr);
            int totalWidth = fontWidthOld + DISCOUNT_NEW_X_OFFSET + fontWidthNew;

            // Clamp horizontally so two-digit price pairs stay inside their slot before the next element.
            int oldX = Math.max(x, Math.min(x + 17 - fontWidthOld, x + 26 - totalWidth));
            int countY = y + 9;
            int newX = oldX + fontWidthOld + DISCOUNT_NEW_X_OFFSET;

            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.drawString(font, oldText, oldX, countY, 0xFFFFFF, true);
            graphics.drawString(font, newText, newX, countY, 0xFFFFFF, true);
            graphics.pose().popPose();
        } else {
            graphics.renderItemDecorations(font, effective, x, y);
        }
    }
}
