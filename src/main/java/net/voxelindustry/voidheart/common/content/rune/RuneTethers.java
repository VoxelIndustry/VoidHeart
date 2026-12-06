package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * The tethers Offering Beams bind: each feeds its target's health, pulse by pulse, from its giver's experience, the skulls near them first, until it runs its
 * course or breaks on distance, a wall between, or a giver with nothing left to give. A rune laid in the world gives from where it lies, already paid.
 */
public final class RuneTethers
{
    private static final List<Tether> TETHERS = new ArrayList<>();
    /** Ticks between the line's redraws, so the tether reads as held between pulses. */
    private static final int DRAW_TICKS = 5;

    private record Tether(ServerLevel level, RuneAct act, @Nullable UUID giver, Vec3 anchor, LivingEntity target, long bound, int lasts, double reach)
    {
    }

    private RuneTethers()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TETHERS.clear());
    }

    /**
     * Binds a tether from whoever gave the beam, or from the point a laid rune gave it from, to its target. A target already tethered by the same giver is
     * bound afresh rather than twice.
     */
    public static void bind(RuneAct act, LivingEntity target, Vec3 from, double reach)
    {
        var giver = act.caster() instanceof ServerPlayer player ? player.getUUID() : null;
        TETHERS.removeIf(tether -> tether.target() == target && java.util.Objects.equals(tether.giver(), giver));
        TETHERS.add(new Tether(act.level(), act, giver, from, target, act.level().getGameTime(), act.tempering().ticks(RuneBalance.TETHER_TICKS), reach));
    }

    /** Whether this creature is held by a tether now. */
    public static boolean holds(LivingEntity target)
    {
        return TETHERS.stream().anyMatch(tether -> tether.target() == target);
    }

    private static void tick()
    {
        for (Iterator<Tether> iterator = TETHERS.iterator(); iterator.hasNext(); )
        {
            var tether = iterator.next();
            var level = tether.level();
            // A giver gone is let go of even in a frozen world, so the tether never takes up again with them once they come back
            var giver = tether.giver() == null ? null : level.getServer().getPlayerList().getPlayer(tether.giver());
            if (tether.giver() != null && (giver == null || !giver.isAlive() || giver.level() != level))
            {
                iterator.remove();
                continue;
            }
            // A frozen world's clock stands still, so the same pulse would be paid for and given every tick
            if (!level.tickRateManager().runsNormally())
                continue;
            int age = (int) (level.getGameTime() - tether.bound());
            var from = giver != null ? giver.getEyePosition() : tether.anchor();
            var target = tether.target();
            var to = target.getBoundingBox().getCenter();
            boolean alive = target.isAlive() && !target.isRemoved() && target.level() == level;
            boolean seen = alive && level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, giver != null ? giver : target))
                    .getType() == HitResult.Type.MISS;
            int points = RunePayment.experience(RuneBalance.TETHER_PULSE_COST);
            boolean free = giver == null || giver.hasInfiniteMaterials();
            // Only a pulse is paid for, so the skulls about the giver are counted only on a pulse's tick
            boolean canPay = free || age % RuneBalance.TETHER_PULSE_TICKS != 0 || RunePayment.experienceGivable(giver) >= points;
            var state = TetherRule.at(age, tether.lasts(), from.distanceTo(to), tether.reach(), alive, seen, canPay);
            if (state == TetherRule.State.ENDS)
            {
                iterator.remove();
                continue;
            }
            if (state == TetherRule.State.PULSES)
            {
                if (!free)
                    RunePayment.giveUp(giver, points);
                tether.act().heal(target, RuneBalance.TETHER_HEAL);
            }
            if (age % DRAW_TICKS == 0)
                RuneCasting.drawLine(level, Glyph.OFFERING, from.add(0, -0.2, 0), to);
        }
    }
}
