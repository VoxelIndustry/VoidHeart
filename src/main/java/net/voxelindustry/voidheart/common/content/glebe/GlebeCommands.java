package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.SplittableRandom;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** {@code /voidheart glebe info|grow <steps>|scion [wild]|weed}: reviews the glebes near the caller without waiting on their clock. */
public final class GlebeCommands
{
    private static final int INFO_REACH = 16;

    private GlebeCommands()
    {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("glebe")
                .then(literal("info").executes(GlebeCommands::info))
                .then(literal("grow")
                        .then(argument("steps", IntegerArgumentType.integer(1, 2000)).executes(context ->
                                grow(context, IntegerArgumentType.getInteger(context, "steps")))))
                .then(literal("scion").executes(context -> scion(context, false))
                        .then(literal("wild").executes(context -> scion(context, true))))
                .then(literal("weed").executes(GlebeCommands::weed)));
    }

    private static int info(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var glebe = GlebeState.get(level).glebe();
        var here = BlockPos.containing(source.getPosition());
        int shown = 0;
        for (var planting : glebe.plantings())
        {
            var cells = planting.cells();
            boolean near = false;
            for (long cell : cells)
            {
                if (BlockPos.of(cell).closerThan(here, INFO_REACH))
                {
                    near = true;
                    break;
                }
            }
            if (!near)
                continue;
            var lineage = glebe.lineage(planting.lineage());
            shown++;
            source.sendSuccess(() -> Component.literal("Planting " + planting.id() + " of lineage " + planting.lineage() + ": " + planting.size() + " cells, "
                    + planting.cost() + " active, lineage " + lineage.count() + "/" + lineage.reach() + ", weight " + planting.genome().weight() + ", "
                    + planting.genome()), false);
        }
        int count = shown;
        source.sendSuccess(() -> Component.literal(count + " plantings within " + INFO_REACH + " blocks, " + glebe.plantings().size() + " in the level"), false);
        return count;
    }

    private static int grow(CommandContext<CommandSourceStack> context, int steps)
    {
        var level = context.getSource().getLevel();
        int changed = GlebeState.get(level).grow(level, steps);
        context.getSource().sendSuccess(() -> Component.literal("Grew every planting " + steps + " steps, " + changed + " blocks changed"), true);
        return changed;
    }

    private static int scion(CommandContext<CommandSourceStack> context, boolean wild) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var genome = wild ? WildStock.cut(new SplittableRandom(player.getRandom().nextLong())) : WildStock.PLAIN;
        var stack = ScionItem.of(genome);
        if (!player.getInventory().add(stack))
            net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), stack);
        context.getSource().sendSuccess(() -> Component.literal("Gave a scion of " + genome), false);
        return 1;
    }

    private static int weed(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        boolean sprouted = WeedSprouting.sprout(source.getLevel(), BlockPos.containing(source.getPosition()));
        source.sendSuccess(() -> Component.literal(sprouted ? "A weed sprouted nearby" : "No weed sprouted: three stand already or the spot didn't take one"), false);
        return sprouted ? 1 : 0;
    }
}
