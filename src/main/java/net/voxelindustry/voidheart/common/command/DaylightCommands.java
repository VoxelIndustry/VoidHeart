package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;

import java.util.Locale;
import java.util.function.ToIntFunction;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Sets Firstlight in the nearest thing that takes it, for review. */
final class DaylightCommands
{
    private static final int NEAR = 8;

    private DaylightCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> daylight()
    {
        return literal("daylight")
                .then(literal("fill").executes(context -> set(context, lit -> lit.betterment().whole())))
                .then(literal("clear").executes(context -> set(context, lit -> 0)))
                .then(argument("count", IntegerArgumentType.integer(0)).executes(context -> set(context, lit -> IntegerArgumentType.getInteger(context, "count"))));
    }

    private static int set(CommandContext<CommandSourceStack> context, ToIntFunction<Daylit> count) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        for (var pos : BlockPos.withinManhattan(player.blockPosition(), NEAR))
        {
            var lit = Daylight.at(player.level(), pos);
            if (lit == null)
                continue;
            lit.setDaylight(count.applyAsInt(lit));
            context.getSource().sendSuccess(() -> Component.literal("%d Firstlight set in the nearest %s".formatted(lit.daylight(), lit.betterment().name().toLowerCase(Locale.ROOT))), false);
            return lit.daylight();
        }
        context.getSource().sendFailure(Component.literal("Nothing near takes Firstlight"));
        return 0;
    }
}
