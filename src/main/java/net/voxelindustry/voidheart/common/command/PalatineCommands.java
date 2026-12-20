package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.world.palatine.NodeKind;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import static net.minecraft.commands.Commands.literal;

/**
 * A way into the palatine halls and out of them for review, to a node of any kind, and where in them the player stands.
 */
final class PalatineCommands
{
    private PalatineCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        var node = literal("node");
        for (var kind : NodeKind.values())
            node.then(literal(kind.getSerializedName()).executes(context -> node(context, kind)));
        builder.then(literal("palatine")
                .then(literal("enter").executes(PalatineCommands::enter))
                .then(literal("leave").executes(PalatineCommands::leave))
                .then(literal("where").executes(PalatineCommands::where))
                .then(node));
    }

    private static int enter(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (VoidPalatine.level(context.getSource().getServer()) == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        VoidPalatine.enter(player);
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        VoidPalatine.leave(player);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        var node = NodePos.containing(player.getBlockX(), player.getBlockZ());
        var kind = PalatinePlans.get(Palatine.key(player.level().getSeed()), node).kind;
        int storey = VoidPalatine.storeyAt(player.getBlockY());
        context.getSource().sendSuccess(() -> Component.literal("Node " + node.i() + ", " + node.j() + ", a " + kind.getSerializedName()
                + ", storey " + storey + ", " + (player.getBlockX() - node.centreX()) + " " + (player.getBlockZ() - node.centreZ()) + " from its centre"), false);
        return 1;
    }

    private static int node(CommandContext<CommandSourceStack> context, NodeKind kind) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (VoidPalatine.level(context.getSource().getServer()) == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        var reached = VoidPalatine.visit(player, kind);
        context.getSource().sendSuccess(() -> Component.literal("A " + kind.getSerializedName() + " at node " + reached.i() + ", " + reached.j()), false);
        return 1;
    }
}
