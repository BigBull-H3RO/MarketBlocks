package de.bigbull.marketblocks.core.command;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;
import de.bigbull.marketblocks.core.data.MarketplaceLinkSavedData;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplacePage;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceRuntimeMath;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Handles {@code /marketblocks admin} subcommands for operators.
 */
public final class MarketplaceAdminCommand {

    private static final String EDIT_MODE_ENABLED_KEY = "message.marketblocks.marketplace.edit_mode_enabled";
    private static final String EDIT_MODE_DISABLED_KEY = "message.marketblocks.marketplace.edit_mode_disabled";
    private static final double BLOCK_RAYCAST_RANGE = 5.0D;

    private static final SuggestionProvider<CommandSourceStack> OFFER_SALE_SET_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, context, builder) -> {
        suggestMarketplaceOffers(builder, false);
        return builder.buildFuture();
    });

    private static final SuggestionProvider<CommandSourceStack> OFFER_SALE_REMOVE_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, context, builder) -> {
        suggestMarketplaceOffers(builder, true);
        return builder.buildFuture();
    });

    private static final SuggestionProvider<CommandSourceStack> LINK_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, context, builder) -> {
        String input = builder.getRemainingLowerCase();
        ServerLevel overworld = server.overworld();
        ResourceKey<Level> currentDimension = context.getSource().level() != null
                ? context.getSource().level().dimension()
                : overworld.dimension();
        for (Map.Entry<GlobalPos, MarketplaceLinkSavedData.LinkInfo> entry : MarketplaceLinkSavedData
                .get(overworld).getLinkedBlocks().entrySet()) {
            String name = entry.getValue().name;
            if (name != null && !name.isEmpty()) {
                if (matchesSuggestion(name, input)) {
                    builder.suggest(StringArgumentType.escapeIfRequired(name));
                }
            } else {
                BlockPos pos = entry.getKey().pos();
                String coordName = pos.getX() + "_" + pos.getY() + "_" + pos.getZ();
                String key = entry.getKey().dimension().equals(currentDimension)
                        ? coordName
                        : entry.getKey().dimension().identifier() + "@" + coordName;
                if (matchesSuggestion(key, input)) {
                    builder.suggest(StringArgumentType.escapeIfRequired(key));
                }
            }
        }
        return builder.buildFuture();
    });

    private static final SuggestionProvider<CommandSourceStack> ADMIN_SHOP_ID_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, context, builder) -> {
        suggestAdminShopIds(server.overworld(), builder, false);
        return builder.buildFuture();
    });

    private static final SuggestionProvider<CommandSourceStack> ADMIN_SHOP_SALE_SET_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, context, builder) -> {
        suggestAdminShopIds(server.overworld(), builder, true);
        return builder.buildFuture();
    });

    private static final SuggestionProvider<CommandSourceStack> PLAYER_AND_ADMIN_SHOP_SUGGESTIONS = SuggestionProviders.serverOnly(
            (server, context, builder) -> {
        String input = builder.getRemainingLowerCase();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String playerName = player.getGameProfile().name();
            if (matchesSuggestion(playerName, input)) {
                builder.suggest(playerName);
            }
        }
        suggestAdminShopIds(server.overworld(), builder, false);
        return builder.buildFuture();
    });

    private static void suggestAdminShopIds(ServerLevel level, SuggestionsBuilder builder, boolean requireOffer) {
        String input = builder.getRemainingLowerCase();
        String cleanInput = input.startsWith("#") ? input.substring(1) : input;
        ShopDirectorySavedData data = ShopDirectorySavedData.get(level);
        for (ShopDirectorySavedData.ShopEntry entry : data.getShops()) {
            if (!entry.isAdminShop() || entry.shopId() == null || entry.shopId().isEmpty()) {
                continue;
            }
            if (requireOffer && (entry.result() == null || entry.result().isEmpty())) {
                continue;
            }
            if (!matchesSuggestion(entry.shopId(), cleanInput)) {
                continue;
            }
            String shopLabel = entry.shopName() != null && !entry.shopName().isEmpty() ? entry.shopName() : "AdminShop";
            String offerText = entry.result() != null && !entry.result().isEmpty()
                    ? " (" + formatItemLabel(entry.result()) + ")"
                    : "";
            builder.suggest(entry.shopId(), new LiteralMessage("#" + entry.shopId() + " | " + shopLabel + offerText));
        }
    }

    private static void suggestMarketplaceOffers(SuggestionsBuilder builder, boolean activeSaleOnly) {
        String input = builder.getRemainingLowerCase();
        MarketplaceData data = MarketplaceManager.get().snapshot();
        for (MarketplacePage page : data.pages()) {
            List<MarketplaceOffer> offers = page.offers();
            for (int i = 0; i < offers.size(); i++) {
                MarketplaceOffer offer = offers.get(i);
                boolean saleActive = offer.runtimeState().isSaleActive();
                if (activeSaleOnly && !saleActive) {
                    continue;
                }
                String suggestionKey = buildOfferSuggestionKey(page, i + 1, offer);
                if (!matchesSuggestion(suggestionKey, input)
                        && !offer.id().toString().toLowerCase(Locale.ROOT).startsWith(input)) {
                    continue;
                }
                List<ItemStack> payments = offer.originalPayments();
                ItemStack payment1 = !payments.isEmpty() ? payments.get(0) : ItemStack.EMPTY;
                ItemStack payment2 = payments.size() > 1 ? payments.get(1) : ItemStack.EMPTY;
                String saleSuffix = saleActive
                        ? " [Sale: " + formatPercent(offer.runtimeState().salePercent().orElse(0.0)) + "]"
                        : "";
                String tooltip = page.name() + " #" + (i + 1) + " | " + formatItemLabel(offer.result())
                        + " (Price: " + formatPayments(payment1, payment2) + ")" + saleSuffix;
                builder.suggest(quoteArgument(suggestionKey), new LiteralMessage(tooltip));
            }
        }
    }

    private MarketplaceAdminCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("admin")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("editmode")
                        .executes(context -> {
                            if (context.getSource().getEntity() instanceof ServerPlayer player) {
                                boolean next = MarketplaceManager.get().toggleEditMode(player);
                                sendEditModeFeedback(context.getSource(), player, next);
                                return 1;
                            }
                            context.getSource().sendFailure(
                                    Component.translatable("command.marketblocks.editmode.player_only"));
                            return 0;
                        })
                        .then(Commands.argument("enabled", BooleanArgument.bool())
                                .executes(context -> {
                                    boolean enabled = BooleanArgument.getBool(context, "enabled");
                                    if (context.getSource().getEntity() instanceof ServerPlayer player) {
                                        MarketplaceManager.get().setEditMode(player, enabled);
                                        sendEditModeFeedback(context.getSource(), player, enabled);
                                        return 1;
                                    }
                                    context.getSource().sendFailure(
                                            Component.translatable("command.marketblocks.editmode.player_only"));
                                    return 0;
                                })
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(context -> {
                                            boolean enabled = BooleanArgument.getBool(context, "enabled");
                                            Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
                                            int updated = 0;
                                            for (ServerPlayer target : targets) {
                                                if (enabled && !target.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                                                    context.getSource().sendFailure(Component.literal(
                                                            target.getName().getString()
                                                                    + " lacks operator permission (level 2) for edit mode."));
                                                    continue;
                                                }
                                                MarketplaceManager.get().setEditMode(target, enabled);
                                                sendEditModeFeedback(context.getSource(), target, enabled);
                                                updated++;
                                            }
                                            return updated;
                                        }))))
                .then(Commands.literal("reload")
                        .executes(context -> {
                            TomlConfigManager.loadAll();
                            TomlConfigManager.syncToAll(context.getSource().getServer());
                            MarketplaceManager.ReloadResult marketplaceReload = MarketplaceManager.get().reload();
                            TraderEconomyManager.get().load();
                            if (!marketplaceReload.success()) {
                                context.getSource().sendFailure(Component.translatable(
                                        "command.marketblocks.reload.marketplace_failed",
                                        marketplaceReload.errorMessage() != null ? marketplaceReload.errorMessage() : "unknown error"));
                                return 0;
                            }
                            context.getSource().sendSuccess(
                                    () -> Component.translatable("command.marketblocks.reload.success"), true);
                            if (marketplaceReload.hasWarnings()) {
                                context.getSource().sendSuccess(
                                        () -> Component.translatable(
                                                "command.marketblocks.reload.marketplace_warnings",
                                                marketplaceReload.skippedPages(),
                                                marketplaceReload.skippedOffers()),
                                        false);
                            }
                            return 1;
                        }))
                .then(Commands.literal("resetlimits")
                        .executes(MarketplaceAdminCommand::executeResetAllLimits)
                        .then(Commands.literal("daily")
                                .executes(MarketplaceAdminCommand::executeResetAllDailyLimits)
                                .then(Commands.argument("target", StringArgument.string())
                                        .suggests(PLAYER_AND_ADMIN_SHOP_SUGGESTIONS)
                                        .executes(context -> executeResetDailyTarget(
                                                context, StringArgument.getString(context, "target")))))
                        .then(Commands.literal("stock")
                                .executes(MarketplaceAdminCommand::executeResetAllStockLimits)
                                .then(Commands.argument("shop_id", StringArgument.string())
                                        .suggests(ADMIN_SHOP_ID_SUGGESTIONS)
                                        .executes(context -> executeResetStockForShop(
                                                context, StringArgument.getString(context, "shop_id")))))
                        .then(Commands.argument("target", StringArgument.string())
                                .suggests(PLAYER_AND_ADMIN_SHOP_SUGGESTIONS)
                                .executes(context -> executeResetTarget(
                                        context, StringArgument.getString(context, "target")))))
                .then(Commands.literal("marketplace")
                        .then(Commands.literal("link")
                                .executes(context -> linkBlock(context, null, null))
                                .then(Commands.argument("name", StringArgument.string())
                                        .executes(context -> linkBlock(context,
                                                StringArgument.getString(context, "name"), null))
                                        .then(Commands.argument("tp_pos", Vec3Argument.vec3())
                                                .executes(context -> linkBlock(context,
                                                        StringArgument.getString(context, "name"),
                                                        Vec3Argument.getVec3(context, "tp_pos"))))))
                        .then(Commands.literal("unlink")
                                .executes(MarketplaceAdminCommand::executeMarketplaceUnlink)
                                .then(Commands.argument("name", StringArgument.string())
                                        .suggests(LINK_SUGGESTIONS)
                                        .executes(MarketplaceAdminCommand::executeMarketplaceUnlinkByName))))
                .then(Commands.literal("sale")
                        .then(Commands.literal("marketplace")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("offer", StringArgument.string())
                                                .suggests(OFFER_SALE_SET_SUGGESTIONS)
                                                .then(Commands.argument("percent", DoubleArgument.doubleArg(MarketplaceRuntimeMath.MIN_SALE_PERCENT, MarketplaceRuntimeMath.MAX_SALE_PERCENT))
                                                        .then(Commands.argument("duration_minutes", IntegerArgument.integer(1))
                                                                .executes(context -> executeSaleSet(
                                                                        context,
                                                                        StringArgument.getString(context, "offer"),
                                                                        DoubleArgument.getDouble(context, "percent"),
                                                                        IntegerArgument.getInteger(context, "duration_minutes")))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("offer", StringArgument.string())
                                                .suggests(OFFER_SALE_REMOVE_SUGGESTIONS)
                                                .executes(MarketplaceAdminCommand::executeMarketplaceSaleRemove))))
                        .then(Commands.literal("shop")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("shop_id", StringArgument.string())
                                                .suggests(ADMIN_SHOP_SALE_SET_SUGGESTIONS)
                                                .then(Commands.argument("percent", DoubleArgument.doubleArg(MarketplaceRuntimeMath.MIN_SALE_PERCENT, MarketplaceRuntimeMath.MAX_SALE_PERCENT))
                                                        .then(Commands.argument("duration_minutes", IntegerArgument.integer(1))
                                                                .executes(context -> executeShopSaleSet(
                                                                        context,
                                                                        StringArgument.getString(context, "shop_id"),
                                                                        DoubleArgument.getDouble(context, "percent"),
                                                                        IntegerArgument.getInteger(context, "duration_minutes")))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("shop_id", StringArgument.string())
                                                .suggests(ADMIN_SHOP_ID_SUGGESTIONS)
                                                .executes(MarketplaceAdminCommand::executeShopSaleRemove)))));
    }

    private static int executeResetAllLimits(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MarketplaceManager.get().resetAllLimits();
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(source.getLevel());
        long seq = directory.recordAllLimitsReset();
        forEachLoadedAdminShop(source, directory, be -> be.resetAllAdminLimits(seq, seq));
        source.sendSuccess(() -> Component.translatable("command.marketblocks.resetlimits.all.success"), true);
        return 1;
    }

    private static int executeResetAllDailyLimits(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MarketplaceManager.get().resetAllDailyLimits();
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(source.getLevel());
        long seq = directory.recordGlobalDailyReset();
        forEachLoadedAdminShop(source, directory, be -> be.resetAdminDailyLimits(seq));
        source.sendSuccess(() -> Component.translatable("command.marketblocks.resetlimits.daily.all.success"), true);
        return 1;
    }

    private static int executeResetTarget(CommandContext<CommandSourceStack> context, String rawTarget) {
        CommandSourceStack source = context.getSource();
        if (!rawTarget.startsWith("#")) {
            ServerPlayer onlinePlayer = source.getServer().getPlayerList().getPlayerByName(rawTarget);
            if (onlinePlayer != null) {
                return executeResetDailyLimitsForPlayer(context, onlinePlayer);
            }
        }
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(source.getLevel());
        ShopDirectorySavedData.ShopEntry shop = directory.getAdminShopById(rawTarget);
        if (shop != null) {
            long seq = directory.recordShopAllLimitsReset(shop.pos());
            withLoadedAdminShop(source, shop, be -> be.resetAllAdminLimits(seq, seq));
            source.sendSuccess(
                    () -> Component.translatable("command.marketblocks.resetlimits.shop.all.success",
                            formatAdminShopLabel(shop)),
                    true);
            return 1;
        }
        UUID offlineUuid = tryParseUuid(rawTarget);
        if (offlineUuid != null) {
            return executeResetDailyLimitsForPlayerId(source, offlineUuid, Component.literal(rawTarget));
        }
        source.sendFailure(Component.translatable("command.marketblocks.resetlimits.target_not_found", rawTarget));
        return 0;
    }

    private static int executeResetDailyTarget(CommandContext<CommandSourceStack> context, String rawTarget) {
        CommandSourceStack source = context.getSource();
        if (!rawTarget.startsWith("#")) {
            ServerPlayer onlinePlayer = source.getServer().getPlayerList().getPlayerByName(rawTarget);
            if (onlinePlayer != null) {
                return executeResetDailyLimitsForPlayer(context, onlinePlayer);
            }
        }
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(source.getLevel());
        ShopDirectorySavedData.ShopEntry shop = directory.getAdminShopById(rawTarget);
        if (shop != null) {
            long seq = directory.recordShopDailyReset(shop.pos());
            withLoadedAdminShop(source, shop, be -> be.resetAdminDailyLimits(seq));
            source.sendSuccess(
                    () -> Component.translatable("command.marketblocks.resetlimits.shop.daily.success",
                            formatAdminShopLabel(shop)),
                    true);
            return 1;
        }
        UUID offlineUuid = tryParseUuid(rawTarget);
        if (offlineUuid != null) {
            return executeResetDailyLimitsForPlayerId(source, offlineUuid, Component.literal(rawTarget));
        }
        source.sendFailure(Component.translatable("command.marketblocks.resetlimits.target_not_found", rawTarget));
        return 0;
    }

    private static int executeResetStockForShop(CommandContext<CommandSourceStack> context, String rawShopId) {
        CommandSourceStack source = context.getSource();
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(source.getLevel());
        ShopDirectorySavedData.ShopEntry shop = directory.getAdminShopById(rawShopId);
        if (shop == null) {
            source.sendFailure(Component.translatable("command.marketblocks.resetlimits.shop_not_found", rawShopId));
            return 0;
        }
        long seq = directory.recordShopStockReset(shop.pos());
        withLoadedAdminShop(source, shop, be -> be.resetAdminStockLimits(seq));
        source.sendSuccess(
                () -> Component.translatable("command.marketblocks.resetlimits.shop.stock.success",
                        formatAdminShopLabel(shop)),
                true);
        return 1;
    }

    private static int executeResetDailyLimitsForPlayer(CommandContext<CommandSourceStack> context,
            ServerPlayer target) {
        return executeResetDailyLimitsForPlayerId(context.getSource(), target.getUUID(), target.getDisplayName());
    }

    private static int executeResetDailyLimitsForPlayerId(CommandSourceStack source, UUID playerId,
            Component playerLabel) {
        MarketplaceManager.get().resetLimitsForPlayer(playerId);
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(source.getLevel());
        long seq = directory.recordPlayerDailyReset(playerId);
        forEachLoadedAdminShop(source, directory, be -> be.resetAdminDailyLimitsForPlayer(playerId, seq));
        source.sendSuccess(
                () -> Component.translatable("command.marketblocks.resetlimits.daily.player.success", playerLabel),
                true);
        return 1;
    }

    private static int executeResetAllStockLimits(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MarketplaceManager.get().resetAllStockLimits();
        ShopDirectorySavedData directory = ShopDirectorySavedData.get(source.getLevel());
        long seq = directory.recordStockReset();
        forEachLoadedAdminShop(source, directory, be -> be.resetAdminStockLimits(seq));
        source.sendSuccess(() -> Component.translatable("command.marketblocks.resetlimits.stock.success"), true);
        return 1;
    }

    private static void withLoadedAdminShop(CommandSourceStack source, ShopDirectorySavedData.ShopEntry entry,
            Consumer<SingleOfferShopBlockEntity> action) {
        ServerLevel shopLevel = source.getServer().getLevel(entry.pos().dimension());
        if (shopLevel != null && shopLevel.isLoaded(entry.pos().pos())
                && shopLevel.getBlockEntity(entry.pos().pos()) instanceof SingleOfferShopBlockEntity be) {
            action.accept(be);
        }
    }

    private static String formatAdminShopLabel(ShopDirectorySavedData.ShopEntry entry) {
        if (entry.shopName() != null && !entry.shopName().isBlank()) {
            return entry.shopName() + " (#" + entry.shopId() + ")";
        }
        return "#" + entry.shopId();
    }

    private static UUID tryParseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static void forEachLoadedAdminShop(CommandSourceStack source, ShopDirectorySavedData directory,
            Consumer<SingleOfferShopBlockEntity> action) {
        for (ShopDirectorySavedData.ShopEntry entry : directory.getShops()) {
            if (!entry.isAdminShop()) {
                continue;
            }
            ServerLevel shopLevel = source.getServer().getLevel(entry.pos().dimension());
            if (shopLevel != null && shopLevel.isLoaded(entry.pos().pos())
                    && shopLevel.getBlockEntity(entry.pos().pos()) instanceof SingleOfferShopBlockEntity be) {
                action.accept(be);
            }
        }
    }

    private static int executeMarketplaceSaleRemove(CommandContext<CommandSourceStack> context) {
        if (!Config.ENABLE_SALES.get()) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.disabled"));
            return 0;
        }
        String offerStr = StringArgument.getString(context, "offer");
        UUID offerId = resolveOfferId(offerStr);
        MarketplaceOffer offer = offerId != null ? MarketplaceManager.get().findOffer(offerId) : null;
        if (offer == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.sale.not_found", offerStr));
            return 0;
        }
        boolean success = MarketplaceManager.get().clearOfferSale(offer.id());
        if (success) {
            String itemLabel = formatItemLabel(offer.result());
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.sale.remove.success", itemLabel), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
        return 0;
    }

    private static int executeShopSaleRemove(CommandContext<CommandSourceStack> context) {
        if (!Config.ENABLE_SALES.get()) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.disabled"));
            return 0;
        }
        String shopId = StringArgument.getString(context, "shop_id");
        ShopDirectorySavedData.ShopEntry entry = ShopDirectorySavedData.get(context.getSource().getLevel())
                .getAdminShopById(shopId);
        if (entry == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.resetlimits.shop_not_found", shopId));
            return 0;
        }
        ServerLevel shopLevel = context.getSource().getServer().getLevel(entry.pos().dimension());
        if (shopLevel != null
                && shopLevel.getBlockEntity(entry.pos().pos()) instanceof SingleOfferShopBlockEntity be) {
            be.clearSale();
            String label = entry.result() != null && !entry.result().isEmpty()
                    ? formatItemLabel(entry.result()) + " (#" + entry.shopId() + ")"
                    : formatAdminShopLabel(entry);
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.sale.remove.success", label), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
        return 0;
    }

    private static int executeShopSaleSet(CommandContext<CommandSourceStack> context, String shopId,
            double percent, int durationMinutes) {
        if (!Config.ENABLE_SALES.get()) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.disabled"));
            return 0;
        }
        if (!Double.isFinite(percent) || percent == 0.0) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
            return 0;
        }
        ShopDirectorySavedData.ShopEntry entry = ShopDirectorySavedData.get(context.getSource().getLevel())
                .getAdminShopById(shopId);
        if (entry == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.resetlimits.shop_not_found", shopId));
            return 0;
        }
        if (entry.result() == null || entry.result().isEmpty()) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
            return 0;
        }
        ServerLevel shopLevel = context.getSource().getServer().getLevel(entry.pos().dimension());
        if (shopLevel != null
                && shopLevel.getBlockEntity(entry.pos().pos()) instanceof SingleOfferShopBlockEntity be) {
            be.setSale(percent, durationMinutes * 60L * 20L);
            String label = formatItemLabel(entry.result()) + " (#" + entry.shopId() + ")";
            String percentStr = formatPercent(percent);
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.sale.set.success",
                            label, percentStr, durationMinutes),
                    true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
        return 0;
    }

    private static int executeSaleSet(CommandContext<CommandSourceStack> context, String offerStr,
            double percent, int durationMinutes) {
        if (!Config.ENABLE_SALES.get()) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.disabled"));
            return 0;
        }
        if (!Double.isFinite(percent) || percent == 0.0) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
            return 0;
        }
        UUID offerId = resolveOfferId(offerStr);
        if (offerId == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.sale.not_found", offerStr));
            return 0;
        }
        MarketplaceOffer offer = MarketplaceManager.get().findOffer(offerId);
        if (offer == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.sale.not_found", offerStr));
            return 0;
        }
        boolean success = MarketplaceManager.get().setOfferSale(offerId, percent, durationMinutes * 60000L);
        if (!success) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
            return 0;
        }
        String itemName = formatItemLabel(offer.result());
        String percentStr = formatPercent(percent);
        context.getSource().sendSuccess(
                () -> Component.translatable("command.marketblocks.sale.set.success",
                        itemName, percentStr, durationMinutes),
                true);
        return 1;
    }

    private static boolean matchesSuggestion(String candidate, String inputLower) {
        if (inputLower.isEmpty()) {
            return true;
        }
        String cleanInput = inputLower.startsWith("\"") ? inputLower.substring(1) : inputLower;
        return candidate.toLowerCase(Locale.ROOT).contains(cleanInput);
    }

    private static String quoteArgument(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String deduplicateKey(String baseKey, Map<String, Integer> seenKeys) {
        int count = seenKeys.getOrDefault(baseKey, 0) + 1;
        seenKeys.put(baseKey, count);
        return count > 1 ? baseKey + " (" + count + ")" : baseKey;
    }

    private static String formatItemLabel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        return stack.getCount() + "x " + stack.getHoverName().getString();
    }

    private static String formatPayments(ItemStack payment1, ItemStack payment2) {
        StringBuilder cost = new StringBuilder();
        boolean hasFirst = payment1 != null && !payment1.isEmpty();
        if (hasFirst) {
            cost.append(formatItemLabel(payment1));
        }
        if (payment2 != null && !payment2.isEmpty()) {
            if (hasFirst) {
                cost.append(", ");
            }
            cost.append(formatItemLabel(payment2));
        }
        return cost.toString();
    }

    private static String formatPercent(double percent) {
        double normalized = Math.abs(percent) < 0.05 ? 0.0 : percent;
        String formatted = String.format(Locale.ROOT, "%.1f", normalized);
        if (formatted.endsWith(".0")) {
            formatted = formatted.substring(0, formatted.length() - 2);
        }
        return (normalized > 0 ? "+" : "") + formatted + "%";
    }

    private static String buildOfferSuggestionKey(MarketplacePage page, int slotOneBased, MarketplaceOffer offer) {
        List<ItemStack> payments = offer.originalPayments();
        ItemStack payment1 = !payments.isEmpty() ? payments.get(0) : ItemStack.EMPTY;
        ItemStack payment2 = payments.size() > 1 ? payments.get(1) : ItemStack.EMPTY;
        String priceText = formatPayments(payment1, payment2);
        String base = page.name() + " #" + slotOneBased + ": " + formatItemLabel(offer.result());
        return priceText.isEmpty() ? base : base + " [" + priceText + "]";
    }

    private static String getLegacyOfferKey(MarketplaceOffer offer, MarketplacePage page, Map<String, Integer> seenKeys) {
        return deduplicateKey(page.name() + " - " + formatItemLabel(offer.result()), seenKeys);
    }

    private static UUID resolveOfferId(String offerStr) {
        try {
            return UUID.fromString(offerStr);
        } catch (IllegalArgumentException ignored) {
            MarketplaceData data = MarketplaceManager.get().snapshot();
            String normalized = offerStr.trim().toLowerCase(Locale.ROOT);
            UUID prefixMatch = null;
            int prefixHits = 0;

            Map<String, Integer> seenKeys = new HashMap<>();
            for (MarketplacePage page : data.pages()) {
                List<MarketplaceOffer> offers = page.offers();
                for (int i = 0; i < offers.size(); i++) {
                    MarketplaceOffer offer = offers.get(i);
                    String key = buildOfferSuggestionKey(page, i + 1, offer);
                    if (key.equalsIgnoreCase(offerStr)) {
                        return offer.id();
                    }
                    if (normalized.length() >= 4
                            && offer.id().toString().toLowerCase(Locale.ROOT).startsWith(normalized)) {
                        prefixMatch = offer.id();
                        prefixHits++;
                    }
                }
            }
            if (prefixHits == 1) {
                return prefixMatch;
            }
            for (MarketplacePage page : data.pages()) {
                for (MarketplaceOffer offer : page.offers()) {
                    String legacyKey = getLegacyOfferKey(offer, page, seenKeys);
                    if (legacyKey.equalsIgnoreCase(offerStr)) {
                        return offer.id();
                    }
                }
            }
            return null;
        }
    }

    private static void sendEditModeFeedback(CommandSourceStack source, ServerPlayer target, boolean enabled) {
        if (source.getEntity() == target) {
            source.sendSuccess(
                    () -> Component.translatable(enabled ? EDIT_MODE_ENABLED_KEY : EDIT_MODE_DISABLED_KEY),
                    false);
        } else {
            source.sendSuccess(
                    () -> Component.translatable(
                            enabled ? "command.marketblocks.editmode.target_enabled"
                                    : "command.marketblocks.editmode.target_disabled",
                            target.getDisplayName()),
                    true);
            target.sendSystemMessage(Component
                    .translatable(enabled ? EDIT_MODE_ENABLED_KEY : EDIT_MODE_DISABLED_KEY));
        }
    }

    private static BlockPos raycastBlock(ServerPlayer player) {
        HitResult hit = player.pick(BLOCK_RAYCAST_RANGE, 0.0F, false);
        if (hit.getType() == HitResult.Type.BLOCK) {
            return ((BlockHitResult) hit).getBlockPos();
        }
        return null;
    }

    private static int linkBlock(CommandContext<CommandSourceStack> context, String name, Vec3 tpPos)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        BlockPos pos = raycastBlock(player);
        if (pos == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.link.not_looking_at_block"));
            return 0;
        }
        GlobalPos globalPos = GlobalPos.of(player.level().dimension(), pos);

        Vec3 finalTpPos = tpPos;
        Float finalTpYaw = null;
        Float finalTpPitch = null;
        if (finalTpPos == null) {
            finalTpPos = Vec3.atBottomCenterOf(player.blockPosition());
            finalTpYaw = Direction.fromYRot(player.getYRot()).toYRot();
            finalTpPitch = 0.0f;
        }

        MarketplaceLinkSavedData linkData = MarketplaceLinkSavedData.get(player.level());
        if (linkData.addLink(globalPos, name, finalTpPos, finalTpYaw, finalTpPitch)) {
            linkData.syncToAll(player.level().getServer());
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.link.success"), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.marketblocks.link.already_linked"));
        return 0;
    }

    private static int executeMarketplaceUnlink(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        BlockPos pos = raycastBlock(player);
        if (pos == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.unlink.not_looking_at_block"));
            return 0;
        }
        GlobalPos globalPos = GlobalPos.of(player.level().dimension(), pos);
        MarketplaceLinkSavedData linkData = MarketplaceLinkSavedData.get(player.level());
        if (linkData.removeLink(globalPos)) {
            linkData.syncToAll(player.level().getServer());
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.unlink.success"), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.marketblocks.unlink.not_linked"));
        return 0;
    }

    private static int executeMarketplaceUnlinkByName(CommandContext<CommandSourceStack> context) {
        String name = StringArgument.getString(context, "name");
        ServerLevel level = context.getSource().getLevel();
        MarketplaceLinkSavedData linkData = MarketplaceLinkSavedData.get(level);
        int removed = linkData.removeLinkByName(name, level.dimension());
        if (removed > 0) {
            linkData.syncToAll(level.getServer());
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.unlink.success_name", name),
                    true);
            return 1;
        }
        context.getSource().sendFailure(
                Component.translatable("command.marketblocks.unlink.not_found", name));
        return 0;
    }
}
