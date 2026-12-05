package de.bigbull.marketblocks.event;

import de.bigbull.marketblocks.Constants;
import de.bigbull.marketblocks.core.command.MarketBlocksCommands;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Registers all MarketBlocks commands on NeoForge.
 */
@EventBusSubscriber(modid = Constants.MOD_ID)
public final class MarketBlocksCommandEvents {

    private MarketBlocksCommandEvents() {
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        MarketBlocksCommands.register(event.getDispatcher(), event.getBuildContext());
    }
}
