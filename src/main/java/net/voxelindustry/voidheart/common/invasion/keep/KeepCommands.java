package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrisons;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSortieMarch;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSorties;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion keep [where|clear|stage <stage>|rise [all|reset|piece <name>]|garrison [man|disband]]}: breaks the nearest node as a keep,
 * reports on the nearest keep, removes it, sets its clock to a stage, raises its fortress's pieces now, or reports on, mans or sends away its garrison,
 * for review.
 */
public final class KeepCommands
{
    private KeepCommands()
    {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> keep()
    {
        var stage = literal("stage");
        for (var each : KeepStage.values())
            stage.then(literal(each.getSerializedName()).executes(context -> stage(context, each)));
        return literal("keep")
                .executes(KeepCommands::breakNearest)
                .then(literal("where").executes(KeepCommands::where))
                .then(literal("clear").executes(KeepCommands::clear))
                .then(stage)
                .then(literal("rise")
                        .executes(KeepCommands::riseNext)
                        .then(literal("all").executes(KeepCommands::riseAll))
                        .then(literal("reset").executes(KeepCommands::riseReset))
                        .then(literal("piece").then(argument("name", StringArgumentType.word()).executes(KeepCommands::risePiece))))
                .then(literal("garrison")
                        .executes(KeepCommands::garrison)
                        .then(literal("man").executes(KeepCommands::garrisonMan))
                        .then(literal("disband").executes(KeepCommands::garrisonDisband)))
                .then(literal("sortie")
                        .executes(KeepCommands::sortie)
                        .then(literal("now").executes(KeepCommands::sortieNow))
                        .then(literal("recall").executes(KeepCommands::sortieRecall)));
    }

    private static int breakNearest(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var position = context.getSource().getPosition();
        var node = LeyLattice.get(level).flatMap(lattice -> lattice.nearestNode((int) Math.floor(position.x), (int) Math.floor(position.z)));
        if (node.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No ley node near"));
            return 0;
        }
        var keep = Keeps.breakNode(level, node.get().id());
        if (keep == null)
        {
            context.getSource().sendFailure(Component.literal("The nearest node is already broken"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Broke the node at " + keep.x() + ", " + keep.z() + " as a keep"), true);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        boolean loaded = level.isPositionEntityTicking(new BlockPos(keep.x(), level.getSeaLevel(), keep.z()));
        var plan = KeepPlan.of(keep.seed());
        var rising = KeepRising.rising(keep);
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Keep at %d, %d: %s, %.1f min on its clock, %d outposts, %s, ground at %s, %d of %d pieces risen%s",
                keep.x(), keep.z(), keep.stage().getSerializedName(), keep.progress(), keep.outposts(), loaded ? "loaded" : "unloaded",
                keep.base() == KeepBreach.NO_BASE ? "unknown" : Integer.toString(keep.base()), keep.raised(), plan.pieces().size(),
                rising == null ? "" : ", " + rising.name() + " rising")), false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        KeepGarrisons.disband(context.getSource().getLevel(), keep);
        KeepState.get(context.getSource().getLevel()).remove(keep.node());
        context.getSource().sendSuccess(() -> Component.literal("Removed the keep at " + keep.x() + ", " + keep.z()), true);
        return 1;
    }

    private static int stage(CommandContext<CommandSourceStack> context, KeepStage stage)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        Keeps.setStage(context.getSource().getLevel(), keep, stage);
        context.getSource().sendSuccess(() -> Component.literal("The keep at " + keep.x() + ", " + keep.z() + " now stands at " + stage.getSerializedName()), true);
        return 1;
    }

    private static int riseNext(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var pieces = KeepPlan.of(keep.seed()).pieces();
        if (keep.raised() >= pieces.size())
        {
            context.getSource().sendFailure(Component.literal("Every piece of this keep has risen"));
            return 0;
        }
        var piece = pieces.get(keep.raised());
        KeepRising.raise(context.getSource().getLevel(), keep, piece);
        context.getSource().sendSuccess(() -> Component.literal("The " + piece.name() + " rises"), true);
        return 1;
    }

    private static int risePiece(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        String name = StringArgumentType.getString(context, "name");
        var piece = KeepPlan.of(keep.seed()).pieces().stream().filter(each -> each.name().equals(name)).findFirst();
        if (piece.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No piece is called " + name));
            return 0;
        }
        KeepRising.raise(context.getSource().getLevel(), keep, piece.get());
        context.getSource().sendSuccess(() -> Component.literal("The " + name + " rises"), true);
        return 1;
    }

    private static int riseAll(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        int raised = KeepRising.raiseAll(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("Landed " + raised + " pieces of the keep's " + keep.stage().getSerializedName()), true);
        return 1;
    }

    private static int riseReset(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        KeepRising.forget(context.getSource().getLevel(), keep);
        KeepGarrisons.disband(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("The keep forgot what rose; its pieces rise again over what stands"), true);
        return 1;
    }

    private static int garrison(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var plan = KeepPlan.of(keep.seed());
        var counts = new EnumMap<KeepGarrison.Troop, int[]>(KeepGarrison.Troop.class);
        for (int index = 0; index < plan.posts().size(); index++)
        {
            var troop = KeepGarrison.troop(plan, index);
            if (troop == null)
                continue;
            long state = KeepGarrison.state(keep.garrison(), index);
            var count = counts.computeIfAbsent(troop, each -> new int[4]);
            count[KeepGarrison.ready(plan, index, keep.raised(), keep.stage()) ? 0 : 3]++;
            if (state == KeepGarrison.MANNED)
                count[1]++;
            else if (state >= KeepGarrison.FELL)
                count[2]++;
        }
        var line = new StringBuilder("Garrison:");
        counts.forEach((troop, count) -> line.append(String.format(Locale.ROOT, " %s %d standing, %d fallen of %d ready (%d to come);",
                troop.name().toLowerCase(Locale.ROOT), count[1], count[2], count[0], count[3])));
        context.getSource().sendSuccess(() -> Component.literal(line.toString()), false);
        return 1;
    }

    private static int garrisonMan(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        var plan = KeepPlan.of(keep.seed());
        int manned = 0;
        for (int index = 0; index < plan.posts().size(); index++)
        {
            if (!KeepGarrison.ready(plan, index, keep.raised(), keep.stage()) || KeepGarrison.state(keep.garrison(), index) == KeepGarrison.MANNED)
                continue;
            if (KeepGarrisons.man(level, keep, plan, index) == null)
                continue;
            keep.setPost(index, KeepGarrison.MANNED);
            manned++;
        }
        KeepState.get(level).changed();
        int count = manned;
        context.getSource().sendSuccess(() -> Component.literal("Manned " + count + " posts"), true);
        return 1;
    }

    private static int garrisonDisband(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        KeepGarrisons.disband(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("The keep's garrison is gone; its posts are manned again as if new"), true);
        return 1;
    }

    private static int sortie(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        int out = KeepSortieMarch.members(level, keep).size();
        long since = (level.getGameTime() - keep.lastSortie()) / 20;
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Sorties %s, reach %d; %d out, the last %d s ago",
                KeepSorties.sallies(keep.stage()) ? "sent" : "not yet sent", KeepSorties.reach(keep.stage()), out, since)), false);
        return 1;
    }

    private static int sortieNow(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        var level = context.getSource().getLevel();
        var at = context.getSource().getPosition();
        var sortie = KeepSortieMarch.launch(level, keep, KeepPlan.of(keep.seed()), new int[] { (int) Math.floor(at.x), (int) Math.floor(at.z) });
        context.getSource().sendSuccess(() -> Component.literal("A sortie of " + sortie.size() + " marches on you"), true);
        return 1;
    }

    private static int sortieRecall(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        int recalled = KeepSortieMarch.recall(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("Recalled " + recalled + " of the sortie"), true);
        return 1;
    }

    private static @Nullable KeepBreach nearest(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return null;
        var position = context.getSource().getPosition();
        var keep = Keeps.nearest(level, position.x, position.z);
        if (keep.isEmpty())
            context.getSource().sendFailure(Component.literal("No keep stands"));
        return keep.orElse(null);
    }

    private static @Nullable ServerLevel overworld(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        if (level.dimension() != Level.OVERWORLD)
        {
            context.getSource().sendFailure(Component.literal("Keeps only rise in the overworld"));
            return null;
        }
        return level;
    }
}
