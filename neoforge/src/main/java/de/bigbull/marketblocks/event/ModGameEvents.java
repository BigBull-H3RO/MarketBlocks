package de.bigbull.marketblocks.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.config.Config;
import de.bigbull.marketblocks.core.config.toml.TomlConfigManager;
import de.bigbull.marketblocks.core.init.RegistriesInit;
import de.bigbull.marketblocks.feature.marketplace.data.MarketplaceManager;
import de.bigbull.marketblocks.feature.singleoffer.block.ShopChestSecurity;
import de.bigbull.marketblocks.feature.trader.entity.ai.AttackShopBuyerGoal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Handles player login rewards, showcase axe removal, and mob targeting on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID)
public class ModGameEvents {

    @SubscribeEvent
    public static void onTradeStandShowcaseUse(PlayerInteractEvent.RightClickBlock event) {
        InteractionResult result = ShopChestSecurity.tryDisableShowcaseWithAxe(
                event.getLevel(), event.getPos(), event.getHitVec(), event.getEntity(), event.getItemStack());
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        TomlConfigManager.syncToPlayer(player);
        MarketplaceManager.get().onPlayerLogin(player);

        if (Config.GIVE_TRADE_BOOK_ON_FIRST_JOIN.get()) {
            CompoundTag persistentData = player.getPersistentData();
            if (!persistentData.getBooleanOr("MB_ReceivedTradeBook", false)
                    && !player.entityTags().contains("marketblocks.received_trade_book")) {
                persistentData.putBoolean("MB_ReceivedTradeBook", true);
                player.addTag("marketblocks.received_trade_book");
                ItemStack book = new ItemStack(RegistriesInit.TRADE_BOOK.get());
                if (!player.getInventory().add(book)) {
                    player.drop(book, false, Prediction.SERVER_ONLY);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob) {
            AttackShopBuyerGoal.addHostileTargetGoal(mob);
        }
    }
}
