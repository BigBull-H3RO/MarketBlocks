package de.bigbull.marketblocks.feature.trader.item;

import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.config.MarketplaceConfig;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.trader.data.NpcEconomySavedData;
import de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager;
import de.bigbull.marketblocks.feature.trader.network.TradeBookOpenPacket;
import de.bigbull.marketblocks.network.NetworkHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Interactive Trade Book item that collects server shop statistics and opens the Trade Book GUI.
 */
public class TradeBookItem extends Item {
    private static final int MAX_SHOPS_PER_SECTION = 128;
    private static final int MAX_TRENDS = 64;
    private static final ThreadLocal<DecimalFormat> COMPACT_FORMAT =
            ThreadLocal.withInitial(() -> new DecimalFormat("#.#", DecimalFormatSymbols.getInstance(Locale.US)));
    private static final ThreadLocal<DecimalFormat> TREND_VALUE_FORMAT =
            ThreadLocal.withInitial(() -> new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    public TradeBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            Map<String, TradeBookOpenPacket.ShopOfferData> offers = new HashMap<>();
            List<Component> pages = createDynamicPages(serverPlayer, offers);
            NetworkHandler.sendToPlayer(serverPlayer, new TradeBookOpenPacket(pages, offers));
            return InteractionResultHolder.success(itemStack);
        }
        return InteractionResultHolder.consume(itemStack);
    }

    private List<Component> createDynamicPages(ServerPlayer player,
            Map<String, TradeBookOpenPacket.ShopOfferData> offers) {
        List<Component> pages = new ArrayList<>();

        // +2 because TOC is inserted at index 0 and CHANGE_PAGE uses 1-based page numbers
        int guideIntroStart = pages.size() + 2;
        TradeBookGuidePages.addGuidePages(pages);

        ShopDirectorySavedData shopData = ShopDirectorySavedData.get(player.serverLevel());
        List<ShopDirectorySavedData.ShopEntry> allShops = shopData.getShops();

        List<ShopDirectorySavedData.ShopEntry> openShops = allShops.stream()
                .filter(s -> !s.isClosed())
                .filter(s -> !s.result().isEmpty())
                .toList();

        boolean canTeleport = Config.canPlayerTeleport(player);
        UUID playerUUID = player.getUUID();

        int myShopsStartPage = pages.size() + 2;
        addMyShopsPages(pages, allShops, playerUUID, canTeleport, offers);

        int shopDirStartPage = pages.size() + 2;
        addShopDirectoryPages(pages, openShops, canTeleport, offers);

        int shopLeaderStartPage = pages.size() + 2;
        addShopLeaderboardPages(pages, openShops);

        boolean marketplaceEnabled = MarketplaceConfig.ENABLE_MARKETPLACE.get();
        int marketLeaderStartPage = -1;
        if (marketplaceEnabled) {
            marketLeaderStartPage = pages.size() + 2;
            addMarketplaceLeaderboardPages(pages, offers);
        }

        int trendsStartPage = pages.size() + 2;
        addNpcTrendsPages(pages, player);

        MutableComponent toc = Component.translatable("gui.marketblocks.trade_book.toc.header")
                .withStyle(style -> style.withColor(ChatFormatting.GOLD)
                        .withInsertion("PAGE_SCALE:0.75"))
                .append(Component.translatable("gui.marketblocks.trade_book.toc.subheader")
                        .withStyle(ChatFormatting.BLACK, ChatFormatting.ITALIC));

        toc.append(Component.literal("   ").withStyle(s -> s.withInsertion("TOC_ICON:intro")))
                .append(buildTocEntry(
                        "gui.marketblocks.trade_book.toc.guide.intro",
                        "gui.marketblocks.trade_book.toc.guide.intro.tooltip",
                        guideIntroStart, ChatFormatting.DARK_GREEN));

        toc.append(Component.literal("   ").withStyle(s -> s.withInsertion("TOC_ICON:my_shops")))
                .append(buildTocEntry(
                        "gui.marketblocks.trade_book.toc.my_shops",
                        "gui.marketblocks.trade_book.toc.my_shops.tooltip",
                        myShopsStartPage, ChatFormatting.DARK_AQUA));

        toc.append(Component.literal("   ").withStyle(s -> s.withInsertion("TOC_ICON:active_shops")))
                .append(buildTocEntry(
                        "gui.marketblocks.trade_book.toc.active_shops",
                        "gui.marketblocks.trade_book.toc.active_shops.tooltip",
                        shopDirStartPage, ChatFormatting.BLUE));

        toc.append(Component.literal("   ").withStyle(s -> s.withInsertion("TOC_ICON:shop_stats")))
                .append(buildTocEntry(
                        "gui.marketblocks.trade_book.toc.shop_stats",
                        "gui.marketblocks.trade_book.toc.shop_stats.tooltip",
                        shopLeaderStartPage, ChatFormatting.DARK_BLUE));

        if (marketplaceEnabled && marketLeaderStartPage > 0) {
            toc.append(Component.literal("   ").withStyle(s -> s.withInsertion("TOC_ICON:market_stats")))
                    .append(buildTocEntry(
                            "gui.marketblocks.trade_book.toc.market_stats",
                            "gui.marketblocks.trade_book.toc.market_stats.tooltip",
                            marketLeaderStartPage, ChatFormatting.DARK_PURPLE));
        }

        toc.append(Component.literal("   ").withStyle(s -> s.withInsertion("TOC_ICON:trends")))
                .append(buildTocEntry(
                        "gui.marketblocks.trade_book.toc.trends",
                        "gui.marketblocks.trade_book.toc.trends.tooltip",
                        trendsStartPage, ChatFormatting.DARK_RED));

        pages.add(0, toc);
        return pages;
    }

    private MutableComponent buildTocEntry(String textKey, String tooltipKey, int pageNum, ChatFormatting color) {
        return Component.translatable(textKey)
                .withStyle(style -> style.withColor(color)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE,
                                String.valueOf(pageNum)))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.translatable(tooltipKey))))
                .append(Component.literal(" [" + pageNum + "]")
                        .withStyle(s -> s.withColor(ChatFormatting.GRAY)
                                .withUnderlined(false)
                                .withClickEvent(new ClickEvent(
                                        ClickEvent.Action.CHANGE_PAGE,
                                        String.valueOf(pageNum)))
                                .withInsertion("SPACING:4")))
                .append(Component.literal("\n"));
    }

    private void addMyShopsPages(List<Component> pages, List<ShopDirectorySavedData.ShopEntry> allShops,
            UUID playerUUID, boolean canTeleport, Map<String, TradeBookOpenPacket.ShopOfferData> offers) {
        List<ShopDirectorySavedData.ShopEntry> myShops = allShops.stream()
                .filter(s -> playerUUID.equals(s.ownerUUID()))
                .limit(MAX_SHOPS_PER_SECTION)
                .toList();

        if (myShops.isEmpty()) {
            MutableComponent emptyPage = Component
                    .translatable("gui.marketblocks.trade_book.my_shops.title")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable("gui.marketblocks.trade_book.my_shops.empty")
                            .withStyle(ChatFormatting.GRAY));
            pages.add(emptyPage);
            return;
        }

        MutableComponent page = Component.translatable("gui.marketblocks.trade_book.my_shops.title")
                .withStyle(ChatFormatting.GOLD);

        for (ShopDirectorySavedData.ShopEntry shop : myShops) {
            renderShopEntry(page, shop, canTeleport, offers, "my_shop");
        }
        pages.add(page);
    }

    private void addShopDirectoryPages(List<Component> pages, List<ShopDirectorySavedData.ShopEntry> openShops,
            boolean canTeleport, Map<String, TradeBookOpenPacket.ShopOfferData> offers) {
        if (openShops.isEmpty()) {
            MutableComponent emptyPage = Component
                    .translatable("gui.marketblocks.trade_book.active.title")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable("gui.marketblocks.trade_book.shops.empty")
                            .withStyle(ChatFormatting.GRAY));
            pages.add(emptyPage);
            return;
        }

        MutableComponent page = Component.translatable("gui.marketblocks.trade_book.active.title")
                .withStyle(ChatFormatting.GOLD);

        int count = 0;
        for (ShopDirectorySavedData.ShopEntry shop : openShops) {
            if (count >= MAX_SHOPS_PER_SECTION) {
                break;
            }
            renderShopEntry(page, shop, canTeleport, offers, "dir_shop");
            count++;
        }
        pages.add(page);
    }

    private void renderShopEntry(MutableComponent page, ShopDirectorySavedData.ShopEntry shop, boolean canTeleport,
            Map<String, TradeBookOpenPacket.ShopOfferData> offers, String prefix) {
        String shopNameFull = sanitizeMarkerField(ShopDirectorySavedData.formatShopName(shop.shopName(), shop.shopId()));
        String ownerFull;
        if (shop.isAdminShop()) {
            ownerFull = Component.translatable("marketblocks.jade.status.admin_shop").getString();
        } else if (shop.ownerName() != null && !shop.ownerName().isEmpty()) {
            ownerFull = shop.ownerName();
        } else {
            ownerFull = Component.translatable("gui.marketblocks.trade_book.active.unknown_owner").getString();
        }
        ownerFull = sanitizeMarkerField(ownerFull);
        String compactSales = formatCompactNumber(shop.totalSales());
        boolean isClosed = shop.isClosed();

        String offerId = "NO_OFFER";
        String finalStatus = "NO_OFFER";

        if (!shop.result().isEmpty()) {
            String sanitizedShopId = sanitizeMarkerField(shop.shopId());
            String candidateId = "shop_" + sanitizedShopId;
            if (offers.containsKey(candidateId) || offers.size() < 512) {
                offerId = candidateId;
                offers.computeIfAbsent(offerId, k -> new TradeBookOpenPacket.ShopOfferData(
                        shop.payment1().copy(), shop.payment2().copy(), shop.result().copy()));
            }
            finalStatus = "OK";
            if (shop.isOutOfStock()) {
                finalStatus = "OUT_OF_STOCK";
            } else if (shop.isOutputFull()) {
                finalStatus = "OUTPUT_FULL";
            }
        }

        BlockPos pos = shop.pos().pos();
        String dim = sanitizeMarkerField(shop.pos().dimension().location().toString());
        String shopId = sanitizeMarkerField(shop.shopId());

        String marker = String.join("||",
                "SHOP_ENTRY",
                prefix,
                shopNameFull,
                ownerFull,
                compactSales,
                String.valueOf(isClosed),
                offerId,
                finalStatus,
                String.valueOf(pos.getX()),
                String.valueOf(pos.getY()),
                String.valueOf(pos.getZ()),
                dim,
                String.valueOf(canTeleport),
                shopId,
                shop.ownerUUID() != null ? shop.ownerUUID().toString() : "",
                String.valueOf(shop.isAdminShop()));

        page.append(Component.literal("\u00A0")
                .withStyle(style -> style.withInsertion("BLOCK_START")));
        page.append(Component.literal("\u00A0")
                .withStyle(style -> style.withInsertion(marker)));
        page.append(Component.literal("\u00A0\n")
                .withStyle(style -> style.withInsertion("DIVIDER")));
    }

    private static class PlayerSales {
        final UUID uuid;
        String name;
        int sales;
        int shopCount;

        PlayerSales(UUID uuid, String name, int sales) {
            this.uuid = uuid;
            this.name = name;
            this.sales = sales;
            this.shopCount = 0;
        }

        void addSales(int amount) {
            this.sales += amount;
        }

        void incrementShopCount() {
            this.shopCount++;
        }
    }

    private void addShopLeaderboardPages(List<Component> pages, List<ShopDirectorySavedData.ShopEntry> openShops) {
        int maxEntries = 20;
        String unknownOwner = Component.translatable("gui.marketblocks.trade_book.active.unknown_owner").getString();

        Map<UUID, PlayerSales> salesMap = new HashMap<>();
        for (ShopDirectorySavedData.ShopEntry shop : openShops) {
            if (shop.isAdminShop()) {
                continue;
            }
            UUID ownerId = shop.ownerUUID();
            if (ownerId == null) {
                continue;
            }
            String ownerName = shop.ownerName() != null && !shop.ownerName().isEmpty()
                    ? shop.ownerName()
                    : unknownOwner;
            PlayerSales stats = salesMap.computeIfAbsent(ownerId, id -> new PlayerSales(ownerId, ownerName, 0));
            stats.addSales(shop.totalSales());
            stats.name = ownerName;
            stats.incrementShopCount();
        }

        List<PlayerSales> sortedPlayers = new ArrayList<>(salesMap.values());
        sortedPlayers.sort((a, b) -> Integer.compare(b.sales, a.sales));

        if (sortedPlayers.isEmpty()) {
            MutableComponent emptyPage = Component.translatable("gui.marketblocks.trade_book.shops.title")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable("gui.marketblocks.trade_book.shops.empty")
                            .withStyle(ChatFormatting.GRAY));
            pages.add(emptyPage);
            return;
        }

        int totalEntries = Math.min(maxEntries, sortedPlayers.size());
        MutableComponent page = Component.translatable("gui.marketblocks.trade_book.shops.title")
                .withStyle(style -> style.withColor(ChatFormatting.GOLD)
                        .withInsertion("PAGE_SCALE:0.75"));

        for (int j = 0; j < totalEntries; j++) {
            PlayerSales player = sortedPlayers.get(j);
            String displayNameFull = sanitizeMarkerField(player.name);
            String compactShops = formatCompactNumber(player.shopCount);
            String compactSales = formatCompactNumber(player.sales);
            String payload = String.format(Locale.ROOT, "TOP_SELLER_ENTRY||%d||%s||%s||%s||%s",
                    j, displayNameFull, compactShops, compactSales, player.uuid != null ? player.uuid.toString() : "");
            page.append(Component.literal("\u00A0\n")
                    .withStyle(style -> style.withInsertion(payload)));
        }
        pages.add(page);
    }

    private void addMarketplaceLeaderboardPages(List<Component> pages,
            Map<String, TradeBookOpenPacket.ShopOfferData> offers) {
        int maxEntries = 10;

        List<MarketplaceOffer> marketOffers = new ArrayList<>();
        MarketplaceManager.get().snapshot().pages().forEach(p -> {
            for (MarketplaceOffer offer : p.offers()) {
                if (offer.runtimeState().lifetimePurchases() > 0) {
                    marketOffers.add(offer);
                }
            }
        });
        marketOffers.sort((a, b) -> Integer.compare(b.runtimeState().lifetimePurchases(),
                a.runtimeState().lifetimePurchases()));

        if (marketOffers.isEmpty()) {
            MutableComponent emptyPage = Component
                    .translatable("gui.marketblocks.trade_book.marketplace.title")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable("gui.marketblocks.trade_book.marketplace.empty")
                            .withStyle(ChatFormatting.GRAY));
            pages.add(emptyPage);
            return;
        }

        int totalEntries = Math.min(maxEntries, marketOffers.size());
        MutableComponent page = Component.translatable("gui.marketblocks.trade_book.marketplace.title")
                .withStyle(ChatFormatting.GOLD);

        for (int j = 0; j < totalEntries; j++) {
            MarketplaceOffer offer = marketOffers.get(j);
            String resultName = sanitizeMarkerField(offer.result().getHoverName().getString());

            String offerId = "market_leader_" + j;
            if (offers.size() < 512) {
                List<ItemStack> payments = offer.effectivePayments();
                ItemStack p1 = payments.size() > 0 ? payments.get(0) : ItemStack.EMPTY;
                ItemStack p2 = payments.size() > 1 ? payments.get(1) : ItemStack.EMPTY;
                offers.put(offerId, new TradeBookOpenPacket.ShopOfferData(p1.copy(), p2.copy(),
                        offer.result().copy()));
            } else {
                offerId = "NO_OFFER";
            }

            boolean saleActive = offer.runtimeState().isSaleActive();
            double salePercent = offer.runtimeState().salePercent().orElse(0.0);
            String payload = String.format(Locale.US,
                    "MARKET_TOP_ENTRY||%d||%s||%d||%s||%b||%.2f",
                    j, resultName, offer.runtimeState().lifetimePurchases(), offerId, saleActive,
                    salePercent);

            page.append(Component.literal("\u00A0\n")
                    .withStyle(style -> style.withInsertion(payload)));
        }
        pages.add(page);
    }

    private void addNpcTrendsPages(List<Component> pages, ServerPlayer player) {
        NpcEconomySavedData economyData = NpcEconomySavedData.get(player.serverLevel());
        Map<Item, Double> baseValues = TraderEconomyManager.get().getBaseValues();

        Set<Item> itemSet = new LinkedHashSet<>(baseValues.keySet());
        itemSet.addAll(economyData.getSaturatedItems());
        List<Item> allItems = new ArrayList<>(itemSet);

        Map<Item, Double> multiplierCache = new HashMap<>();
        List<Item> changedItems = new ArrayList<>();

        for (Item item : allItems) {
            double mult = economyData.getDemandMultiplier(item, player.serverLevel());
            multiplierCache.put(item, mult);
            int percent = (int) Math.round(mult * 100);
            if (percent != 100) {
                changedItems.add(item);
            }
        }

        changedItems.sort((a, b) -> Double.compare(multiplierCache.get(b), multiplierCache.get(a)));

        if (changedItems.isEmpty()) {
            MutableComponent emptyPage = Component.translatable("gui.marketblocks.trade_book.trends.title")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.translatable("gui.marketblocks.trade_book.trends.stable")
                            .withStyle(ChatFormatting.DARK_GREEN));
            pages.add(emptyPage);
        } else {
            MutableComponent trendsPage = Component
                    .translatable("gui.marketblocks.trade_book.trends.title")
                    .withStyle(style -> style.withColor(ChatFormatting.GOLD)
                            .withInsertion("PAGE_SCALE:0.85"));

            int limit = Math.min(MAX_TRENDS, changedItems.size());
            for (int j = 0; j < limit; j++) {
                Item item = changedItems.get(j);
                double mult = multiplierCache.get(item);
                int percent = (int) Math.round(mult * 100);
                String sign = percent >= 100 ? "▲" : "▼";
                String itemName = sanitizeMarkerField(item.getDescription().getString());

                Double baseValObj = baseValues.get(item);
                double baseVal;
                if (baseValObj != null) {
                    baseVal = baseValObj;
                } else {
                    Double evaluated = TraderEconomyManager.get().evaluateItem(
                            item,
                            player.serverLevel().getRecipeManager(),
                            player.serverLevel().registryAccess(),
                            null);
                    baseVal = evaluated != null ? evaluated : 0.0;
                }
                double currentVal = baseVal * mult;
                String baseFormatted = TREND_VALUE_FORMAT.get().format(baseVal);
                String currentFormatted = TREND_VALUE_FORMAT.get().format(currentVal);
                int colorHex = percent >= 100 ? 0x00AA00 : 0xAA0000;
                String payload = String.format(Locale.ROOT, "TREND_ENTRY||%s||%s||%d||%d||%s||%s",
                        sign, itemName, percent, colorHex, baseFormatted, currentFormatted);
                trendsPage.append(Component.literal("\u00A0\n")
                        .withStyle(style -> style.withInsertion(payload)));
            }
            pages.add(trendsPage);
        }
    }

    private static String sanitizeMarkerField(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.replace("|", "").replace('\r', ' ').replace('\n', ' ').trim();
    }

    private String formatCompactNumber(int number) {
        if (number >= 1000000) {
            return COMPACT_FORMAT.get().format(number / 1000000.0) + "M";
        }
        if (number >= 1000) {
            return COMPACT_FORMAT.get().format(number / 1000.0) + "k";
        }
        return String.valueOf(number);
    }
}
