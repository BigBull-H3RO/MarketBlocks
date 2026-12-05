package de.bigbull.marketblocks.core.command;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;
import de.bigbull.marketblocks.core.data.MarketplaceLinkSavedData;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplacePage;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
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

    private static final SuggestionProvider<CommandSourceStack> OFFER_SUGGESTIONS = (context, builder) -> {
        String input = builder.getRemainingLowerCase();
        MarketplaceData data = MarketplaceManager.get().snapshot();
        Map<String, Integer> seenKeys = new HashMap<>();
        for (MarketplacePage page : data.pages()) {
            for (MarketplaceOffer offer : page.offers()) {
                String suggestionKey = getOfferKey(offer, page, seenKeys);
                if (!matchesSuggestion(suggestionKey, input)) {
                    continue;
                }
                List<ItemStack> payments = offer.originalPayments();
                ItemStack payment1 = !payments.isEmpty() ? payments.get(0) : ItemStack.EMPTY;
                ItemStack payment2 = payments.size() > 1 ? payments.get(1) : ItemStack.EMPTY;
                String tooltip = page.name() + " | " + formatItemLabel(offer.result())
                        + " (Price: " + formatPayments(payment1, payment2) + ")";
                builder.suggest(quoteArgument(suggestionKey), new LiteralMessage(tooltip));
            }
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> SHOPSALE_SUGGESTIONS = (context, builder) -> {
        String input = builder.getRemainingLowerCase();
        ShopDirectorySavedData data = ShopDirectorySavedData.get(context.getSource().getLevel());
        Map<String, Integer> seenKeys = new HashMap<>();
        for (ShopDirectorySavedData.ShopEntry entry : data.getShops()) {
            if (!entry.isAdminShop() || entry.result() == null || entry.result().isEmpty()) {
                continue;
            }
            String suggestionKey = getShopKey(entry, seenKeys);
            if (!matchesSuggestion(suggestionKey, input)) {
                continue;
            }
            String shopLabel = entry.shopName() != null && !entry.shopName().isEmpty() ? entry.shopName() : "AdminShop";
            String tooltip = shopLabel + " | " + formatItemLabel(entry.result())
                    + " (Price: " + formatPayments(entry.payment1(), entry.payment2()) + ")";
            builder.suggest(quoteArgument(suggestionKey), new LiteralMessage(tooltip));
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> LINK_SUGGESTIONS = (context, builder) -> {
        String input = builder.getRemainingLowerCase();
        ResourceKey<Level> currentDimension = context.getSource().getLevel().dimension();
        for (Map.Entry<GlobalPos, MarketplaceLinkSavedData.LinkInfo> entry : MarketplaceLinkSavedData
                .get(context.getSource().getLevel()).getLinkedBlocks().entrySet()) {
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
    };

    private MarketplaceAdminCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("admin")
                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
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
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(context -> {
                                    boolean enabled = BoolArgumentType.getBool(context, "enabled");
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
                                            boolean enabled = BoolArgumentType.getBool(context, "enabled");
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
                            MarketplaceManager.get().reload();
                            TraderEconomyManager.get().load();
                            context.getSource().sendSuccess(
                                    () -> Component.translatable("command.marketblocks.reload.success"), true);
                            return 1;
                        }))
                .then(TraderDebugCommand.build())
                .then(Commands.literal("resetlimits")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> {
                                    ServerPlayer target = EntityArgument.getPlayer(context, "player");
                                    MarketplaceManager.get().resetLimitsForPlayer(target.getUUID());
                                    context.getSource().sendSuccess(
                                            () -> Component.translatable("command.marketblocks.resetlimits.success",
                                                    target.getName()),
                                            true);
                                    return 1;
                                })))
                .then(Commands.literal("marketplace")
                        .then(Commands.literal("link")
                                .executes(context -> linkBlock(context, null, null))
                                .then(Commands.argument("name", StringArgumentType.string())
                                        .executes(context -> linkBlock(context,
                                                StringArgumentType.getString(context, "name"), null))
                                        .then(Commands.argument("tp_pos", Vec3Argument.vec3())
                                                .executes(context -> linkBlock(context,
                                                        StringArgumentType.getString(context, "name"),
                                                        Vec3Argument.getVec3(context, "tp_pos"))))))
                        .then(Commands.literal("unlink")
                                .executes(MarketplaceAdminCommand::executeMarketplaceUnlink)
                                .then(Commands.argument("name", StringArgumentType.string())
                                        .suggests(LINK_SUGGESTIONS)
                                        .executes(MarketplaceAdminCommand::executeMarketplaceUnlinkByName))))
                .then(Commands.literal("sale")
                        .then(Commands.literal("marketplace")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("offer", StringArgumentType.string())
                                                .suggests(OFFER_SUGGESTIONS)
                                                .then(Commands.argument("percent", DoubleArgumentType.doubleArg(-99.0, 1000.0))
                                                        .then(Commands.argument("duration_minutes", IntegerArgumentType.integer(1))
                                                                .executes(context -> executeSaleSet(
                                                                        context,
                                                                        StringArgumentType.getString(context, "offer"),
                                                                        DoubleArgumentType.getDouble(context, "percent"),
                                                                        IntegerArgumentType.getInteger(context, "duration_minutes")))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("offer", StringArgumentType.string())
                                                .suggests(OFFER_SUGGESTIONS)
                                                .executes(MarketplaceAdminCommand::executeMarketplaceSaleRemove))))
                        .then(Commands.literal("shop")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("shop", StringArgumentType.string())
                                                .suggests(SHOPSALE_SUGGESTIONS)
                                                .then(Commands.argument("percent", DoubleArgumentType.doubleArg(-99.0, 1000.0))
                                                        .then(Commands.argument("duration_minutes", IntegerArgumentType.integer(1))
                                                                .executes(context -> executeShopSaleSet(
                                                                        context,
                                                                        StringArgumentType.getString(context, "shop"),
                                                                        DoubleArgumentType.getDouble(context, "percent"),
                                                                        IntegerArgumentType.getInteger(context, "duration_minutes")))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("shop", StringArgumentType.string())
                                                .suggests(SHOPSALE_SUGGESTIONS)
                                                .executes(MarketplaceAdminCommand::executeShopSaleRemove)))));
    }

    private static int executeMarketplaceSaleRemove(CommandContext<CommandSourceStack> context) {
        String offerStr = StringArgumentType.getString(context, "offer");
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
        String shopStr = StringArgumentType.getString(context, "shop");
        ShopDirectorySavedData.ShopEntry entry = resolveShopEntry(context.getSource(), shopStr);
        if (entry == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.sale.not_found", shopStr));
            return 0;
        }
        ServerLevel shopLevel = context.getSource().getServer().getLevel(entry.pos().dimension());
        if (shopLevel != null
                && shopLevel.getBlockEntity(entry.pos().pos()) instanceof SingleOfferShopBlockEntity be) {
            be.clearSale();
            String label = entry.result() != null && !entry.result().isEmpty()
                    ? formatItemLabel(entry.result())
                    : (entry.shopName() != null && !entry.shopName().isBlank() ? entry.shopName() : shopStr);
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.sale.remove.success", label), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
        return 0;
    }

    private static int executeShopSaleSet(CommandContext<CommandSourceStack> context, String shopStr,
            double percent, int durationMinutes) {
        if (!Double.isFinite(percent) || percent == 0.0) {
            context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
            return 0;
        }
        ShopDirectorySavedData.ShopEntry entry = resolveShopEntry(context.getSource(), shopStr);
        if (entry == null) {
            context.getSource().sendFailure(
                    Component.translatable("command.marketblocks.sale.not_found", shopStr));
            return 0;
        }
        ServerLevel shopLevel = context.getSource().getServer().getLevel(entry.pos().dimension());
        if (shopLevel != null
                && shopLevel.getBlockEntity(entry.pos().pos()) instanceof SingleOfferShopBlockEntity be) {
            be.setSale(percent, durationMinutes * 60L * 20L);
            String itemName = formatItemLabel(entry.result());
            String percentStr = formatPercent(percent);
            context.getSource().sendSuccess(
                    () -> Component.translatable("command.marketblocks.sale.set.success",
                            itemName, percentStr, durationMinutes),
                    true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
        return 0;
    }

    private static int executeSaleSet(CommandContext<CommandSourceStack> context, String offerStr,
            double percent, int durationMinutes) {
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

    private static String getOfferKey(MarketplaceOffer offer, MarketplacePage page, Map<String, Integer> seenKeys) {
        return deduplicateKey(page.name() + " - " + formatItemLabel(offer.result()), seenKeys);
    }

    private static UUID resolveOfferId(String offerStr) {
        try {
            return UUID.fromString(offerStr);
        } catch (IllegalArgumentException ignored) {
            MarketplaceData data = MarketplaceManager.get().snapshot();
            Map<String, Integer> seenKeys = new HashMap<>();
            for (MarketplacePage page : data.pages()) {
                for (MarketplaceOffer offer : page.offers()) {
                    String key = getOfferKey(offer, page, seenKeys);
                    if (key.equalsIgnoreCase(offerStr)) {
                        return offer.id();
                    }
                }
            }
            return null;
        }
    }

    private static String getShopKey(ShopDirectorySavedData.ShopEntry entry, Map<String, Integer> seenKeys) {
        String shopName = entry.shopName() != null && !entry.shopName().isEmpty() ? entry.shopName() : "AdminShop";
        return deduplicateKey(shopName + " - " + formatItemLabel(entry.result()), seenKeys);
    }

    private static ShopDirectorySavedData.ShopEntry resolveShopEntry(CommandSourceStack source, String shopStr) {
        ShopDirectorySavedData data = ShopDirectorySavedData.get(source.getLevel());
        Map<String, Integer> seenKeys = new HashMap<>();
        for (ShopDirectorySavedData.ShopEntry entry : data.getShops()) {
            if (entry.isAdminShop() && entry.result() != null && !entry.result().isEmpty()) {
                String key = getShopKey(entry, seenKeys);
                if (key.equalsIgnoreCase(shopStr)) {
                    return entry;
                }
            }
        }
        return null;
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
        String name = StringArgumentType.getString(context, "name");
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
