package de.bigbull.marketblocks.client.tooltip;

import de.bigbull.marketblocks.core.init.RegistriesInit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Adds expandable Shift-tooltip instructions to the Trade Stand item.
 */
public final class TradeStandTooltipHandler {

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
            lines.add(Component.translatable("tooltip.marketblocks.trade_stand.showcase_info")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("tooltip.marketblocks.hold_shift",
                    Component.literal("[Shift]").withStyle(ChatFormatting.YELLOW))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static boolean isExpanded() {
        return Screen.hasShiftDown();
    }
}
