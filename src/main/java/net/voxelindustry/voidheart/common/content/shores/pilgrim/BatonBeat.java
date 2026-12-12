package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The beat the Precentor's Baton keeps for its carrier, and what it makes of their blows. A blow while no beat runs starts one there, its tempo the
 * carrier's weapon's swing with a little room; then a beat falls every {@link Keep#period} ticks. A blow within {@link #EARLY} ticks before a beat or
 * {@link #LATE} after it, the first on that beat, is on the beat and lengthens the chain, up to {@link #LONGEST}; any other blow breaks it, and the beat
 * keeps going. Each step of the chain past the first strikes {@link #STEP} harder. The beat lapses {@link #LAPSE} beats after the last blow. Every time is
 * a tick count; nothing here knows the game.
 */
public final class BatonBeat
{
    /** How early before a beat and how late after it a blow still falls on it, late the wider for the time a blow takes to reach the server. */
    public static final int   EARLY   = 2;
    public static final int   LATE    = 4;
    /** The room left over the weapon's swing, so a blow on every beat strikes at full strength, and the beat's quickest and slowest. */
    public static final int   ROOM    = 3;
    public static final int   QUICKEST = 10;
    public static final int   SLOWEST  = 40;
    /** How many beats with no blow end the beat. */
    public static final int   LAPSE   = 3;
    /** The longest chain, and how much harder each step past the first strikes. */
    public static final int   LONGEST = 5;
    public static final float STEP    = 0.15F;

    private BatonBeat()
    {
    }

    /** A beat being kept: when it started, ticks between beats, the chain the last blow left, when that blow fell, and the last beat a blow fell on. */
    public record Keep(long start, int period, int chain, long blowAt, long beatStruck)
    {
        /** Which beat a time falls on, counting the one it started on as 0, or -1 for a time between beats. */
        public long beatAt(long time)
        {
            long since = time - start;
            long beat = Math.floorDiv(since + EARLY, period);
            return since - beat * period <= LATE ? beat : -1;
        }

        /** Whether the beat still runs at a time. */
        public boolean runs(long time)
        {
            return time - blowAt <= (long) LAPSE * period;
        }

        /** When the next beat after a time falls. */
        public long nextBeat(long time)
        {
            return start + (Math.floorDiv(time - start, period) + 1) * period;
        }
    }

    /** The tempo a weapon's swing sets, its swing in ticks. */
    public static int period(float swing)
    {
        return Mth.clamp(Math.round(swing) + ROOM, QUICKEST, SLOWEST);
    }

    /**
     * What a blow at a time makes of the beat kept so far, or of none; a new beat takes the given tempo. A second blow in the same tick, as a sweep's, is
     * the same blow and changes nothing.
     */
    public static Keep strike(@Nullable Keep keep, long now, int period)
    {
        if (keep == null || !keep.runs(now))
            return new Keep(now, period, 1, now, 0);
        if (now == keep.blowAt())
            return keep;
        long beat = keep.beatAt(now);
        if (beat > keep.beatStruck())
            return new Keep(keep.start(), keep.period(), Math.min(LONGEST, keep.chain() + 1), now, beat);
        return new Keep(keep.start(), keep.period(), 0, now, keep.beatStruck());
    }

    /** How much harder a blow strikes for the chain it leaves: not at all for the first of a chain, or one off the beat. */
    public static float multiplier(int chain)
    {
        return 1 + STEP * Math.max(0, chain - 1);
    }
}
