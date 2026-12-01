package de.bigbull.marketblocks.core.command;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import de.bigbull.marketblocks.core.data.MarketplaceLinkSavedData;
import de.bigbull.marketblocks.core.data.ShopDirectorySavedData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceData;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceOffer;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplacePage;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.singleoffer.menu.SingleOfferShopMenu;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Handles {@code /marketblocks admin} subcommands for operators:
 * <ul>
 * <li>{@code editmode [true|false]} - toggles global edit mode</li>
 * <li>{@code reload} - reloads marketplace configurations from disk</li>
 * <li>{@code traderdebug value <item>} - prints the Trader NPC valuation of an item</li>
 * <li>{@code resetlimits <player>} - resets lifetime and stock limits for a
 * player</li>
 * <li>{@code marketplace link [name] [tp_pos]} - links a block to the
 * marketplace</li>
 * <li>{@code marketplace unlink [name]} - unlinks a block from the
 * marketplace</li>
 * <li>{@code sale marketplace <set|remove>} - manages temporary sales for
 * marketplace offers</li>
 * <li>{@code sale shop <set|remove>} - manages temporary sales for admin
 * shops</li>
 * </ul>
 */
public final class MarketplaceAdminCommand {

        private static final String EDIT_MODE_ENABLED_KEY = "message.marketblocks.marketplace.edit_mode_enabled";
        private static final String EDIT_MODE_DISABLED_KEY = "message.marketblocks.marketplace.edit_mode_disabled";

        private static final SuggestionProvider<CommandSourceStack> OFFER_SUGGESTIONS = (context, builder) -> {
                MarketplaceData data = MarketplaceManager.get().snapshot();
                Map<String, Integer> seenKeys = new HashMap<>();
                for (MarketplacePage page : data.pages()) {
                        for (MarketplaceOffer offer : page.offers()) {
                                String suggestionKey = getOfferKey(offer, page, seenKeys);
                                StringBuilder cost = new StringBuilder();
                                List<ItemStack> payments = offer.originalPayments();
                                if (!payments.isEmpty() && !payments.get(0).isEmpty()) {
                                        cost.append(payments.get(0).getCount()).append("x ")
                                                        .append(payments.get(0).getHoverName().getString());
                                }
                                if (payments.size() > 1 && !payments.get(1).isEmpty()) {
                                        cost.append(", ").append(payments.get(1).getCount()).append("x ")
                                                        .append(payments.get(1).getHoverName().getString());
                                }
                                String tooltip = page.name() + " | " + offer.result().getCount() + "x "
                                                + offer.result().getHoverName().getString() + " (Price: "
                                                + cost.toString() + ")";
                                builder.suggest("\"" + suggestionKey + "\"", new LiteralMessage(tooltip));
                        }
                }
                return builder.buildFuture();
        };

        private static final SuggestionProvider<CommandSourceStack> SHOPSALE_SUGGESTIONS = (context, builder) -> {
                ShopDirectorySavedData data = ShopDirectorySavedData
                                .get(context.getSource().getLevel());
                Map<String, Integer> seenKeys = new HashMap<>();
                for (ShopDirectorySavedData.ShopEntry entry : data.getShops()) {
                        if (entry.isAdminShop()) {
                                String suggestionKey = getShopKey(entry, seenKeys);
                                StringBuilder cost = new StringBuilder();
                                if (!entry.payment1().isEmpty()) {
                                        cost.append(entry.payment1().getCount()).append("x ")
                                                        .append(entry.payment1().getHoverName().getString());
                                }
                                if (!entry.payment2().isEmpty()) {
                                        cost.append(", ").append(entry.payment2().getCount()).append("x ")
                                                        .append(entry.payment2().getHoverName().getString());
                                }
                                String tooltip = (entry.shopName() != null && !entry.shopName().isEmpty()
                                                ? entry.shopName()
                                                : "AdminShop") + " | " + entry.result().getCount() + "x "
                                                + entry.result().getHoverName().getString() + " (Price: "
                                                + cost.toString() + ")";
                                builder.suggest("\"" + suggestionKey + "\"", new LiteralMessage(tooltip));
                        }
                }
                return builder.buildFuture();
        };

        private MarketplaceAdminCommand() {
        }

        /**
         * Builds the Brigadier command node for {@code admin} subcommands.
         */
        public static LiteralArgumentBuilder<CommandSourceStack> build(
                        SuggestionProvider<CommandSourceStack> linkSuggestions) {
                return Commands.literal("admin")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("editmode")
                                                .executes(context -> {
                                                        if (context.getSource()
                                                                        .getEntity() instanceof ServerPlayer player) {
                                                                boolean next = MarketplaceManager.get()
                                                                                .toggleEditMode(player);
                                                                sendEditModeFeedback(context.getSource(), player, next);
                                                                return 1;
                                                        } else {
                                                                context.getSource().sendFailure(Component.translatable(
                                                                                "command.marketblocks.editmode.player_only"));
                                                                return 0;
                                                        }
                                                })
                                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                                                .executes(context -> {
                                                                        boolean enabled = BoolArgumentType
                                                                                        .getBool(context, "enabled");
                                                                        if (context.getSource()
                                                                                        .getEntity() instanceof ServerPlayer player) {
                                                                                MarketplaceManager.get().setEditMode(
                                                                                                player, enabled);
                                                                                sendEditModeFeedback(
                                                                                                context.getSource(),
                                                                                                player, enabled);
                                                                                return 1;
                                                                        } else {
                                                                                context.getSource().sendFailure(
                                                                                                Component.translatable(
                                                                                                                "command.marketblocks.editmode.player_only"));
                                                                                return 0;
                                                                        }
                                                                })
                                                                .then(Commands.argument("targets",
                                                                                net.minecraft.commands.arguments.EntityArgument
                                                                                                .players())
                                                                                .executes(context -> {
                                                                                        boolean enabled = BoolArgumentType
                                                                                                        .getBool(context,
                                                                                                                        "enabled");
                                                                                        java.util.Collection<ServerPlayer> targets = net.minecraft.commands.arguments.EntityArgument
                                                                                                        .getPlayers(context,
                                                                                                                        "targets");
                                                                                        for (ServerPlayer target : targets) {
                                                                                                MarketplaceManager.get()
                                                                                                                .setEditMode(target,
                                                                                                                                enabled);
                                                                                                sendEditModeFeedback(
                                                                                                                context.getSource(),
                                                                                                                target,
                                                                                                                enabled);
                                                                                        }
                                                                                        return targets.size();
                                                                                }))))
                                .then(Commands.literal("reload")
                                                .executes(context -> {
                                                        de.bigbull.marketblocks.core.config.toml.TomlConfigManager
                                                                        .loadAll();
                                                        de.bigbull.marketblocks.core.config.toml.TomlConfigManager
                                                                        .syncToAll(context.getSource().getServer());
                                                        MarketplaceManager.get().reload();
                                                        de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager
                                                                        .get().load();
                                                        context.getSource()
                                                                        .sendSuccess(() -> Component.translatable(
                                                                                        "command.marketblocks.reload.success"),
                                                                                        true);
                                                        return 1;
                                                }))
                                .then(TraderDebugCommand.build())
                                .then(Commands.literal("resetlimits")
                                                .then(Commands.argument("player", EntityArgument.player())
                                                                .executes(context -> {
                                                                        ServerPlayer target = EntityArgument.getPlayer(
                                                                                        context,
                                                                                        "player");
                                                                        MarketplaceManager.get()
                                                                                        .resetLimitsForPlayer(
                                                                                                        target.getUUID());
                                                                        context.getSource()
                                                                                        .sendSuccess(() -> Component
                                                                                                        .translatable(
                                                                                                                        "command.marketblocks.resetlimits.success",
                                                                                                                        target.getName()),
                                                                                                        true);
                                                                        return 1;
                                                                })))
                                .then(Commands.literal("marketplace")
                                                .then(Commands.literal("link")
                                                                .executes(context -> linkBlock(context, null, null))
                                                                .then(Commands.argument("name",
                                                                                StringArgumentType.string())
                                                                                .executes(context -> linkBlock(context,
                                                                                                StringArgumentType
                                                                                                                .getString(context,
                                                                                                                                "name"),
                                                                                                null))
                                                                                .then(Commands.argument("tp_pos",
                                                                                                Vec3Argument.vec3())
                                                                                                .executes(context -> linkBlock(
                                                                                                                context,
                                                                                                                StringArgumentType
                                                                                                                                .getString(context,
                                                                                                                                                "name"),
                                                                                                                Vec3Argument.getVec3(
                                                                                                                                context,
                                                                                                                                "tp_pos"))))))
                                                .then(Commands.literal("unlink")
                                                                .executes(MarketplaceAdminCommand::executeMarketplaceUnlink)
                                                                .then(Commands.argument("name",
                                                                                StringArgumentType.string())
                                                                                .suggests(linkSuggestions)
                                                                                .executes(MarketplaceAdminCommand::executeMarketplaceUnlinkByName))))
                                .then(Commands.literal("sale")
                                                .then(Commands.literal("marketplace")
                                                                .then(Commands.literal("set")
                                                                                .then(Commands.argument("offer",
                                                                                                StringArgumentType
                                                                                                                .string())
                                                                                                .suggests(OFFER_SUGGESTIONS)
                                                                                                .then(Commands.argument(
                                                                                                                "percent",
                                                                                                                DoubleArgumentType
                                                                                                                                .doubleArg())
                                                                                                                .then(Commands
                                                                                                                                .argument("duration_minutes",
                                                                                                                                                IntegerArgumentType
                                                                                                                                                                .integer(1))
                                                                                                                                .executes(context -> executeSaleSet(
                                                                                                                                                context,
                                                                                                                                                StringArgumentType
                                                                                                                                                                .getString(context,
                                                                                                                                                                                "offer"),
                                                                                                                                                DoubleArgumentType
                                                                                                                                                                .getDouble(context,
                                                                                                                                                                                "percent"),
                                                                                                                                                IntegerArgumentType
                                                                                                                                                                .getInteger(context,
                                                                                                                                                                                "duration_minutes")))))))
                                                                .then(Commands.literal("remove")
                                                                                .then(Commands.argument("offer",
                                                                                                StringArgumentType
                                                                                                                .string())
                                                                                                .suggests(OFFER_SUGGESTIONS)
                                                                                                .executes(context -> {
                                                                                                        String offerStr = StringArgumentType
                                                                                                                        .getString(context,
                                                                                                                                        "offer");
                                                                                                        UUID offerId = resolveOfferId(
                                                                                                                        offerStr);
                                                                                                        if (offerId == null) {
                                                                                                                context.getSource()
                                                                                                                                .sendFailure(
                                                                                                                                                Component.translatable(
                                                                                                                                                                "command.marketblocks.sale.not_found",
                                                                                                                                                                offerStr));
                                                                                                                return 1;
                                                                                                        }
                                                                                                        boolean success = MarketplaceManager
                                                                                                                        .get()
                                                                                                                        .clearOfferSale(offerId);
                                                                                                        if (success) {
                                                                                                                context.getSource()
                                                                                                                                .sendSuccess(
                                                                                                                                                () -> Component.translatable(
                                                                                                                                                                "command.marketblocks.sale.remove.success"),
                                                                                                                                                true);
                                                                                                                return 1;
                                                                                                        }
                                                                                                        context.getSource()
                                                                                                                        .sendFailure(
                                                                                                                                        Component.translatable(
                                                                                                                                                        "command.marketblocks.sale.failed"));
                                                                                                        return 1;
                                                                                                }))))
                                                .then(Commands.literal("shop")
                                                                .then(Commands.literal("set")
                                                                                .then(Commands.argument("shop",
                                                                                                StringArgumentType
                                                                                                                .string())
                                                                                                .suggests(SHOPSALE_SUGGESTIONS)
                                                                                                .then(Commands.argument(
                                                                                                                "percent",
                                                                                                                DoubleArgumentType
                                                                                                                                .doubleArg())
                                                                                                                .then(Commands
                                                                                                                                .argument("duration_minutes",
                                                                                                                                                IntegerArgumentType
                                                                                                                                                                .integer(1))
                                                                                                                                .executes(context -> executeShopSaleSet(
                                                                                                                                                context,
                                                                                                                                                StringArgumentType
                                                                                                                                                                .getString(context,
                                                                                                                                                                                "shop"),
                                                                                                                                                DoubleArgumentType
                                                                                                                                                                .getDouble(context,
                                                                                                                                                                                "percent"),
                                                                                                                                                IntegerArgumentType
                                                                                                                                                                .getInteger(context,
                                                                                                                                                                                "duration_minutes")))))))
                                                                .then(Commands.literal("remove")
                                                                                .then(Commands.argument("shop",
                                                                                                StringArgumentType
                                                                                                                .string())
                                                                                                .suggests(SHOPSALE_SUGGESTIONS)
                                                                                                .executes(context -> {
                                                                                                        String shopStr = StringArgumentType
                                                                                                                        .getString(context,
                                                                                                                                        "shop");
                                                                                                        ShopDirectorySavedData.ShopEntry entry = resolveShopEntry(
                                                                                                                        context.getSource(),
                                                                                                                        shopStr);
                                                                                                        if (entry == null) {
                                                                                                                context.getSource()
                                                                                                                                .sendFailure(
                                                                                                                                                Component.translatable(
                                                                                                                                                                "command.marketblocks.sale.not_found",
                                                                                                                                                                shopStr));
                                                                                                                return 1;
                                                                                                        }
                                                                                                        ServerLevel shopLevel = context
                                                                                                                        .getSource()
                                                                                                                        .getServer()
                                                                                                                        .getLevel(entry.pos()
                                                                                                                                        .dimension());
                                                                                                        if (shopLevel != null) {
                                                                                                                if (shopLevel.getBlockEntity(
                                                                                                                                entry.pos()
                                                                                                                                                .pos()) instanceof SingleOfferShopBlockEntity be) {
                                                                                                                        be.clearSale();
                                                                                                                        context.getSource()
                                                                                                                                        .sendSuccess(
                                                                                                                                                        () -> Component.translatable(
                                                                                                                                                                        "command.marketblocks.sale.remove.success"),
                                                                                                                                                        true);
                                                                                                                        return 1;
                                                                                                                }
                                                                                                        }
                                                                                                        context.getSource()
                                                                                                                        .sendFailure(
                                                                                                                                        Component.translatable(
                                                                                                                                                        "command.marketblocks.sale.failed"));
                                                                                                        return 1;
                                                                                                })))));
        }

        private static String getOfferKey(MarketplaceOffer offer, MarketplacePage page, Map<String, Integer> seenKeys) {
                String baseKey = page.name() + " - " + offer.result().getCount() + "x "
                                + offer.result().getHoverName().getString();
                int count = seenKeys.getOrDefault(baseKey, 0) + 1;
                seenKeys.put(baseKey, count);
                if (count > 1) {
                        return baseKey + " (" + count + ")";
                }
                return baseKey;
        }

        private static UUID resolveOfferId(String offerStr) {
                try {
                        return UUID.fromString(offerStr);
                } catch (Exception e) {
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

        private static String getShopKey(ShopDirectorySavedData.ShopEntry entry,
                        Map<String, Integer> seenKeys) {
                String shopName = entry.shopName() != null && !entry.shopName().isEmpty() ? entry.shopName()
                                : "AdminShop";
                String baseKey = shopName + " - " + entry.result().getCount() + "x "
                                + entry.result().getHoverName().getString();
                int count = seenKeys.getOrDefault(baseKey, 0) + 1;
                seenKeys.put(baseKey, count);
                if (count > 1) {
                        return baseKey + " (" + count + ")";
                }
                return baseKey;
        }

        private static ShopDirectorySavedData.ShopEntry resolveShopEntry(
                        CommandSourceStack source, String shopStr) {
                ShopDirectorySavedData data = ShopDirectorySavedData
                                .get(source.getLevel());
                Map<String, Integer> seenKeys = new HashMap<>();
                for (ShopDirectorySavedData.ShopEntry entry : data.getShops()) {
                        if (entry.isAdminShop()) {
                                String key = getShopKey(entry, seenKeys);
                                if (key.equalsIgnoreCase(shopStr)) {
                                        return entry;
                                }
                        }
                }
                return null;
        }

        private static int executeShopSaleSet(CommandContext<CommandSourceStack> context, String shopStr,
                        double percent,
                        int durationMinutes) {
                ShopDirectorySavedData.ShopEntry entry = resolveShopEntry(context.getSource(),
                                shopStr);
                if (entry == null) {
                        context.getSource().sendFailure(
                                        Component.translatable("command.marketblocks.sale.not_found", shopStr));
                        return 1;
                }
                ServerLevel shopLevel = context.getSource().getServer().getLevel(entry.pos().dimension());
                if (shopLevel != null) {
                        if (shopLevel.getBlockEntity(entry.pos()
                                        .pos()) instanceof SingleOfferShopBlockEntity be) {
                                be.setSale(percent, durationMinutes * 60L * 20L);
                                String itemName = entry.result().getCount() + "x "
                                                + entry.result().getHoverName().getString();
                                String percentStr = (percent > 0 ? "+" : "")
                                                + String.format("%.1f", percent).replace(".0", "").replace(",0", "")
                                                + "%";
                                context.getSource()
                                                .sendSuccess(() -> Component.translatable(
                                                                "command.marketblocks.sale.set.success",
                                                                itemName, percentStr, durationMinutes), true);
                                return 1;
                        }
                }
                context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
                return 1;
        }

        private static int executeSaleSet(CommandContext<CommandSourceStack> context, String offerStr, double percent,
                        int durationMinutes) {
                UUID offerId = resolveOfferId(offerStr);
                if (offerId == null) {
                        context.getSource().sendFailure(
                                        Component.translatable("command.marketblocks.sale.not_found", offerStr));
                        return 1;
                }
                try {
                        MarketplaceOffer offer = MarketplaceManager.get().findOffer(offerId);
                        if (offer == null) {
                                context.getSource()
                                                .sendFailure(Component.translatable(
                                                                "command.marketblocks.sale.not_found", offerStr));
                                return 1;
                        }
                        boolean success = MarketplaceManager.get().setOfferSale(offerId, percent,
                                        durationMinutes * 60000L);
                        if (success) {
                                String itemName = offer.result().getCount() + "x "
                                                + offer.result().getHoverName().getString();
                                String percentStr = (percent > 0 ? "+" : "")
                                                + String.format("%.1f", percent).replace(".0", "").replace(",0", "")
                                                + "%";
                                context.getSource()
                                                .sendSuccess(() -> Component.translatable(
                                                                "command.marketblocks.sale.set.success",
                                                                itemName, percentStr, durationMinutes), true);
                        }
                } catch (Exception e) {
                        context.getSource().sendFailure(Component.translatable("command.marketblocks.sale.failed"));
                }
                return 1;
        }

        private static void sendEditModeFeedback(CommandSourceStack source, ServerPlayer target, boolean enabled) {
                refreshOpenSingleOfferMenus(source);
                if (source.getEntity() == target) {
                        source.sendSuccess(
                                        () -> Component.translatable(
                                                        enabled ? EDIT_MODE_ENABLED_KEY : EDIT_MODE_DISABLED_KEY),
                                        false);
                } else {
                        source.sendSuccess(
                                        () -> Component.translatable(enabled
                                                        ? "command.marketblocks.editmode.target_enabled"
                                                        : "command.marketblocks.editmode.target_disabled",
                                                        target.getDisplayName()),
                                        true);
                        target.sendSystemMessage(Component
                                        .translatable(enabled ? EDIT_MODE_ENABLED_KEY : EDIT_MODE_DISABLED_KEY));
                }
        }

        private static void refreshOpenSingleOfferMenus(CommandSourceStack source) {
                if (source.getServer() == null) {
                        return;
                }
                for (var player : source.getServer().getPlayerList().getPlayers()) {
                        if (player.containerMenu instanceof SingleOfferShopMenu menu) {
                                menu.broadcastChanges();
                        }
                }
        }

        private static int linkBlock(CommandContext<CommandSourceStack> context, String name, Vec3 tpPos)
                        throws CommandSyntaxException {
                ServerPlayer player = context.getSource().getPlayerOrException();
                HitResult hit = player.pick(5.0D, 0.0F, false);
                if (hit.getType() == HitResult.Type.BLOCK) {
                        BlockPos pos = ((BlockHitResult) hit).getBlockPos();
                        GlobalPos globalPos = GlobalPos.of(player.serverLevel().dimension(), pos);

                        Vec3 finalTpPos = tpPos;
                        Float finalTpYaw = null;
                        Float finalTpPitch = null;
                        if (finalTpPos == null) {
                                finalTpPos = Vec3.atBottomCenterOf(player.blockPosition());
                                finalTpYaw = Direction.fromYRot(player.getYRot()).toYRot();
                                finalTpPitch = 0.0f;
                        }

                        if (MarketplaceLinkSavedData.get(player.serverLevel()).addLink(globalPos, name, finalTpPos,
                                        finalTpYaw,
                                        finalTpPitch)) {
                                MarketplaceLinkSavedData.get(player.serverLevel()).syncToAll(player.getServer());
                                player.sendSystemMessage(Component.translatable("command.marketblocks.link.success"));
                        } else {
                                player.sendSystemMessage(
                                                Component.translatable("command.marketblocks.link.already_linked"));
                        }
                } else {
                        player.sendSystemMessage(
                                        Component.translatable("command.marketblocks.link.not_looking_at_block"));
                }
                return 1;
        }

        private static int executeMarketplaceUnlink(CommandContext<CommandSourceStack> context)
                        throws CommandSyntaxException {
                ServerPlayer player = context.getSource().getPlayerOrException();
                HitResult hit = player.pick(5.0D, 0.0F, false);
                if (hit.getType() == HitResult.Type.BLOCK) {
                        BlockPos pos = ((BlockHitResult) hit).getBlockPos();
                        GlobalPos globalPos = GlobalPos.of(player.serverLevel().dimension(), pos);
                        if (MarketplaceLinkSavedData.get(player.serverLevel()).removeLink(globalPos)) {
                                MarketplaceLinkSavedData.get(player.serverLevel()).syncToAll(player.getServer());
                                player.sendSystemMessage(Component.translatable("command.marketblocks.unlink.success"));
                        } else {
                                player.sendSystemMessage(
                                                Component.translatable("command.marketblocks.unlink.not_linked"));
                        }
                } else {
                        player.sendSystemMessage(
                                        Component.translatable("command.marketblocks.unlink.not_looking_at_block"));
                }
                return 1;
        }

        private static int executeMarketplaceUnlinkByName(CommandContext<CommandSourceStack> context) {
                String name = StringArgumentType.getString(context, "name");
                ServerLevel level = context.getSource().getLevel();
                int removed = MarketplaceLinkSavedData.get(level).removeLinkByName(name);
                if (removed > 0) {
                        MarketplaceLinkSavedData.get(level).syncToAll(level.getServer());
                        context.getSource().sendSuccess(
                                        () -> Component.translatable("command.marketblocks.unlink.success_name",
                                                        removed, name),
                                        true);
                } else {
                        context.getSource().sendFailure(
                                        Component.translatable("command.marketblocks.unlink.not_found", name));
                }
                return 1;
        }
}
