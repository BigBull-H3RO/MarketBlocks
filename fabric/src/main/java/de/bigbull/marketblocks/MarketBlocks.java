package de.bigbull.marketblocks;

import de.bigbull.marketblocks.command.FabricMarketBlocksCommands;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;
import de.bigbull.marketblocks.core.data.MarketplaceLinkSavedData;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceClientState;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.notification.PendingNotificationsSavedData;
import de.bigbull.marketblocks.feature.singleoffer.SideMode;
import de.bigbull.marketblocks.feature.singleoffer.block.BaseShopBlock;
import de.bigbull.marketblocks.feature.singleoffer.block.ShopChestSecurity;
import de.bigbull.marketblocks.feature.singleoffer.entity.SingleOfferShopBlockEntity;
import de.bigbull.marketblocks.feature.trader.ShopBuyerSpawner;
import de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager;
import de.bigbull.marketblocks.feature.trader.entity.ShopBuyerEntity;
import de.bigbull.marketblocks.feature.trader.entity.ai.AttackShopBuyerGoal;
import de.bigbull.marketblocks.feature.trader.network.TeleportRequestPacket;
import de.bigbull.marketblocks.init.FabricRegistries;
import de.bigbull.marketblocks.network.FabricNetwork;
import de.bigbull.marketblocks.platform.CommonItemHandlerStorage;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.Set;

public class MarketBlocks implements ModInitializer {

    @SuppressWarnings("unchecked")
    @Override
    public void onInitialize() {
        CommonClass.init();
        FabricRegistries.init();
        FabricNetwork.init();

        FabricDefaultAttributeRegistry.register(RegistriesInit.SHOP_BUYER.get(), ShopBuyerEntity.createAttributes());

        ItemStorage.SIDED.registerForBlockEntity((be, side) -> {
            if (side == null) {
                return null;
            }
            SideMode mode = be.getMode(side);
            if (mode == SideMode.INPUT) {
                return new CommonItemHandlerStorage(be.getInputOnly(), be.getInputHandler(), true, false);
            }
            if (mode == SideMode.OUTPUT) {
                return new CommonItemHandlerStorage(be.getOutputOnly(), be.getOutputHandler(), false, true);
            }
            return null;
        }, (BlockEntityType<SingleOfferShopBlockEntity>) RegistriesInit.SINGLE_OFFER_SHOP_BLOCK_ENTITY.get());

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                AttackShopBuyerGoal.addHostileTargetGoal(mob);
            }
        });

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            MarketplaceManager.get().initialize(server);
            TraderEconomyManager.get().load();
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            MarketplaceManager.get().shutdown();
            ShopBuyerSpawner.clearAll();
            TraderEconomyManager.get().clearCache();
            TeleportRequestPacket.clearCooldowns();
        });

        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                MarketplaceManager.get().onDatapackReload();
                TraderEconomyManager.get().load();
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            MarketplaceManager.get().tick();
            for (var level : server.getAllLevels()) {
                ShopBuyerSpawner.tick(level);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;

            TomlConfigManager.syncToPlayer(player);
            MarketplaceManager.get().onPlayerLogin(player);
            MarketplaceLinkSavedData.get(player.level()).syncToPlayer(player);
            PendingNotificationsSavedData data = PendingNotificationsSavedData.get(player.level());
            Set<BlockPos> emptyShops = data.getAndClearOutOfStock(player.getUUID());
            Set<BlockPos> fullShops = data.getAndClearOutputFull(player.getUUID());

            if (!emptyShops.isEmpty()) {
                player.sendSystemMessage(
                        Component.translatable("gui.marketblocks.notifications.login.out_of_stock", emptyShops.size()));
                for (BlockPos pos : emptyShops) {
                    player.sendSystemMessage(Component.translatable("gui.marketblocks.notifications.login.coordinate",
                            pos.getX(), pos.getY(), pos.getZ()));
                }
            }
            if (!fullShops.isEmpty()) {
                player.sendSystemMessage(
                        Component.translatable("gui.marketblocks.notifications.login.output_full", fullShops.size()));
                for (BlockPos pos : fullShops) {
                    player.sendSystemMessage(Component.translatable("gui.marketblocks.notifications.login.coordinate",
                            pos.getX(), pos.getY(), pos.getZ()));
                }
            }

            if (Config.GIVE_TRADE_BOOK_ON_FIRST_JOIN.get()) {
                if (!player.entityTags().contains("marketblocks.received_trade_book")) {
                    player.addTag("marketblocks.received_trade_book");
                    ItemStack book = new ItemStack(RegistriesInit.TRADE_BOOK.get());
                    if (!player.getInventory().add(book)) {
                        player.drop(book, false, Prediction.SERVER_ONLY);
                    }
                }
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            FabricMarketBlocksCommands.register(dispatcher, registryAccess);
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            BlockPos pos = hitResult.getBlockPos();

            // Must run on both client and server to prevent client ghost block placement.
            InteractionResult showcaseResult = ShopChestSecurity.tryDisableShowcaseWithAxe(
                    world, pos, hitResult, player, player.getItemInHand(hand));
            if (showcaseResult != InteractionResult.PASS) {
                return showcaseResult;
            }

            GlobalPos globalPos = GlobalPos.of(world.dimension(), pos);
            if (world.isClientSide()) {
                if (MarketplaceClientState.isLinked(globalPos)) {
                    return InteractionResult.SUCCESS;
                }
                if (world.getBlockEntity(pos) instanceof ChestBlockEntity
                        && (player == null || !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                        && !ShopChestSecurity.canAccessChest(world, pos, player)) {
                    return InteractionResult.FAIL;
                }
                return InteractionResult.PASS;
            }

            if (!(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.PASS;
            }

            if (MarketplaceLinkSavedData.get(serverPlayer.level()).isLinked(globalPos)) {
                MarketplaceManager.get().openShop(serverPlayer);
                return InteractionResult.SUCCESS;
            }

            if (world.getBlockEntity(pos) instanceof ChestBlockEntity
                    && !ShopChestSecurity.canAccessChest(world, pos, player)) {
                player.sendOverlayMessage(Component.translatable("message.marketblocks.chest.locked"));
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (world.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
                return true;
            }

            if (state.getBlock() instanceof BaseShopBlock || state.is(RegistriesInit.TRADE_STAND_BLOCK_TOP.get())) {
                if (!BaseShopBlock.canPlayerDestroy(world, pos, player, true)) {
                    return false;
                }
            }

            GlobalPos globalPos = GlobalPos.of(serverPlayer.level().dimension(), pos);
            if (MarketplaceLinkSavedData.get(serverPlayer.level()).isLinked(globalPos)
                    && !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
                player.sendSystemMessage(Component.translatable("command.marketblocks.break.denied"));
                return false;
            }

            if (state.getBlock() instanceof ChestBlock && !ShopChestSecurity.canAccessChest(world, pos, player)) {
                player.sendOverlayMessage(Component.translatable("message.marketblocks.chest.locked"));
                return false;
            }
            return true;
        });

        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
                return;
            }
            GlobalPos globalPos = GlobalPos.of(serverPlayer.level().dimension(), pos);
            MarketplaceLinkSavedData linkData = MarketplaceLinkSavedData.get(serverPlayer.level());
            if (linkData.isLinked(globalPos)) {
                linkData.removeLink(globalPos);
                linkData.syncToAll(serverPlayer.level().getServer());
                player.sendSystemMessage(Component.translatable("command.marketblocks.break.unlinked"));
            }
        });

        Constants.LOG.info("MarketBlocks Fabric initialized successfully.");
    }
}
