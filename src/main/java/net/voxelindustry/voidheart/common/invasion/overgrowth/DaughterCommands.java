package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion overgrowth runner throw [<blocks>]} has the nearest Monstrance throw a runner at once, whatever its stage, the way the caller
 * looks and so far; {@code due} has one at Eden look for ground of its own for the next at once; {@code at <percent>} keeps its latest so far grown until {@code free}, {@code cut} has it wither, {@code where} tells how far each is and
 * {@code forget} takes the latest away. {@code daughter root [<blocks>]} has a daughter garden stand there at once, grown. {@code daughter
 * take <creature>|kinds} has the nearest take one kind or three, {@code peel} takes a whorl off it, {@code snap} has it snap shut, {@code cut} cuts it down,
 * {@code hold} and {@code free} keep it as it stands or let it go on, {@code away <minutes>} what it would with nobody near for so long, {@code go} takes the
 * caller to it, {@code where} tells how it fares and {@code forget} takes it away with its runner.
 */
final class DaughterCommands
{
    private static final int          FAR = 24;
    private static final List<String> KINDS = List.of("minecraft:sheep", "minecraft:cow", "minecraft:pig");

    private DaughterCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> runner()
    {
        return literal("runner")
                .then(literal("throw").executes(context -> sends(context, FAR, false))
                        .then(argument("blocks", IntegerArgumentType.integer(8, RunnerRules.FURTHEST)).executes(context -> sends(context, IntegerArgumentType.getInteger(context, "blocks"), false))))
                .then(literal("due").executes(context -> OvergrowthCommands.monstrance(context, (level, mother) -> mother.runnerIn = 0)))
                .then(literal("at").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> latest(context, (level, mother, runner) ->
                {
                    for (int i = 0; i < runner.standing.length; i++)
                        if (runner.standing[i] != null)
                        {
                            runner.standing[i].discard();
                            runner.standing[i] = null;
                        }
                    runner.grown = runner.way.length() * IntegerArgumentType.getInteger(context, "percent") / 100;
                    runner.held = true;
                }))))
                .then(literal("free").executes(context -> latest(context, (level, mother, runner) -> runner.held = false)))
                .then(literal("cut").executes(context -> latest(context, (level, mother, runner) -> Runners.withers(level, mother, runner, 0))))
                .then(literal("where").executes(context -> OvergrowthCommands.monstrance(context, (level, mother) ->
                {
                    told(context, "It keeps " + RunnerRules.keeps(mother.tally.kinds()) + " and throws the next in " + mother.runnerIn / 20 + " s");
                    for (var runner : mother.runners)
                        told(context, "One to " + mother.spot.offset(runner.way.dx(), 0, runner.way.dz()).toShortString() + ", " + Math.round(runner.grown) + " of "
                                + Math.round(runner.way.length()) + " blocks" + (runner.rooted == null ? "" : ", rooted"));
                })))
                .then(literal("forget").executes(context -> latest(context, Runners::forget)));
    }

    static LiteralArgumentBuilder<CommandSourceStack> daughter()
    {
        return literal("daughter")
                .then(literal("root").executes(context -> sends(context, FAR, true))
                        .then(argument("blocks", IntegerArgumentType.integer(8, RunnerRules.FURTHEST)).executes(context -> sends(context, IntegerArgumentType.getInteger(context, "blocks"), true))))
                .then(literal("take").then(argument("creature", IdentifierArgument.id()).suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.keySet(), builder)).executes(context -> nearest(context, (level, one) ->
                        Monstrances.take(level, one, Monstrances.creature(IdentifierArgument.getId(context, "creature").toString()))))))
                .then(literal("kinds").executes(context -> nearest(context, (level, one) -> KINDS.forEach(kind -> Monstrances.take(level, one, Monstrances.creature(kind))))))
                .then(literal("peel").executes(context -> nearest(context, (level, one) ->
                {
                    one.daughter.body = new DaughterRules.Body(Math.max(0, one.daughter.body.whorls() - 1), 0);
                    one.daughter.struck = level.getGameTime();
                })))
                .then(literal("snap").executes(context -> nearest(context, (level, one) ->
                {
                    if (one.daughter.standing != null)
                        Daughters.snap(level, one.daughter);
                })))
                .then(literal("cut").executes(context -> nearest(context, Daughters::cut)))
                .then(literal("hold").executes(context -> nearest(context, (level, one) -> one.held = true)))
                .then(literal("free").executes(context -> nearest(context, (level, one) -> one.held = false)))
                .then(literal("away").then(argument("minutes", IntegerArgumentType.integer(1)).executes(context -> nearest(context, (level, one) ->
                        one.seen -= IntegerArgumentType.getInteger(context, "minutes") * 1200L))))
                .then(literal("go").executes(context -> nearest(context, (level, one) ->
                {
                    if (context.getSource().getEntity() != null)
                        context.getSource().getEntity().teleportTo(level, one.spot.getX() + 0.5, one.spot.getY() + 1, one.spot.getZ() + 6.5, Set.of(), 180, 15, false);
                })))
                .then(literal("where").executes(context -> nearest(context, (level, one) ->
                {
                })))
                .then(literal("forget").executes(context -> nearest(context, Monstrances::forget)));
    }

    /** Throws one the way the caller looks, and has it rooted and its daughter grown at once if asked. */
    private static int sends(CommandContext<CommandSourceStack> context, int blocks, boolean rooted)
    {
        double yaw = Math.toRadians(context.getSource().getRotation().y);
        return OvergrowthCommands.monstrance(context, (level, mother) ->
        {
            var to = Runners.ground(level, mother.spot.offset((int) Math.round(-Math.sin(yaw) * blocks), 0, (int) Math.round(Math.cos(yaw) * blocks)));
            if (to == null)
            {
                told(context, "No open ground there");
                return;
            }
            var runner = Runners.send(level, mother, to);
            if (rooted)
                Daughters.root(level, mother, runner, to).age = DaughterRules.SWELLS;
            told(context, "It goes to " + to.toShortString());
        });
    }

    private interface Does
    {
        void accept(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner);
    }

    private static int latest(CommandContext<CommandSourceStack> context, Does does)
    {
        return OvergrowthCommands.monstrance(context, (level, mother) ->
        {
            if (mother.runners.isEmpty())
                told(context, "It has thrown none");
            else
                does.accept(level, mother, mother.runners.getLast());
        });
    }

    private static int nearest(CommandContext<CommandSourceStack> context, BiConsumer<ServerLevel, OvergrowthState.Overgrowth> does)
    {
        var level = context.getSource().getLevel();
        var state = OvergrowthState.get(level);
        var one = state.nearestDaughter(BlockPos.containing(context.getSource().getPosition()));
        if (one == null)
        {
            context.getSource().sendFailure(Component.literal("No daughter garden in this level"));
            return 0;
        }
        does.accept(level, one);
        state.setDirty();
        told(context, "The daughter garden at " + one.spot.toShortString() + ", " + Math.round(Vec3.atCenterOf(one.spot).distanceTo(Vec3.atCenterOf(one.daughter.mother)))
                + " blocks from its mother, is at its " + one.tally.stage().key() + ", " + one.tally.kinds() + " kinds, " + one.daughter.body.whorls() + " whorls and "
                + Math.round(one.daughter.body.harm()) + " harm on it, its Verdure " + Math.round(one.spread) + " blocks out");
        return 1;
    }

    private static void told(CommandContext<CommandSourceStack> context, String what)
    {
        context.getSource().sendSuccess(() -> Component.literal(what), false);
    }
}
