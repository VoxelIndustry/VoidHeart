package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterRanks;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterState;
import net.voxelindustry.voidheart.common.content.conquest.muster.Musters;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import net.voxelindustry.voidheart.common.content.conquest.muster.Roll;

import java.util.Comparator;
import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Ways to review a muster: stand a stocked perch with a squad before it, lay it a road, tell where every squad is and end them. */
final class MusterCommands
{
    private static final int AWAY = 4, MARKED = 12, FARTHEST = 256;

    private MusterCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> muster()
    {
        var shape = argument("shape", StringArgumentType.word()).executes(MusterCommands::raise);
        return literal("muster")
                .then(literal("raise").then(argument("count", IntegerArgumentType.integer(MusterBalance.LEAST, MusterBalance.MOST))
                        .then(argument("size", StringArgumentType.word()).then(argument("form", StringArgumentType.string())
                                .then(argument("parts", StringArgumentType.string()).then(shape))))))
                .then(literal("road").then(argument("blocks", IntegerArgumentType.integer(MARKED, FARTHEST)).executes(MusterCommands::road)))
                .then(literal("where").executes(MusterCommands::where))
                .then(literal("disband").executes(MusterCommands::disband));
    }

    private static int raise(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var looked = player.getDirection();
        raise(context.getSource().getLevel(), player.blockPosition().relative(looked, AWAY), looked.getOpposite(), LineCommands.design(context), IntegerArgumentType.getInteger(context, "count"));
        return 1;
    }

    /** Stands a perch that lacks nothing with as many soldiers as it calls already in their places. */
    static void raise(ServerLevel level, BlockPos foot, Direction front, AbominationDesign design, int count)
    {
        MusterContent.PERCH.build(level, foot, front);
        if (!(level.getBlockEntity(foot) instanceof PerchTile perch))
            return;
        perch.stock();
        perch.setRoll(new Roll(List.of(new Roll.Entry(design, count))));
        for (int place = 0; place < count; place++)
        {
            var soldier = FactoryContent.SOLDIER.create(level, EntitySpawnReason.COMMAND);
            if (soldier == null)
                continue;
            var post = MusterRanks.at(foot, front, place);
            soldier.standUp(design, HeldArms.NONE, post, front.toYRot());
            soldier.dismiss(foot, post, front);
            level.addFreshEntity(soldier);
        }
    }

    private static int road(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var level = context.getSource().getLevel();
        var player = context.getSource().getPlayerOrException();
        var roads = MusterState.of(level).roads();
        var last = roads.perches().stream().min(Comparator.comparingDouble(perch -> perch.distSqr(player.blockPosition()))).orElse(null);
        if (last == null)
        {
            context.getSource().sendFailure(Component.literal("No perch stands here"));
            return 0;
        }
        int blocks = IntegerArgumentType.getInteger(context, "blocks");
        for (int far = MARKED; far <= blocks; far += MARKED)
        {
            var mark = last.relative(player.getDirection(), MARKED);
            level.setBlockAndUpdate(mark, MusterContent.WAYMARK.defaultBlockState());
            Musters.mark(level, mark, last);
            last = mark;
        }
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context)
    {
        var squads = MusterState.of(context.getSource().getLevel()).squads();
        for (var squad : squads)
            context.getSource().sendSuccess(() -> Component.literal(squad.toString()), false);
        return squads.size();
    }

    private static int disband(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        var state = MusterState.of(level);
        var squads = List.copyOf(state.squads());
        squads.forEach(squad -> Musters.disband(level, state, squad));
        return squads.size();
    }
}
