package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.abysswell.WellContent;
import net.voxelindustry.voidheart.common.content.abysswell.WellHeartBlock;
import net.voxelindustry.voidheart.common.content.abysswell.WellHeartTile;
import net.voxelindustry.voidheart.common.content.abysswell.WellLayout;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Ways to review the Abyss Well: raise one before the player that runs on nothing, move its search on, open its portal and shut it.
 */
final class AbyssWellCommands
{
    private static final int SEARCH_RADIUS = 16;
    /** How far before the player a well is raised, from them to its heart. */
    private static final int AHEAD = 5;

    private AbyssWellCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("abysswell")
                .then(literal("build").executes(AbyssWellCommands::build))
                .then(literal("fill").executes(context -> work(context, "Filled the well with essence", WellHeartTile::fill)))
                .then(literal("search")
                        .then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(AbyssWellCommands::search)))
                .then(literal("open").executes(context -> work(context, "The well finds its way", heart ->
                {
                    heart.setFree(true);
                    heart.skipTo(context.getSource().getLevel(), 1);
                })))
                .then(literal("close").executes(AbyssWellCommands::close)));
    }

    /** A whole well a few blocks before the player, its mirror facing them, free to run. */
    private static int build(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var facing = player.getDirection().getOpposite();
        var origin = player.blockPosition().relative(facing, -AHEAD).above();
        level.setBlockAndUpdate(origin, WellContent.WELL_HEART.defaultBlockState().setValue(WellHeartBlock.FACING, facing));
        for (var part : WellLayout.parts())
            level.setBlockAndUpdate(origin.offset(part.offset(facing)), WellContent.block(part.kind()).defaultBlockState());
        if (level.getBlockEntity(origin) instanceof WellHeartTile heart)
        {
            heart.setOwner(player.getUUID());
            heart.setFree(true);
        }
        context.getSource().sendSuccess(() -> Component.literal("Raised a well at " + origin.toShortString()), false);
        return 1;
    }

    /** Gives up the nearest well's search or shuts its portal, which it won't do between finding its way and opening. */
    private static int close(CommandContext<CommandSourceStack> context)
    {
        var heart = nearest(context);
        if (heart != null && !heart.stopSearch())
        {
            context.getSource().sendFailure(Component.literal("The well has nothing to let go of now"));
            return 0;
        }
        return work(context, "The well lets go", well ->
        {
        });
    }

    private static int search(CommandContext<CommandSourceStack> context)
    {
        int percent = IntegerArgumentType.getInteger(context, "percent");
        return work(context, "The search is " + percent + "% done", heart ->
        {
            heart.setFree(true);
            heart.skipTo(context.getSource().getLevel(), percent / 100F);
        });
    }

    private static int work(CommandContext<CommandSourceStack> context, String done, java.util.function.Consumer<WellHeartTile> work)
    {
        var heart = nearest(context);
        if (heart == null)
        {
            context.getSource().sendFailure(Component.literal("No formed well within " + SEARCH_RADIUS + " blocks"));
            return 0;
        }
        work.accept(heart);
        context.getSource().sendSuccess(() -> Component.literal(done), false);
        return 1;
    }

    private static @Nullable WellHeartTile nearest(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        var at = BlockPos.containing(context.getSource().getPosition());
        return BlockPos.betweenClosedStream(at.offset(-SEARCH_RADIUS, -SEARCH_RADIUS, -SEARCH_RADIUS), at.offset(SEARCH_RADIUS, SEARCH_RADIUS, SEARCH_RADIUS))
                .filter(pos -> level.getBlockState(pos).is(WellContent.WELL_HEART))
                .map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(at)))
                .map(pos -> level.getBlockEntity(pos) instanceof WellHeartTile heart && heart.isFormed() ? heart : null)
                .filter(java.util.Objects::nonNull)
                .findFirst().orElse(null);
    }
}
