package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart;
import net.voxelindustry.voidheart.common.content.palatine.quickening.Quickening;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningMove;
import net.voxelindustry.voidheart.common.content.palatine.quickening.Quickenings;
import net.voxelindustry.voidheart.common.content.palatine.quickening.SeatWays;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.SealedDoor;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.literal;

/**
 * The Seat's foot for review, under {@code /voidheart palatine quickening}: entered, or the nearest sealed door opened onto it, and what grows there woken, put
 * through a wave of the breath, given any limb soft or hard, cut, opened, set to any of its moves, made whole, slain, and all it left forgotten.
 */
final class QuickeningCommands
{
    private QuickeningCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> build()
    {
        var grow = literal("grow");
        var keep = literal("keep");
        for (var part : QuickPart.values())
        {
            grow.then(literal(name(part)).executes(context -> held(context, "A limb pushes out", (quickening, player) -> quickening.grow(part))));
            keep.then(literal(name(part)).executes(context -> held(context, "A limb is there for good", (quickening, player) -> quickening.keep(part))));
        }
        var attack = literal("attack");
        for (var move : QuickeningMove.values())
            attack.then(literal(name(move)).executes(context -> held(context, "It moves", (quickening, player) -> quickening.attack(move))));
        return literal("quickening").executes(QuickeningCommands::enter)
                .then(literal("open").executes(QuickeningCommands::open))
                .then(literal("seen").executes(QuickeningCommands::seen))
                .then(grow)
                .then(keep)
                .then(attack)
                .then(literal("wake").executes(context -> held(context, "It wakes", (quickening, player) -> quickening.wake())))
                .then(literal("breath").executes(context -> held(context, "A wave passes it", (quickening, player) -> quickening.breath())))
                .then(literal("cut").executes(context -> held(context, "What is soft is cut away", (quickening, player) -> quickening.cut())))
                .then(literal("gape").executes(context -> held(context, "Its crystal opens", (quickening, player) -> quickening.gape())))
                .then(literal("finish").executes(context -> held(context, "It is whole", (quickening, player) -> quickening.finish())))
                .then(literal("slay").executes(context -> held(context, "It is slain", (quickening, player) -> quickening.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE))))
                .then(literal("reset").executes(QuickeningCommands::reset));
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

    private static int enter(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var halls = VoidPalatine.level(context.getSource().getServer());
        if (halls == null)
            return failed(context, "There are no palatine halls");
        Quickenings.start(halls);
        SeatWays.enter(halls, player);
        return said(context, "At the Seat's foot");
    }

    private static int open(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        if (level.dimension() != VoidPalatine.WORLD_KEY)
            return failed(context, "There is no sealed door here");
        var at = player.blockPosition();
        var door = SealedDoor.nearest(Palatine.key(level.getSeed()), at.getX(), at.getY(), at.getZ());
        return door != null && Quickenings.open(level, door) ? said(context, "The nearest sealed door parts") : failed(context, "No door near parts, or it stands parted");
    }

    /** Has the player have seen the other two fall, so that a door answers their shard. */
    private static int seen(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var state = PalatineBossState.get(player.level().getServer());
        for (var boss : List.of(PalatineBoss.SENESCHAL, PalatineBoss.FORGE_MASTER))
        {
            state.fall(boss, 0, List.of(player.getUUID()), true, 0);
            state.recall(boss);
        }
        return said(context, "You have seen the other two fall");
    }

    private static int held(CommandContext<CommandSourceStack> context, String done, BiConsumer<Quickening, ServerPlayer> act) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var quickening = Quickenings.held(player.level());
        if (quickening == null)
            return failed(context, "Nothing grows here");
        act.accept(quickening, player);
        return said(context, done);
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        // Wherever it is asked from
        var halls = player.level().getServer().getLevel(VoidPalatine.WORLD_KEY);
        if (halls != null && Quickenings.held(halls) instanceof Quickening quickening)
            quickening.discard();
        PalatineBossState.get(player.level().getServer()).forget(player.getUUID());
        return said(context, "It starts over, and no boss of the halls remembers you");
    }
}
