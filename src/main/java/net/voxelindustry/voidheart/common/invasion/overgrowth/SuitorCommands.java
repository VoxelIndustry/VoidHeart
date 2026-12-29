package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion overgrowth suitor kind|plant|more} has the nearest Monstrance send a Suitor after a kind it lacks, a plant, or one more of a
 * kind that makes Changelings, {@code suitor here} after the creature nearest the caller, and {@code suitor strike} has the nearest Suitor drop its catch
 * and flee as a blow would. {@code pod lay} lays the nearest creature in a pod where it stands, {@code pod hurry} has the nearest pod shut, or a strain
 * walk its sleeper off, at once, and {@code pod part} opens it.
 */
final class SuitorCommands
{
    private static final double REACH = 24;

    private SuitorCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> suitor()
    {
        var suitor = literal("suitor");
        for (var quarry : SuitorRules.Quarry.values())
            suitor.then(literal(quarry.name().toLowerCase(Locale.ROOT)).executes(context -> OvergrowthCommands.monstrance(context, (level, overgrowth) ->
                    told(context, Suitors.send(level, overgrowth, quarry) ? "A Suitor goes out" : "Nothing of the sort for one to go after"))));
        return suitor
                .then(literal("here").executes(context -> OvergrowthCommands.monstrance(context, (level, overgrowth) ->
                {
                    var mob = nearest(context, Mob.class, near -> Sleepwalkers.courted(near) && !Suitors.courtedAlready(overgrowth, near));
                    var way = mob == null ? null : Sleepwalkers.wayTo(level, mob);
                    if (way == null)
                        told(context, mob == null ? "Nothing near that one courts" : "It is shut in");
                    else
                    {
                        overgrowth.out.add(Suitor.after(level, overgrowth, mob, way));
                        told(context, "A Suitor goes out for " + mob.getName().getString());
                    }
                })))
                .then(literal("strike").executes(context -> on(context, Suitor.class, struck -> struck.hurtServer(context.getSource().getLevel(),
                        context.getSource().getLevel().damageSources().generic(), 1))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> pod()
    {
        return literal("pod")
                .then(literal("lay").executes(context -> OvergrowthCommands.monstrance(context, (level, overgrowth) -> lay(context, level, overgrowth))))
                .then(literal("hurry").executes(context -> on(context, SleeperPod.class, SleeperPod::hurry)))
                .then(literal("part").executes(context -> on(context, SleeperPod.class, SleeperPod::part)));
    }

    private static void lay(CommandContext<CommandSourceStack> context, ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var mob = nearest(context, Mob.class, Sleepwalkers::courted);
        if (mob == null)
        {
            told(context, "Nothing near that a Suitor courts");
            return;
        }
        var bed = BlockPos.containing(mob.position().add(0, 0.1, 0));
        Changelings.settle(level, mob);
        SleeperPod.open(level, overgrowth, bed, mob).tuck(mob);
        told(context, "A pod opens under it");
    }

    private static void told(CommandContext<CommandSourceStack> context, String line)
    {
        context.getSource().sendSuccess(() -> Component.literal(line), false);
    }

    private static <T extends Entity> int on(CommandContext<CommandSourceStack> context, Class<T> kind, Consumer<T> does)
    {
        var one = nearest(context, kind, entity -> true);
        if (one == null)
        {
            context.getSource().sendFailure(Component.literal("None near"));
            return 0;
        }
        does.accept(one);
        told(context, "Done");
        return 1;
    }

    private static <T extends Entity> @Nullable T nearest(CommandContext<CommandSourceStack> context, Class<T> kind, Predicate<T> which)
    {
        var at = context.getSource().getPosition();
        List<T> near = context.getSource().getLevel().getEntitiesOfClass(kind, new AABB(at, at).inflate(REACH), which::test);
        return near.stream().min(Comparator.comparingDouble(one -> one.distanceToSqr(at))).orElse(null);
    }
}
