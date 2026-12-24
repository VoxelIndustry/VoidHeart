package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.CourtRule;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.Courts;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.HighSeneschal;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.literal;

/**
 * The High Seneschal's court for review, under {@code /voidheart palatine seneschal}: before a statue it may be called at, called there, set to do any one thing
 * or call any one rule, brought to its next statue or down on its feet, slain, and what it leaves and remembers.
 */
final class CourtCommands
{
    private static final double REMNANT_AHEAD = 4;

    private CourtCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> build()
    {
        var act = literal("act");
        for (var kind : List.of(SeneschalArms.Act.SLAM, SeneschalArms.Act.SWEEP, SeneschalArms.Act.CLAP, SeneschalArms.Act.PLUCK))
            act.then(literal(name(kind)).executes(context -> held(context, "Its hands come", (seneschal, player) -> seneschal.begin(kind, player))));
        var attack = literal("attack");
        for (var phase : List.of(HighSeneschal.Phase.REAP, HighSeneschal.Phase.LINE, HighSeneschal.Phase.BOW))
            attack.then(literal(name(phase)).executes(context -> held(context, "It moves", (seneschal, player) -> seneschal.attack(phase))));
        var rule = literal("rule");
        for (var kind : CourtRule.values())
            rule.then(literal(name(kind)).executes(context -> held(context, "It calls the rule", (seneschal, player) -> seneschal.call(kind))));
        return literal("seneschal").executes(CourtCommands::visit)
                .then(literal("call").executes(CourtCommands::call))
                .then(act)
                .then(attack)
                .then(rule)
                .then(literal("receive").executes(context -> held(context, "It lays its arm down", (seneschal, player) -> seneschal.receiveNow())))
                .then(literal("next").executes(context -> held(context, "Its statue breaks", (seneschal, player) -> seneschal.breakStatue())))
                .then(literal("stand").executes(context -> held(context, "It comes down", (seneschal, player) -> seneschal.standNow(player.level()))))
                .then(literal("slay").executes(context -> held(context, "It is slain",
                        (seneschal, player) -> seneschal.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE))))
                .then(literal("staff").executes(CourtCommands::staff))
                .then(literal("reset").executes(CourtCommands::reset));
    }

    private static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static int said(CommandContext<CommandSourceStack> context, String said)
    {
        context.getSource().sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    private static int failed(CommandContext<CommandSourceStack> context, String said)
    {
        context.getSource().sendFailure(Component.literal(said));
        return 0;
    }

    private static boolean outside(ServerPlayer player)
    {
        return player.level().dimension() != VoidPalatine.WORLD_KEY;
    }

    private static int visit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        try
        {
            VoidPalatine.visitSpot(context.getSource().getPlayerOrException(), "colossus");
        }
        catch (IllegalStateException e)
        {
            return failed(context, e.getMessage());
        }
        return said(context, "Before a statue of a processional; call it here");
    }

    private static int call(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (outside(player))
            return failed(context, "Not in the palatine halls");
        if (Courts.held(player.level()) != null)
            return failed(context, "It holds court already");
        var statue = Courts.nearest(player.level(), player.position());
        if (statue == null || Courts.open(player.level(), statue) == null)
            return failed(context, "No statue it could be called at near");
        return said(context, "It wakes in the statue at " + statue.seat().toShortString());
    }

    private static int held(CommandContext<CommandSourceStack> context, String done, BiConsumer<HighSeneschal, ServerPlayer> act) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var seneschal = Courts.held(player.level());
        if (seneschal == null)
            return failed(context, "It holds no court here");
        act.accept(seneschal, player);
        return said(context, done);
    }

    private static int staff(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        var state = PalatineBossState.get(level.getServer());
        state.fall(PalatineBoss.SENESCHAL, 0, List.of(player.getUUID()), true, 0);
        state.recall(PalatineBoss.SENESCHAL);
        var at = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(REMNANT_AHEAD));
        PalatineBosses.leave(level, PalatineBoss.SENESCHAL, at.x, at.y, at.z, player.getYRot() + 180);
        return said(context, "Its staff stands before you; it holds something out only if it hadn't fallen to you before");
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        // Wherever it is asked from
        var halls = player.level().getServer().getLevel(VoidPalatine.WORLD_KEY);
        if (halls != null && Courts.held(halls) instanceof HighSeneschal seneschal)
            seneschal.discard();
        var state = PalatineBossState.get(player.level().getServer());
        state.recall(PalatineBoss.SENESCHAL);
        state.forget(player.getUUID());
        return said(context, "Its court is closed, it may be called again and no boss of the halls remembers you");
    }
}
