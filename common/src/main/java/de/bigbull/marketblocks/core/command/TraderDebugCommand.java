package de.bigbull.marketblocks.core.command;

import java.util.Locale;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import de.bigbull.marketblocks.feature.trader.data.TraderEconomyManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Admin debug command for inspecting Trader NPC item values.
 */
public final class TraderDebugCommand {

    private TraderDebugCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("traderdebug")
                .then(Commands.literal("value")
                        .then(Commands.argument("item", IdentifierArgument.id())
                                .suggests(SuggestionProviders.serverOnly((server, context, builder) ->
                                        SuggestionContext.suggestResource(BuiltInRegistries.ITEM.keySet(), builder)))
                                .executes(TraderDebugCommand::executeValue)));
    }

    private static int executeValue(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Identifier id = IdentifierArgument.getId(context, "item");
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) {
            source.sendFailure(Component.translatable("command.marketblocks.traderdebug.unknown_item", id.toString()));
            return 0;
        }

        TraderEconomyManager economy = TraderEconomyManager.get();
        var recipes = source.getLevel().recipeAccess();
        Double base = economy.evaluateItem(item, recipes, source.getLevel().registryAccess(), null);
        if (base == null) {
            source.sendFailure(Component.translatable("command.marketblocks.traderdebug.not_valued", id.toString()));
            return 0;
        }

        Double finalValue = economy.evaluateItem(item, recipes, source.getLevel());
        double finalVal = finalValue != null ? finalValue : base;
        double multiplier = base > 0.0 ? finalVal / base : 1.0;
        Component valueSource = Component.translatable(economy.getBaseValue(item) != null
                ? "command.marketblocks.traderdebug.source.config"
                : "command.marketblocks.traderdebug.source.recipe");

        source.sendSuccess(() -> Component.translatable("command.marketblocks.traderdebug.value",
                id.toString(), format(base), valueSource, format(multiplier), format(finalVal)), false);
        return 1;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
