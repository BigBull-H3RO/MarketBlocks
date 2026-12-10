package de.bigbull.marketblocks.client.tooltip;

import com.mojang.blaze3d.platform.InputConstants;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Adds expandable Shift-tooltip instructions to the Trade Stand item.
 */
public final class TradeStandTooltipHandler {
    private static final int MAX_TOOLTIP_WIDTH = 180;

    private TradeStandTooltipHandler() {
    }

    public static void appendTooltip(ItemStack stack, List<Component> lines) {
        if (RegistriesInit.TRADE_STAND_ITEM == null || RegistriesInit.TRADE_STAND_ITEM.get() == null) {
            return;
        }
        if (!stack.is(RegistriesInit.TRADE_STAND_ITEM.get())) {
            return;
        }

        if (isExpanded()) {
            Component info = Component.translatable("tooltip.marketblocks.trade_stand.showcase_info");
            Font font = Minecraft.getInstance().font;
            if (font != null) {
                for (FormattedText part : font.getSplitter().splitLines(info, MAX_TOOLTIP_WIDTH, Style.EMPTY)) {
                    lines.add(Component.literal(part.getString()).withStyle(ChatFormatting.GRAY));
                }
            } else {
                lines.add(info.copy().withStyle(ChatFormatting.GRAY));
            }
        } else {
            lines.add(Component.translatable("tooltip.marketblocks.hold_shift",
                    Component.literal("[Shift]").withStyle(ChatFormatting.YELLOW))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static boolean isExpanded() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return false;
        }
        var window = mc.getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
    }
}
