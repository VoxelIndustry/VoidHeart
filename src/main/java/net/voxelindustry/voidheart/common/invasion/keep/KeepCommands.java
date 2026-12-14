package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion keep [where|clear|stage <stage>]}: breaks the nearest node as a keep, reports on the nearest keep, removes it or sets its
 * clock to a stage, for review.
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
                .then(stage);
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
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Keep at %d, %d: %s, %.1f min on its clock, %d outposts, %s",
                keep.x(), keep.z(), keep.stage().getSerializedName(), keep.progress(), keep.outposts(), loaded ? "loaded" : "unloaded")), false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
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
