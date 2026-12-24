package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeMaster;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgePhase;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeWays;
import net.voxelindustry.voidheart.common.content.palatine.forge.Forges;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.literal;

/**
 * The forge under the palatine halls for review, under {@code /voidheart palatine forge}: entered, its master woken, armed with any of his weapons as made or
 * improved, set to any one attack, sent to his anvil, his weapon broken there, brought to his last, slain, and what he leaves and remembers.
 */
final class ForgeCommands
{
    private static final double REMNANT_AHEAD = 4;

    private ForgeCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> build()
    {
        var weapon = literal("weapon");
        for (var kind : Arsenal.Weapon.values())
            weapon.then(literal(name(kind)).executes(context -> held(context, "He takes it up", (master, player) -> master.arm(kind, false)))
                    .then(literal("warp").executes(context -> held(context, "He takes it up, improved", (master, player) -> master.arm(kind, true)))));
        var attack = literal("attack");
        for (var phase : ForgePhase.values())
        {
            if (phase.attacks())
                attack.then(literal(name(phase)).executes(context -> held(context, "He moves", (master, player) -> master.attack(phase))));
        }
        return literal("forge").executes(ForgeCommands::enter)
                .then(weapon)
                .then(attack)
                .then(literal("wake").executes(context -> held(context, "He looks up", (master, player) -> master.wake())))
                .then(literal("temper").executes(context -> held(context, "He goes back to his anvil", (master, player) -> master.goBack())))
                .then(literal("shatter").executes(context -> held(context, "What he holds breaks", (master, player) -> master.shatter(player.level()))))
                .then(literal("last").executes(context -> held(context, "All he made is broken", (master, player) -> master.lastNow())))
                .then(literal("slay").executes(context -> held(context, "He is slain", (master, player) -> master.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE))))
                .then(literal("hammer").executes(ForgeCommands::hammer))
                .then(literal("reset").executes(ForgeCommands::reset));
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
        ForgeWays.enter(halls, player);
        return said(context, "In the forge");
    }

    private static int held(CommandContext<CommandSourceStack> context, String done, BiConsumer<ForgeMaster, ServerPlayer> act) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var master = Forges.held(player.level());
        if (master == null)
            return failed(context, "Nobody is at the forge here");
        act.accept(master, player);
        return said(context, done);
    }

    private static int hammer(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var state = PalatineBossState.get(level.getServer());
        state.fall(PalatineBoss.FORGE_MASTER, 0, List.of(player.getUUID()), true, 0);
        state.recall(PalatineBoss.FORGE_MASTER);
        var at = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(REMNANT_AHEAD));
        PalatineBosses.leave(level, PalatineBoss.FORGE_MASTER, at.x, at.y, at.z, player.getYRot() + 180);
        return said(context, "His hammer stands before you; it holds something out only if he hadn't fallen to you before");
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        // Wherever it is asked from
        var halls = player.level().getServer().getLevel(VoidPalatine.WORLD_KEY);
        if (halls != null && Forges.held(halls) instanceof ForgeMaster master)
            master.discard();
        var state = PalatineBossState.get(player.level().getServer());
        state.recall(PalatineBoss.FORGE_MASTER);
        state.forget(player.getUUID());
        return said(context, "He is back at his anvil, and no boss of the halls remembers you");
    }
}
