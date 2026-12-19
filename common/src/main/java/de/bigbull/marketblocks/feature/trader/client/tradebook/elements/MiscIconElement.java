package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Renders inline table-of-contents icons inside the Trade Book.
 */
public class MiscIconElement implements ITradeBookElement {

    @Override
    public boolean isInline() {
        return true;
    }

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("TOC_ICON:");
    }

    @Override
    public int getExtraHeight(String insertion) {
        return 0;
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, String insertion, int x, int y, int mouseX, int mouseY, float scale, TradeBookRenderContext context) {
        String iconId = insertion.substring(9);
        ItemStack iconItem = switch (iconId) {
            case "intro" -> new ItemStack(Items.WRITABLE_BOOK);
            case "my_shops" -> new ItemStack(RegistriesInit.TRADE_STAND_BLOCK.get());
            case "active_shops" -> new ItemStack(Items.MAP);
            case "shop_stats" -> new ItemStack(Items.GOLD_INGOT);
            case "sales", "trends_sales" -> new ItemStack(Items.EMERALD);
            case "trends" -> new ItemStack(Items.COMPARATOR);
            default -> ItemStack.EMPTY;
        };

        if (!iconItem.isEmpty()) {
            TradeBookLayoutUtils.renderScaledIcon(graphics, iconItem, x - 1, y, 0.5f / scale);
        }
    }
}
