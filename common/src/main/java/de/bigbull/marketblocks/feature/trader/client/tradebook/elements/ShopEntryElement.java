package de.bigbull.marketblocks.feature.trader.client.tradebook.elements;

import de.bigbull.marketblocks.feature.trader.client.tradebook.ITradeBookElement;
import de.bigbull.marketblocks.feature.trader.client.tradebook.InteractiveZone;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookLayoutUtils;
import de.bigbull.marketblocks.feature.trader.client.tradebook.TradeBookRenderContext;
import de.bigbull.marketblocks.feature.trader.network.TeleportRequestPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;

import java.util.Optional;
import java.util.UUID;

/**
 * Renders a shop directory entry row inside the Trade Book.
 */
public class ShopEntryElement implements ITradeBookElement {

    @Override
    public boolean canHandle(String insertion) {
        return insertion != null && insertion.startsWith("SHOP_ENTRY||");
    }

    @Override
    public int getExtraHeight(String insertion) {
        return 45;
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, String insertion, int startX, int startY, int mouseX, int mouseY,
            float scale, TradeBookRenderContext context) {
        String[] parts = insertion.split("\\|\\|", -1);
        if (parts.length < 14) {
            return;
        }

        int px;
        int py;
        int pz;
        try {
            px = Integer.parseInt(parts[8]);
            py = Integer.parseInt(parts[9]);
            pz = Integer.parseInt(parts[10]);
        } catch (NumberFormatException e) {
            return;
        }

        String prefix = parts[1];
        String shopNameFull = parts[2];
        String ownerFull = parts[3];
        String compactSales = parts[4];
        boolean isClosed = Boolean.parseBoolean(parts[5]);
        String offerId = parts[6];
        String finalStatus = parts[7];
        String dim = parts[11];
        boolean canTeleport = Boolean.parseBoolean(parts[12]);
        String shopId = parts[13];
        UUID ownerUuid = null;
        if (parts.length > 14 && !parts[14].isEmpty()) {
            try {
                ownerUuid = UUID.fromString(parts[14]);
            } catch (IllegalArgumentException ignored) {
            }
        }
        boolean isAdminShop = parts.length > 15 && Boolean.parseBoolean(parts[15]);

        String statusIcon = isClosed ? "§c✖" : "§a✔";
        graphics.text(context.getFont(), statusIcon, startX, startY, 0xFF000000, false);

        int lineWidth = (int) (TradeBookLayoutUtils.TEXT_WIDTH / scale);
        String salesText = Component.translatable("gui.marketblocks.trade_book.shop.sales", compactSales).getString();
        int salesWidth = context.getFont().width(salesText);
        TradeBookLayoutUtils.drawRightAlignedString(graphics, context, salesText, startX, startY,
                lineWidth, 0xFF555555, false);

        int nameX = startX + 12;
        int maxNameWidth = lineWidth - 12 - salesWidth - 6;
        String shopName = TradeBookLayoutUtils.truncateByWidth(context.getFont(), shopNameFull, maxNameWidth);
        graphics.text(context.getFont(), shopName, nameX, startY, 0xFFFFAA00, false);

        if (!shopName.equals(shopNameFull)) {
            int nameWidth = context.getFont().width(shopName);
            int scaledX = (int) (nameX * scale);
            int scaledY = (int) (startY * scale);
            int scaledW = (int) (nameWidth * scale);
            int scaledH = Math.max(1, (int) (9 * scale));
            context.addActiveZone(new InteractiveZone(scaledX, scaledY, scaledW, scaledH, () -> {
                context.setNextHoveredObject("shop_name_" + shopNameFull);
                context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), Component.literal(shopNameFull),
                        mouseX, mouseY));
            }, null));
        }

        int currentY = startY + 18;

        if (!"my_shop".equals(prefix)) {
            if (isAdminShop) {
                TradeBookLayoutUtils.renderAdminStar(graphics, startX + 5, currentY + 3, scale, 10);
            } else {
                TradeBookLayoutUtils.renderPlayerHead(graphics, ownerUuid, ownerFull, startX + 5, currentY + 3, scale, 10, true);
            }

            int headScreenX = (int) ((startX + 5) * scale);
            int headScreenY = (int) ((currentY + 2) * scale);
            Component badgeTooltip = isAdminShop
                    ? Component.translatable("gui.marketblocks.admin_shop.tooltip")
                    : Component.translatable("gui.marketblocks.owner", ownerFull);
            context.addActiveZone(new InteractiveZone(headScreenX - 1, headScreenY - 1, 12, 12, () -> {
                context.setNextHoveredObject("owner_head_" + ownerFull + "_" + shopId);
                context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(), badgeTooltip, mouseX, mouseY));
            }, null));
        }

        if (!"NO_OFFER".equals(offerId)) {
            var offer = context.getOffers().get(offerId);
            if (offer != null) {
                int offerX = startX + 30;
                TradeBookLayoutUtils.renderInlineOffer(graphics, offer, offerX, currentY + 6, finalStatus, mouseX,
                        mouseY, scale, context);

                renderCompass(graphics, startX, currentY, px, py, pz, dim, scale);
            }
            currentY += 21;
        } else {
            int offerX = startX + 30;
            int frameX = offerX - 3;
            int frameY = currentY - 5;
            TradeBookLayoutUtils.renderOfferFrame(graphics, frameX, frameY);

            String noOfferStr = Component.translatable("gui.marketblocks.trade_book.active.no_offer").getString();
            int noOfferWidth = context.getFont().width(noOfferStr);
            int noOfferX = frameX + (96 - noOfferWidth) / 2;

            graphics.text(context.getFont(), noOfferStr, noOfferX, currentY + 6, 0xFFE0E0E0, true);

            renderCompass(graphics, startX, currentY, px, py, pz, dim, scale);
            currentY += 21;
        }

        currentY += 4;
        String coords = px + ", " + py + ", " + pz;
        int coordsWidth = context.getFont().width(coords);
        int coordsX = startX + (lineWidth - coordsWidth) / 2;

        if (canTeleport) {
            graphics.text(context.getFont(), coords, coordsX, currentY, 0xFF5555FF, false);

            int scaledX = (int) (coordsX * scale);
            int scaledY = (int) (currentY * scale);
            int scaledW = (int) (coordsWidth * scale);
            int scaledH = Math.max(1, (int) (9 * scale));

            context.addActiveZone(new InteractiveZone(scaledX, scaledY, scaledW, scaledH, () -> {
                context.setNextHoveredObject("tp_" + px + "_" + py + "_" + pz);
                context.addTooltip(() -> graphics.setTooltipForNextFrame(context.getFont(),
                        Component.translatable("gui.marketblocks.trade_book.active.hover_tp"), mouseX, mouseY));
            }, () -> {
                NetworkHandler.sendToServer(new TeleportRequestPacket(shopId));
                Minecraft.getInstance().gui.setScreen(null);
            }));
        } else {
            graphics.text(context.getFont(), coords, coordsX, currentY, 0xFF555555, false);
        }

        int lineY = currentY + 9;
        if (lineY <= (int) (156 / scale)) {
            graphics.fill(startX, lineY, startX + lineWidth, lineY + 1, 0x33000000);
        }
    }

    private void renderCompass(GuiGraphicsExtractor graphics, int startX, int currentY, int px, int py, int pz, String dim,
            float scale) {
        ItemStack compass = new ItemStack(Items.COMPASS);
        try {
            GlobalPos globalPos = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, Identifier.parse(dim)),
                    new BlockPos(px, py, pz));
            compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(globalPos), true));
        } catch (Exception ignored) {
        }

        int compassX = startX + (int) (TradeBookLayoutUtils.TEXT_WIDTH / scale) - 25;
        TradeBookLayoutUtils.renderScaledIcon(graphics, compass, compassX, currentY + 2, 0.75f / scale);
    }
}
