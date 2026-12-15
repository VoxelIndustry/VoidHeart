package net.voxelindustry.voidheart.common.invasion.keep;

import java.util.SplittableRandom;

/**
 * How one piece of a keep's fortress surfaces, tick by tick from when it starts: its outline cracks, then it rises as one body a block at a time,
 * stuttering now and then and leaning a little before it rights itself, lands with a jolt, its dust settles and its lamps light one by one. A piece
 * that sinks, as a pit does, only cracks and opens. Server and clients work it out alike from the seed. Pure.
 */
public final class PieceRise
{
    public static final int   CRACK           = 40;
    public static final int   TICKS_PER_BLOCK = 10;
    static final int          STUTTER_MIN     = 2;
    static final int          STUTTER_MAX     = 4;
    static final double       STUTTER_CHANCE  = 0.3;
    static final float        TILT_MIN        = 1;
    static final float        TILT_MAX        = 2;
    /** The share of the rise over which it leans, then the rest over which it rights itself. */
    static final float        TILT_RISE       = 0.25F;
    public static final int   JOLT            = 4;
    /** How far it overshoots, in blocks, before dropping into place. */
    static final float        JOLT_LIFT       = 0.08F;
    public static final int   SETTLE          = 40;
    public static final int   LAMP_GAP        = 6;
    /** For how many blocks of its rise soil slides off its top. */
    public static final int   CLODS_BLOCKS    = 2;

    public enum Phase
    {
        CRACKING,
        RISING,
        SETTLING,
        LIGHTING,
        DONE
    }

    private final int     rise;
    private final int     lamps;
    private final boolean sinks;
    /** When each block of the rise starts, the last entry when the whole has risen. */
    private final int[]   starts;
    private final float   tilt;
    private final float   tiltYaw;

    public PieceRise(long seed, KeepPiece piece)
    {
        this(seed ^ piece.index() * 0x9E3779B97F4A7C15L, piece.rise(), piece.lamps().length, piece.sinks());
    }

    PieceRise(long seed, int rise, int lamps, boolean sinks)
    {
        this.rise = sinks ? 0 : Math.max(1, rise);
        this.lamps = lamps;
        this.sinks = sinks;
        var random = new SplittableRandom(seed);
        starts = new int[this.rise + 1];
        int at = CRACK;
        for (int block = 0; block < this.rise; block++)
        {
            starts[block] = at;
            at += TICKS_PER_BLOCK;
            if (block < this.rise - 1 && random.nextDouble() < STUTTER_CHANCE)
                at += random.nextInt(STUTTER_MIN, STUTTER_MAX + 1);
        }
        starts[this.rise] = at;
        tilt = (float) random.nextDouble(TILT_MIN, TILT_MAX);
        tiltYaw = (float) random.nextDouble(360);
    }

    public int rise()
    {
        return rise;
    }

    public boolean sinks()
    {
        return sinks;
    }

    /** When the whole has risen, before its jolt. */
    public int risenAt()
    {
        return starts[rise];
    }

    /** When its real blocks are set. */
    public int landsAt()
    {
        return sinks ? CRACK : risenAt() + JOLT;
    }

    public int settledAt()
    {
        return landsAt() + SETTLE;
    }

    /** When its lamp of that index, counted in the order they light, lights. */
    public int lampLitAt(int lamp)
    {
        return settledAt() + lamp * LAMP_GAP;
    }

    public int endsAt()
    {
        return settledAt() + lamps * LAMP_GAP;
    }

    public Phase phase(float ticks)
    {
        if (ticks < CRACK)
            return Phase.CRACKING;
        if (ticks < landsAt())
            return Phase.RISING;
        if (ticks < settledAt())
            return Phase.SETTLING;
        return ticks < endsAt() ? Phase.LIGHTING : Phase.DONE;
    }

    /** How far through its cracking it is, 0 to 1. */
    public float cracked(float ticks)
    {
        return Math.clamp(ticks / CRACK, 0, 1);
    }

    /** How many blocks under where it stands it is drawn, negative while it overshoots in its jolt. */
    public float below(float ticks)
    {
        if (sinks)
            return 0;
        if (ticks <= CRACK)
            return rise;
        if (ticks >= risenAt())
        {
            float jolt = (ticks - risenAt()) / JOLT;
            return jolt >= 1 ? 0 : -JOLT_LIFT * (float) Math.sin(Math.PI * jolt);
        }
        int block = blockAt(ticks);
        float moved = Math.min(1, (ticks - starts[block]) / TICKS_PER_BLOCK);
        return rise - block - moved;
    }

    /** Whether it is held still for a moment in its rise. */
    public boolean stuttering(float ticks)
    {
        if (sinks || ticks <= CRACK || ticks >= risenAt())
            return false;
        int block = blockAt(ticks);
        return ticks - starts[block] >= TICKS_PER_BLOCK;
    }

    /** How far it leans, in degrees, about the axis {@link #tiltYaw()} turns to. */
    public float tilt(float ticks)
    {
        if (sinks || ticks <= CRACK || ticks >= risenAt())
            return 0;
        float through = (ticks - CRACK) / (risenAt() - CRACK);
        float lean = through < TILT_RISE ? through / TILT_RISE : 1 - (through - TILT_RISE) / (1 - TILT_RISE);
        return tilt * Math.clamp(lean, 0, 1);
    }

    public float tiltYaw()
    {
        return tiltYaw;
    }

    /** Whether soil still slides off its top, through the first blocks of its rise. */
    public boolean shedding(float ticks)
    {
        return !sinks && ticks > CRACK && ticks < risenAt() && below(ticks) > rise - CLODS_BLOCKS;
    }

    private int blockAt(float ticks)
    {
        int low = 0;
        int high = rise - 1;
        while (low < high)
        {
            int middle = low + high + 1 >>> 1;
            if (starts[middle] <= ticks)
                low = middle;
            else
                high = middle - 1;
        }
        return low;
    }
}
