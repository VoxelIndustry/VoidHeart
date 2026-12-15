package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Runes tempered Still hold before they act: the glyph gathers where it will land, its ring of script drawing in, and only then does the form go. A Bolt
 * flies slower instead, so it never waits here.
 */
public final class RuneWaits
{
    private static final List<Waiting> WAITING = new ArrayList<>();
    /** Ticks between the gathering ring's redraws. */
    private static final int DRAW_TICKS = 3;

    private record Waiting(RuneAct act, RuneCasting.Aim aim, long since, int ticks)
    {
    }

    private RuneWaits()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
    }

    /** Whether a rune cast this way waits before it acts. */
    public static boolean waits(RuneEffects.Cast cast)
    {
        return cast.tempers().contains(Glyph.STILL) && cast.form().delivery() != FormDelivery.BOLT;
    }

    public static void hold(RuneAct act, RuneCasting.Aim aim)
    {
        var level = act.level();
        var at = gathersAt(act, aim);
        WAITING.add(new Waiting(act, aim, level.getGameTime(), RuneBalance.STILL_WAIT_TICKS));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.5F);
    }

    private static net.minecraft.world.phys.Vec3 gathersAt(RuneAct act, RuneCasting.Aim aim)
    {
        // A Burst, Gullet or Ward goes off where it was aimed even if the creature moves on, so the ring stays there with it
        var form = act.cast().form();
        if (aim.target() != null && form.delivery() != FormDelivery.BURST && form.delivery() != FormDelivery.GULLET && form.delivery() != FormDelivery.WARD)
            return aim.target().position();
        return aim.point();
    }

    private static void tick()
    {
        var due = new ArrayList<Waiting>();
        WAITING.removeIf(waiting ->
        {
            int age = (int) (waiting.act().level().getGameTime() - waiting.since());
            if (age >= waiting.ticks())
            {
                due.add(waiting);
                return true;
            }
            if (age % DRAW_TICKS == 0)
            {
                // The ring draws in on where the rune will land
                double radius = RuneBalance.STILL_GATHER_RADIUS * (1 - age / (double) waiting.ticks()) + 0.2;
                RuneCasting.drawRing(waiting.act().level(), waiting.act().element(), gathersAt(waiting.act(), waiting.aim()), radius);
            }
            return false;
        });
        for (var waiting : due)
            RuneCasting.releaseNow(waiting.act(), waiting.aim());
    }
}
