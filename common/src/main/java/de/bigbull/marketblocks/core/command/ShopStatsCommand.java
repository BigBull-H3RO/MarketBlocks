package de.bigbull.marketblocks.core.command;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * Handles the {@code /marketblocks stats [shops|marketplace]} command.
 */
public final class ShopStatsCommand {
    private static final int MAX_LEADERBOARD_ENTRIES = 10;

    private ShopStatsCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("stats")
                .executes(context -> {
                    executeShopStats(context);
                    executeMarketplaceStats(context);
                    return 1;
                })
                .then(Commands.literal("shops")
                        .executes(ShopStatsCommand::executeShopStats))
                .then(Commands.literal("marketplace")
                        .executes(ShopStatsCommand::executeMarketplaceStats));
    }

    private static int executeShopStats(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ShopDirectorySavedData data = ShopDirectorySavedData.get(source.getLevel());
        List<ShopDirectorySavedData.ShopEntry> shops = new ArrayList<>(data.getShops());
        shops.sort((a, b) -> Integer.compare(b.totalSales(), a.totalSales()));

        sendLeaderboard(
                source,
                "command.marketblocks.stats.shop.header",
                "command.marketblocks.stats.shop.empty",
                "command.marketblocks.stats.shop.entry",
                shops.size(),
                i -> {
                    ShopDirectorySavedData.ShopEntry shop = shops.get(i);
                    return ShopDirectorySavedData.formatShopName(shop.shopName(), shop.shopId());
                },
                i -> shops.get(i).totalSales());
        return 1;
    }

    private static int executeMarketplaceStats(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<MarketplaceOffer> offers = new ArrayList<>();
        MarketplaceManager.get().snapshot().pages().forEach(page -> offers.addAll(page.offers()));
        offers.sort((a, b) -> Integer.compare(b.runtimeState().lifetimePurchases(), a.runtimeState().lifetimePurchases()));

        sendLeaderboard(
                source,
                "command.marketblocks.stats.marketplace.header",
                "command.marketblocks.stats.marketplace.empty",
                "command.marketblocks.stats.marketplace.entry",
                offers.size(),
                i -> offers.get(i).result().getHoverName().getString(),
                i -> offers.get(i).runtimeState().lifetimePurchases());
        return 1;
    }

    private static void sendLeaderboard(
            CommandSourceStack source,
            String headerKey,
            String emptyKey,
            String entryKey,
            int totalEntries,
            IntFunction<String> nameAt,
            IntUnaryOperator salesAt) {
        source.sendSuccess(() -> Component.translatable(headerKey).withStyle(ChatFormatting.GOLD), false);
        int limit = Math.min(MAX_LEADERBOARD_ENTRIES, totalEntries);
        if (limit == 0) {
            source.sendSuccess(() -> Component.translatable(emptyKey), false);
            return;
        }
        for (int i = 0; i < limit; i++) {
            int rank = i + 1;
            String name = nameAt.apply(i);
            int sales = salesAt.applyAsInt(i);
            source.sendSuccess(() -> Component.translatable(entryKey, rank, name, sales)
                    .withStyle(ChatFormatting.YELLOW), false);
        }
    }
}
