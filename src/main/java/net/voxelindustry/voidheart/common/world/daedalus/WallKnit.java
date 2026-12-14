package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.EnumSet;
import java.util.Set;

/**
 * The maze's answer to whoever tunnels through it. A wall block lost off the district's plan, by any means, knits back from the plan a while later
 * once nobody stands in it; whoever still stands in it is squeezed until they leave. Digging groans through the stone, louder the more of it one
 * does in a short while, and enough of it at once rouses the nearest garrison, whose mobs part the stone toward the digger ({@link WallPassage}).
 * The stone they part knits behind them sooner.
 */
public final class WallKnit
{
    /** How long a wall stays open before it knits, in ticks. */
    public static final int KNIT_TICKS = 400;
    /** How long the stone a roused mob parts stays open behind it. */
    public static final int PARTED_TICKS = 80;
    /** How long a wall someone still stands in waits before it tries again, squeezing them meanwhile. */
    public static final int RETRY_TICKS = 20;
    /** What each squeeze deals. */
    public static final float SQUEEZE = 3;

    /** The materials that knit back: the stone of floors, walls, ceilings, columns and arches, never a step, rail, shelf, prop or anything kept. */
    private static final Set<DaedalusMaterial> KNITS = EnumSet.of(
            DaedalusMaterial.FILL, DaedalusMaterial.FLOOR, DaedalusMaterial.FLOOR_TRIM, DaedalusMaterial.FLOOR_INLAY,
            DaedalusMaterial.WALL, DaedalusMaterial.PANEL, DaedalusMaterial.TRIM, DaedalusMaterial.CEILING, DaedalusMaterial.COLUMN,
            DaedalusMaterial.LAMP, DaedalusMaterial.FACADE, DaedalusMaterial.FACADE_TRIM, DaedalusMaterial.SLAB_TOP,
            DaedalusMaterial.ARCH_NORTH, DaedalusMaterial.ARCH_EAST, DaedalusMaterial.ARCH_SOUTH, DaedalusMaterial.ARCH_WEST,
            DaedalusMaterial.ELDRITCH, DaedalusMaterial.OBSIDIAN, DaedalusMaterial.COPPER);

    private WallKnit()
    {
    }

    public static boolean knits(DaedalusMaterial material)
    {
        return KNITS.contains(material);
    }

    /** Whether a height lies between the floor and ceiling layers, which never break and so never knit. */
    public static boolean withinBounds(int y)
    {
        return y > 0 && y < DistrictPos.TOP_Y;
    }

    /**
     * Whether a block stands where a stairwell's swinging flight comes and goes, whose stone is its own to take up and set down.
     */
    public static boolean swungBy(DaedalusFlights.Flight flight, int x, int y, int z)
    {
        return x >= flight.wellX() && x < flight.wellX() + flight.size() && z >= flight.wellZ() && z < flight.wellZ() + flight.size()
               && y > flight.groundY() && y <= flight.highY() + 1;
    }

    /** What a dig tells the maze: a groan as loud as the strain it has built, and whether it roused a garrison. */
    public record Alarm(float strain, boolean rouse)
    {
    }

    /**
     * One digger's noise against the stone. Each wall lost near them adds to it and the count fades a dig every few seconds; enough digs at once
     * rouse a garrison, and then the stone keeps quiet a while before it can rouse another.
     */
    public static final class DigAlarm
    {
        /** How many digs at once rouse a garrison: more than a torch's niche, fewer than a short tunnel. */
        public static final int ROUSE_AT = 6;
        /** How long one dig takes to fade. */
        public static final int FADE_TICKS = 100;
        /** How long after rousing a garrison the stone waits before it can rouse another. */
        public static final int QUIET_TICKS = 600;

        private float digs;
        private long last = Long.MIN_VALUE;
        private long quietUntil = Long.MIN_VALUE;

        public Alarm dig(long time)
        {
            if (last != Long.MIN_VALUE)
                digs = Math.max(0, digs - (float) (time - last) / FADE_TICKS);
            last = time;
            digs++;
            if (digs >= ROUSE_AT && time >= quietUntil)
            {
                quietUntil = time + QUIET_TICKS;
                digs = 0;
                return new Alarm(1, true);
            }
            return new Alarm(Math.min(1, digs / ROUSE_AT), false);
        }

        public float digs()
        {
            return digs;
        }
    }
}
