package de.bigbull.marketblocks.command;

import com.mojang.brigadier.CommandDispatcher;
import de.bigbull.marketblocks.core.command.MarketBlocksCommands;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;

public final class FabricMarketBlocksCommands {

    private FabricMarketBlocksCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        MarketBlocksCommands.register(dispatcher, buildContext);
    }
}
