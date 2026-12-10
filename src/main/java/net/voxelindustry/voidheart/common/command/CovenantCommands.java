package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Covenant;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;

import java.util.UUID;
import java.util.stream.Collectors;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Reviewing covenants: every covenant, one player's, and joining two players without the repository's invitations.
 */
final class CovenantCommands
{
    private CovenantCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("covenant")
                .then(literal("list").executes(CovenantCommands::list))
                .then(literal("info")
                        .executes(context -> info(context, context.getSource().getPlayerOrException().getUUID()))
                        .then(argument("player", EntityArgument.player())
                                .executes(context -> info(context, EntityArgument.getPlayer(context, "player").getUUID()))))
                .then(literal("join").then(argument("owner", EntityArgument.player()).then(argument("player", EntityArgument.player())
                        .executes(CovenantCommands::join)))));
    }

    private static int list(CommandContext<CommandSourceStack> context)
    {
        var server = context.getSource().getServer();
        var covenants = Covenants.get(server).read(book -> book.covenants());
        if (covenants.isEmpty())
        {
            context.getSource().sendSuccess(() -> Component.literal("No covenants"), false);
            return 0;
        }
        for (var covenant : covenants)
            context.getSource().sendSuccess(() -> Component.literal(describe(server, covenant)), false);
        return covenants.size();
    }

    private static int info(CommandContext<CommandSourceStack> context, UUID player)
    {
        var server = context.getSource().getServer();
        var covenant = Covenants.of(server, player);
        var invitations = Covenants.get(server).read(book -> book.invitationsTo(player)).stream()
                .map(invitation -> nameOf(server, invitation.from())).collect(Collectors.joining(", "));
        context.getSource().sendSuccess(() -> Component.literal(covenant.map(found -> describe(server, found)).orElse("In no covenant")
                + (invitations.isEmpty() ? "" : "\nInvited by " + invitations)), false);
        return covenant.isPresent() ? 1 : 0;
    }

    /** Makes the owner invite the player and the player accept at once, founding the owner's covenant if they had none. */
    private static int join(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var owner = EntityArgument.getPlayer(context, "owner");
        var player = EntityArgument.getPlayer(context, "player");
        var covenants = Covenants.get(context.getSource().getServer());
        var invited = covenants.change(book -> book.invite(owner.getUUID(), player.getUUID()));
        var accepted = covenants.change(book -> book.accept(player.getUUID(), owner.getUUID()));
        net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.sendToEveryoneAtARepository(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.literal("Invite " + invited + ", accept " + accepted), true);
        return accepted.done() ? 1 : 0;
    }

    private static String describe(MinecraftServer server, Covenant covenant)
    {
        var members = covenant.members().stream()
                .map(member -> nameOf(server, member) + (covenant.owner().equals(member) ? " (owner)" : covenant.inviters().contains(member) ? " (invites)" : "")
                        + (!covenant.owner().equals(member) && covenant.mayDraw(member) ? " (draws)" : ""))
                .collect(Collectors.joining(", "));
        return covenant.name().orElse("Unnamed covenant") + ": " + members;
    }

    private static String nameOf(MinecraftServer server, UUID player)
    {
        var online = server.getPlayerList().getPlayer(player);
        return online != null ? online.getScoreboardName() : player.toString().substring(0, 8);
    }
}
