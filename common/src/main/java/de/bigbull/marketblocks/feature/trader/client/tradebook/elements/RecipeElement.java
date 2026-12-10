package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Renders crafting recipe grids inside the Trade Book guide pages.
 */
public class RecipeElement implements ITradeBookElement {

    private static final Identifier CRAFTING_GRID = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/tradebook/crafting_grid.png");
    private static final Identifier CRAFTING_ARROW = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/tradebook/crafting_arrow.png");
    private static final Identifier CRAFTING_RESULT = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/tradebook/crafting_result.png");

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("RECIPE:");
    }

    @Override
    public int getExtraHeight(String insertion) {
        return (int) (70 / TradeBookLayoutUtils.TEXT_SCALE);
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, String insertion, int x, int y, int mouseX, int mouseY, float scale, TradeBookRenderContext context) {
        String recipeId = insertion.substring(7);
        boolean isTradeStand = "TRADESTAND".equals(recipeId);
        boolean isMarketCrate = "MARKETCRATE".equals(recipeId);
        if (!isTradeStand && !isMarketCrate) {
            return;
        }

        int baseY = y + 4;

        graphics.pose().pushMatrix();
        graphics.pose().translate(x - 3, baseY);
        float inverseScale = 1.0f / scale;
        graphics.pose().scale(inverseScale, inverseScale);

        graphics.blit(RenderPipelines.GUI_TEXTURED, CRAFTING_GRID, 0, 0, 0.0F, 0.0F, 64, 64, 64, 64);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CRAFTING_ARROW, 68, 24, 0.0F, 0.0F, 16, 16, 16, 16);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CRAFTING_RESULT, 88, 16, 0.0F, 0.0F, 32, 32, 32, 32);

        double localMouseX = ((mouseX / scale) - (x - 3)) / inverseScale;
        double localMouseY = ((mouseY / scale) - baseY) / inverseScale;

        if (isTradeStand) {
            ItemStack planks = new ItemStack(Items.OAK_PLANKS);
            ItemStack slab = new ItemStack(Items.SMOOTH_STONE_SLAB);
            ItemStack stoneBricks = new ItemStack(Items.STONE_BRICKS);
            ItemStack emerald = new ItemStack(Items.EMERALD);
            ItemStack sign = new ItemStack(Items.OAK_SIGN);
            ItemStack result = new ItemStack(RegistriesInit.TRADE_STAND_BLOCK.get());

            renderSlot(graphics, planks, 5, 5, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, slab, 24, 5, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, planks, 43, 5, localMouseX, localMouseY, mouseX, mouseY, context);

            renderSlot(graphics, stoneBricks, 5, 24, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, emerald, 24, 24, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, stoneBricks, 43, 24, localMouseX, localMouseY, mouseX, mouseY, context);

            renderSlot(graphics, planks, 5, 43, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, sign, 24, 43, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, planks, 43, 43, localMouseX, localMouseY, mouseX, mouseY, context);

            renderSlot(graphics, result, 96, 24, localMouseX, localMouseY, mouseX, mouseY, context);
        } else {
            ItemStack planks = new ItemStack(Items.OAK_PLANKS);
            ItemStack emerald = new ItemStack(Items.EMERALD);
            ItemStack chest = new ItemStack(Items.CHEST);
            ItemStack barrel = new ItemStack(Items.BARREL);
            ItemStack sign = new ItemStack(Items.OAK_SIGN);
            ItemStack result = new ItemStack(RegistriesInit.MARKETCRATE_BLOCK.get());

            renderSlot(graphics, planks, 5, 5, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, emerald, 24, 5, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, planks, 43, 5, localMouseX, localMouseY, mouseX, mouseY, context);

            renderSlot(graphics, planks, 5, 24, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, chest, 24, 24, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, planks, 43, 24, localMouseX, localMouseY, mouseX, mouseY, context);

            renderSlot(graphics, barrel, 5, 43, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, sign, 24, 43, localMouseX, localMouseY, mouseX, mouseY, context);
            renderSlot(graphics, barrel, 43, 43, localMouseX, localMouseY, mouseX, mouseY, context);

            renderSlot(graphics, result, 96, 24, localMouseX, localMouseY, mouseX, mouseY, context);
        }

        graphics.pose().popMatrix();
    }

    private void renderSlot(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y,
            double localMouseX, double localMouseY, int mouseX, int mouseY,
            TradeBookRenderContext context) {
        if (stack.isEmpty()) {
            return;
        }
        graphics.item(stack, x, y);
        if (localMouseX >= x && localMouseX < x + 16 && localMouseY >= y && localMouseY < y + 16) {
            context.setNextHoveredObject("recipe_" + stack.getItem().toString());
            context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), stack, mouseX, mouseY));
        }
    }
}
