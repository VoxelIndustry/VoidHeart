package net.voxelindustry.voidheart.common.energy.siphon;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What the Daedalus has noticed of one bridge. Every bit of energy its siphons draw adds to the notice, up to a cap. The notice chokes what they draw past
 * the output of a single one, and comes as waves of mobs once a player is near. Only slaying those mobs lowers it: one that climbed out keeps its share of
 * the notice while it stands, and one that went missing climbs out again. Pure, so it is unit tested.
 */
public final class SiphonNotice
{
    private final long perMob;
    private final int  cap;
    private final int  waveSize;
    private final int  interval;

    private long banked;
    private long nextWaveAt = Long.MIN_VALUE;

    /** Mobs of its waves not slain yet. */
    private final Set<UUID>       climbed      = new LinkedHashSet<>();
    /** Since when each of them can't be found while a player is near. */
    private final Map<UUID, Long> missingSince = new HashMap<>();
    private long                  lastNearAt   = Long.MIN_VALUE;

    // What the floor still gives in the tick last drawn in
    private long floorTick = Long.MIN_VALUE;
    private long floorLeft;

    public SiphonNotice()
    {
        this(DeepSiphonBalance.NOTICE_PER_MOB, DeepSiphonBalance.NOTICE_CAP, DeepSiphonBalance.WAVE_SIZE, DeepSiphonBalance.WAVE_INTERVAL);
    }

    public SiphonNotice(long perMob, int cap, int waveSize, int interval)
    {
        this.perMob = perMob;
        this.cap = cap;
        this.waveSize = waveSize;
        this.interval = interval;
    }

    //////////
    // DRAW //
    //////////

    /**
     * The most one siphon may draw now. The first {@link DeepSiphonBalance#OUTPUT} drawn from the bridge in a tick is always given, and what goes past it
     * is cut by the share of the notice's cap already reached. Call {@link #drew} with what was taken.
     */
    public long allowance(long now)
    {
        long floor = floorLeft(now);
        return floor + (long) ((DeepSiphonBalance.OUTPUT - floor) * (1 - choke()));
    }

    /**
     * Counts what a siphon drew this tick against the bridge's floor, and adds it to the notice.
     */
    public void drew(long now, long drawn)
    {
        if (drawn <= 0)
            return;
        floorLeft = Math.max(0, floorLeft(now) - drawn);
        floorTick = now;
        add(drawn);
    }

    private long floorLeft(long now)
    {
        return now == floorTick ? floorLeft : DeepSiphonBalance.OUTPUT;
    }

    /**
     * How much of the cap is noticed, from 0 to 1.
     */
    public double choke()
    {
        return banked / (double) (perMob * cap);
    }

    /**
     * Adds what was drawn. The notice stops growing at the cap.
     */
    public void add(long drawn)
    {
        if (drawn > 0)
            banked = Math.min(banked + drawn, perMob * cap);
    }

    /**
     * Mobs the notice is worth, whole ones only, those that climbed out included.
     */
    public int mobs()
    {
        return (int) (banked / perMob);
    }

    /**
     * How far the notice is toward its next mob, from 0 to 1. Always 0 at the cap.
     */
    public float towardNext()
    {
        if (mobs() >= cap)
            return 0;
        return (banked % perMob) / (float) perMob;
    }

    ///////////
    // WAVES //
    ///////////

    /**
     * Mobs still to climb out.
     */
    public int waiting()
    {
        return Math.max(0, mobs() - climbed.size());
    }

    /**
     * How many mobs come now. The first wave comes as soon as a player is near, the next ones an interval apart while any wait.
     * Call {@link #climbed} with each that actually came.
     */
    public int wave(long now, boolean playerNear)
    {
        if (!playerNear || now < nextWaveAt)
            return 0;
        int count = Math.min(waveSize, waiting());
        if (count > 0)
            nextWaveAt = now + interval;
        return count;
    }

    public void climbed(UUID mob)
    {
        climbed.add(mob);
    }

    /**
     * Lowers the notice by a mob, if it is one of its waves'.
     *
     * @return whether it was
     */
    public boolean slain(UUID mob)
    {
        if (!climbed.remove(mob))
            return false;
        missingSince.remove(mob);
        banked = Math.max(0, banked - perMob);
        return true;
    }

    /**
     * Forgets mobs that can't be found though a player has been near for {@link DeepSiphonBalance#STRAY_TICKS}, so that others climb out in their place
     * and the notice can always be fought down. Every siphon of the bridge asks each tick, and a player near any of them counts.
     *
     * @return whether any was forgotten
     */
    public boolean forgetStrays(long now, boolean playerNear, Predicate<UUID> found)
    {
        // Also when a player is near, since no siphon may have been left to ask while everyone was away
        if (now > lastNearAt + 1)
            missingSince.clear();
        if (!playerNear)
            return false;
        lastNearAt = now;
        return climbed.removeIf(mob ->
        {
            if (found.test(mob))
            {
                missingSince.remove(mob);
                return false;
            }
            if (now - missingSince.computeIfAbsent(mob, _ -> now) < DeepSiphonBalance.STRAY_TICKS)
                return false;
            missingSince.remove(mob);
            return true;
        });
    }

    public Collection<UUID> standing()
    {
        return Collections.unmodifiableSet(climbed);
    }

    public long banked()
    {
        return banked;
    }

    /**
     * Restores the notice from a save or a command, clamped to the cap.
     */
    public void setBanked(long banked)
    {
        this.banked = Math.clamp(banked, 0, perMob * cap);
    }
}
