package net.voxelindustry.voidheart.common.invasion.worm;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion worm ...}: sends out, works and ends a breach's worm and its belly for review.
 */
public final class WormCommands
{
    private static final double FIND_RANGE = 256;

    private WormCommands()
    {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> tree()
    {
        return literal("worm")
                .then(literal("summon").executes(context -> summon(context, null))
                        .then(literal("land").executes(context -> summon(context, false)))
                        .then(literal("sea").executes(context -> summon(context, true))))
                .then(literal("where").executes(WormCommands::where))
                .then(literal("lunge").executes(WormCommands::lunge))
                .then(literal("swallow").executes(WormCommands::swallow))
                .then(literal("spray").executes(WormCommands::spray))
                .then(literal("slay").executes(WormCommands::slay))
                .then(literal("enter").executes(WormCommands::enter))
                .then(literal("leave").executes(WormCommands::leave))
                .then(literal("wait").executes(WormCommands::forgetWait))
                .then(literal("heart").then(literal("slay").executes(WormCommands::slayHeart)));
    }

    private static int summon(CommandContext<CommandSourceStack> context, @Nullable Boolean sea)
    {
        var level = context.getSource().getLevel();
        if (level.dimension() != Level.OVERWORLD)
        {
            context.getSource().sendFailure(Component.literal("Breaches only open in the overworld"));
            return 0;
        }
        var position = context.getSource().getPosition();
        var breach = Breaches.nearest(level, position.x, position.z);
        if (breach == null)
        {
            context.getSource().sendFailure(Component.literal("No breach is open"));
            return 0;
        }
        var worm = sea == null ? Jormungandrs.sendOut(level, breach) : Jormungandrs.sendOut(level, breach, sea);
        if (worm == null)
        {
            context.getSource().sendFailure(Component.literal("The worm found no room to come out"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("A " + (worm.isSea() ? "sea" : "land") + " worm came out, belly " + worm.belly()), true);
        return 1;
    }

    private static @Nullable Jormungandr nearest(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        var position = context.getSource().getPosition();
        var worm = level.getEntitiesOfClass(Jormungandr.class, new AABB(position, position).inflate(FIND_RANGE), Jormungandr::isAlive).stream()
                .min(Comparator.comparingDouble(w -> w.distanceToSqr(position))).orElse(null);
        if (worm == null)
            context.getSource().sendFailure(Component.literal("No worm near"));
        return worm;
    }

    private static int where(CommandContext<CommandSourceStack> context)
    {
        var worm = nearest(context);
        if (worm == null)
            return 0;
        var belly = BellyState.get(context.getSource().getServer()).get(worm.belly());
        context.getSource().sendSuccess(() -> Component.literal(String.format("Worm at %d %d %d, %s, %s, health %.0f/%.0f, belly %d%s", worm.getBlockX(), worm.getBlockY(),
                worm.getBlockZ(), worm.isSea() ? "sea" : "land", worm.phase().name().toLowerCase(), worm.getHealth(), worm.getMaxHealth(), worm.belly(),
                belly != null && belly.heartBroken() ? ", heart broken" : "")), false);
        return 1;
    }

    private static int lunge(CommandContext<CommandSourceStack> context)
    {
        var player = context.getSource().getPlayer();
        var worm = nearest(context);
        if (worm == null || player == null)
            return 0;
        worm.hunt(player);
        context.getSource().sendSuccess(() -> Component.literal("The worm comes for you"), false);
        return 1;
    }

    private static int swallow(CommandContext<CommandSourceStack> context)
    {
        var player = context.getSource().getPlayer();
        var worm = nearest(context);
        if (worm == null || player == null)
            return 0;
        return worm.swallow(context.getSource().getLevel(), player) ? 1 : 0;
    }

    private static int spray(CommandContext<CommandSourceStack> context)
    {
        var worm = nearest(context);
        if (worm == null)
            return 0;
        var level = context.getSource().getLevel();
        var segment = worm.segments().isEmpty() ? null : worm.segments().get(worm.segments().size() / 2);
        var from = segment != null ? segment.getBoundingBox().getCenter() : worm.position();
        WormBlood.spray(level, worm, from, context.getSource().getPosition());
        return 1;
    }

    private static int slay(CommandContext<CommandSourceStack> context)
    {
        var worm = nearest(context);
        if (worm == null)
            return 0;
        var level = context.getSource().getLevel();
        var player = context.getSource().getPlayer();
        worm.hurtServer(level, player != null ? level.damageSources().playerAttack(player) : level.damageSources().genericKill(), Float.MAX_VALUE);
        context.getSource().sendSuccess(() -> Component.literal("Slew the worm"), true);
        return 1;
    }

    /** Into the belly of the nearest worm, or of the newest worm when none is near. */
    private static int enter(CommandContext<CommandSourceStack> context)
    {
        var player = context.getSource().getPlayer();
        if (player == null)
            return 0;
        var level = context.getSource().getLevel();
        var worm = level.getEntitiesOfClass(Jormungandr.class, player.getBoundingBox().inflate(FIND_RANGE), Jormungandr::isAlive).stream()
                .min(Comparator.comparingDouble(w -> w.distanceToSqr(player))).orElse(null);
        int index = worm != null ? worm.belly() : BellyState.get(context.getSource().getServer()).size() - 1;
        if (index < 0)
        {
            context.getSource().sendFailure(Component.literal("No worm has a belly yet"));
            return 0;
        }
        Bellies.enter(player, index);
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context)
    {
        var player = context.getSource().getPlayer();
        if (player == null)
            return 0;
        int index = Bellies.at(player.level(), player.getX(), player.getZ());
        if (index < 0)
        {
            context.getSource().sendFailure(Component.literal("Not in a belly"));
            return 0;
        }
        Bellies.leave(player, index);
        return 1;
    }

    private static int forgetWait(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        var position = context.getSource().getPosition();
        var breach = Breaches.nearest(level, position.x, position.z);
        if (breach == null)
        {
            context.getSource().sendFailure(Component.literal("No breach is open"));
            return 0;
        }
        BellyState.get(context.getSource().getServer()).forgetWait(breach.instance());
        context.getSource().sendSuccess(() -> Component.literal("The breach's next worm may come at once"), false);
        return 1;
    }

    private static int slayHeart(CommandContext<CommandSourceStack> context)
    {
        var player = context.getSource().getPlayer();
        var server = context.getSource().getServer();
        ServerLevel level = VoidDungeons.level(server);
        int index = player == null ? -1 : Bellies.at(player.level(), player.getX(), player.getZ());
        if (index < 0 || level == null)
        {
            context.getSource().sendFailure(Component.literal("Not in a belly"));
            return 0;
        }
        var at = Bellies.heart(index);
        var heart = level.getEntitiesOfClass(JormungandrHeart.class, new AABB(at, at).inflate(8), JormungandrHeart::isAlive).stream().findFirst().orElse(null);
        if (heart == null)
        {
            context.getSource().sendFailure(Component.literal("Its heart no longer beats"));
            return 0;
        }
        heart.hurtServer(level, level.damageSources().playerAttack(player), Float.MAX_VALUE);
        context.getSource().sendSuccess(() -> Component.literal("Broke the worm's heart"), true);
        return 1;
    }
}
