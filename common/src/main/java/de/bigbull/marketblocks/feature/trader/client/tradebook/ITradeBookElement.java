package de.bigbull.marketblocks.feature.trader.client.tradebook;

import net.minecraft.client.gui.GuiGraphics;

/**
 * Custom rich UI element rendered inside the Trade Book screen.
 */
public interface ITradeBookElement {

    boolean canHandle(String insertion);

    int getExtraHeight(String insertion);

    default boolean isInline() {
        return false;
    }

    void render(GuiGraphics graphics, String insertion, int x, int y, int mouseX, int mouseY, float scale, TradeBookRenderContext context);
}
