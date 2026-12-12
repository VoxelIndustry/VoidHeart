package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyHauntings;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyHauntings.Haunting;

import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** {@code /voidheart underway convoy}: where the Armored Convoy haunts, and its clock skipped, for review. A player working a haunt counts as inside it in creative. */
final class ConvoyCommands
{
    private static final int SECOND = 20;

    private ConvoyCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> node()
    {
        return literal("convoy")
                .then(literal("where").executes(ConvoyCommands::where))
                .then(literal("clock")
                        .then(argument("seconds", IntegerArgumentType.integer(0, ConvoyBalance.FORM_AT / SECOND))
                                .executes(context -> skip(context, IntegerArgumentType.getInteger(context, "seconds") * SECOND))))
                .then(literal("summon").executes(context -> skip(context, ConvoyBalance.FORM_AT - 1)))
                .then(literal("leave").executes(ConvoyCommands::leave));
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var haunting = ConvoyHauntings.at((ServerLevel) player.level(), player);
        if (haunting == null)
        {
            context.getSource().sendFailure(Component.literal("Not in any haunt of the Armored Convoy"));
            return 0;
        }
        var haunt = haunting.haunt();
        var clock = haunting.clock();
        String text = String.format(Locale.ROOT, "%s, %.0f blocks long, you stand %.0f down it. Its clock: %s, %.1f s counted", haunt.id(), haunt.length(),
                haunt.along(player.getX(), player.getZ()), clock.phase().name().toLowerCase(Locale.ROOT), clock.elapsed() / (float) SECOND);
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int skip(CommandContext<CommandSourceStack> context, int ticks) throws CommandSyntaxException
    {
        var haunting = haunting(context);
        if (haunting == null)
            return 0;
        if (haunting.clock().phase().isPresent())
        {
            context.getSource().sendFailure(Component.literal("The convoy already stands in this haunt"));
            return 0;
        }
        haunting.clock().skipTo(ticks);
        context.getSource().sendSuccess(() -> Component.literal("The haunt's clock stands at " + ticks / SECOND + " s"), false);
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var haunting = haunting(context);
        if (haunting == null)
            return 0;
        ConvoyHauntings.banish(haunting);
        context.getSource().sendSuccess(() -> Component.literal("The convoy comes apart and its haunt's clock starts over"), false);
        return 1;
    }

    private static Haunting haunting(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var haunting = ConvoyHauntings.at((ServerLevel) player.level(), player);
        if (haunting == null)
            context.getSource().sendFailure(Component.literal("Not in any haunt of the Armored Convoy"));
        else
            ConvoyHauntings.review(haunting, player);
        return haunting;
    }
}
