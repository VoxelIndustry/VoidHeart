package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;

import java.util.Comparator;
import java.util.Map;
import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion overgrowth nuncio come} has the nearest overgrowth's walk out at once, whatever its stage, and {@code rest} keeps the next one
 * off for good; {@code stand} stands one up where the caller is, turned as they are, robed by the nearest overgrowth or in a few common hides. {@code eggs}
 * sets how many it bears, {@code lay|give|bless|clap|lob} has the nearest one do that, {@code still} and {@code at <percent>} keep it as it stands or so far
 * through what it is at until {@code free}, {@code fall} slays it, {@code dry} has it wither and {@code where} tells how it fares.
 */
final class NuncioCommands
{
    private static final double REACH = 64;
    private static final Map<String, Move> MOVES = Map.of("lay", Move.LAYS, "give", Move.GIVES, "bless", Move.BLESSES, "clap", Move.CLAPS, "lob", Move.LOBS);

    private NuncioCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> nuncio()
    {
        var nuncio = literal("nuncio")
                .then(literal("come").executes(context -> OvergrowthCommands.monstrance(context, Nuncios::come)))
                .then(literal("rest").executes(context -> OvergrowthCommands.monstrance(context, (level, overgrowth) ->
                {
                    if (overgrowth.nuncio != null)
                        overgrowth.nuncio.discard();
                    overgrowth.nuncioAt = Long.MAX_VALUE;
                })))
                .then(literal("stand").executes(NuncioCommands::stand))
                .then(literal("eggs").then(argument("eggs", IntegerArgumentType.integer(0, NuncioRules.EGGS)).executes(context -> nearest(context, (level, one) ->
                        one.eggs(IntegerArgumentType.getInteger(context, "eggs"))))))
                .then(literal("still").executes(context -> nearest(context, (level, one) -> one.hold(true))))
                .then(literal("at").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> nearest(context, (level, one) ->
                {
                    one.be(one.move().ends * IntegerArgumentType.getInteger(context, "percent") / 100);
                    one.hold(true);
                }))))
                .then(literal("free").executes(context -> nearest(context, (level, one) -> one.hold(false))))
                .then(literal("fall").executes(context -> nearest(context, (level, one) -> one.kill(level))))
                .then(literal("dry").executes(context -> nearest(context, (level, one) -> one.falls(level))))
                .then(literal("where").executes(context -> nearest(context, (level, one) -> told(context, "At " + one.blockPosition().toShortString() + ", "
                        + one.move().name().toLowerCase(java.util.Locale.ROOT) + ", " + Math.round(one.getHealth()) + " of " + Math.round(one.getMaxHealth()) + " health, " + one.eggs()
                        + " eggs, " + one.brood() + " of its brood, " + (one.getTarget() instanceof LivingEntity foe ? "after " + foe.getName().getString() : "after nobody")))));
        MOVES.forEach((name, move) -> nuncio.then(literal(name).executes(context -> nearest(context, (level, one) ->
        {
            if (!one.does(level, move))
                told(context, "Nobody near for that");
        }))));
        return nuncio;
    }

    private static int stand(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var at = source.getPosition();
        var overgrowth = OvergrowthState.get(level).nearestOpen(BlockPos.containing(at));
        Nuncio.stand(level, overgrowth == null ? BlockPos.containing(at) : overgrowth.spot, at, source.getRotation().y, overgrowth == null ? Nuncios.KINDS : Nuncios.kinds(overgrowth),
                NuncioRules.STARTS, false);
        told(context, "A Nuncio stands");
        return 1;
    }

    private static int nearest(CommandContext<CommandSourceStack> context, BiConsumer<ServerLevel, Nuncio> does)
    {
        var at = context.getSource().getPosition();
        var level = context.getSource().getLevel();
        var one = level.getEntitiesOfClass(Nuncio.class, new AABB(at, at).inflate(REACH)).stream().min(Comparator.comparingDouble(any -> any.distanceToSqr(at)));
        if (one.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No Nuncio near"));
            return 0;
        }
        does.accept(level, one.get());
        return 1;
    }

    private static void told(CommandContext<CommandSourceStack> context, String line)
    {
        context.getSource().sendSuccess(() -> Component.literal(line), false);
    }
}
