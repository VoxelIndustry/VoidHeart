package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;

import java.util.ArrayList;
import java.util.List;

/**
 * What the tide of nothing leaves as it falls: a few bundles from the taken worlds along its highest reach near someone on the strand, each laid as the
 * falling line passes its spot and taken back as the next tide covers it. Its world is drawn as the Taken's are, and its shape tells it: an overworld's
 * crate, a Daedalus case or a dungeon's bundle in its theme's cloth. Only so many wash up near anyone, and in a dominion, on one tide. Pure, so it is unit
 * tested; {@code FlotsamTides} lays them.
 */
public final class ShoresFlotsam
{
    /** How many wash up near someone on one tide, at least and at most. */
    public static final int LEAST         = 2;
    public static final int MOST          = 5;
    /** How far either way along the coast from someone they wash up. */
    public static final int ALONG         = 40;
    /** How near two may lie along the coast. */
    public static final int APART         = 6;
    /** How far seaward of the tide's highest reach they lie, at least and at most, so the falling line leaves them one after another. */
    public static final int SEAWARD_LEAST = 1;
    public static final int SEAWARD_MOST  = 6;
    /** How many wash up in a dominion on one tide at most, however many stand on its strand. */
    public static final int DOMINION_MOST = 10;
    private static final int  TRIES = 16;
    private static final long SALT  = 0xF1075A3L;

    public enum Kind
    {
        /** An overworld's plank crate, roped shut. */
        CRATE,
        /** A Daedalus case, banded steel. */
        CASE,
        /** A dungeon's bundle, netted in its theme's cloth. */
        BUNDLE
    }

    private ShoresFlotsam()
    {
    }

    /**
     * A bundle the tide leaves.
     *
     * @param x      where along the coast it lies
     * @param inland how far inland of the strand's edge, just seaward of the tide's highest reach
     * @param origin the world it came from
     * @param at     how long into the fall the line passes its spot and leaves it
     */
    public record Washed(int x, int inland, TakenOrigin origin, int at)
    {
        public Kind kind()
        {
            return kindOf(origin);
        }

        /** Its block's z, the coast running along x with the sea to the south. */
        public int z()
        {
            return -inland;
        }
    }

    public static Kind kindOf(TakenOrigin origin)
    {
        return switch (origin)
        {
            case OVERWORLD -> Kind.CRATE;
            case DAEDALUS -> Kind.CASE;
            default -> Kind.BUNDLE;
        };
    }

    /** Which tide of the coast's clock a tide time falls in, from 0 at the start of a low tide. */
    public static long tide(double tideTime)
    {
        return Math.floorDiv((long) Math.floor(tideTime), ShoresTide.CYCLE);
    }

    /**
     * What a falling tide leaves near someone standing at a place along the coast: {@link #LEAST} to {@link #MOST} bundles within {@link #ALONG} of them,
     * no nearer than {@link #APART} to each other or to what already lies, and no more than there is room for.
     *
     * @param tide  which tide is falling, see {@link #tide}
     * @param x     where along the coast they stand
     * @param lying what this tide already left nearby, for others
     * @param room  how many more the dominion may take on this tide
     */
    public static List<Washed> wash(long seed, long tide, int x, List<Washed> lying, int room)
    {
        long bits = DaedalusHash.mix(seed, tide, Math.floorDiv(x, 16), SALT);
        int count = Math.min(room, LEAST + DaedalusHash.pick(bits, MOST - LEAST + 1));
        var washed = new ArrayList<Washed>();
        for (int index = 0; index < count; index++)
        {
            for (int attempt = 0; attempt < TRIES; attempt++)
            {
                long roll = DaedalusHash.mix(bits, index, attempt, SALT + 1);
                int along = x - ALONG + DaedalusHash.pick(roll, ALONG * 2 + 1);
                if (crowded(along, lying) || crowded(along, washed))
                    continue;
                int seaward = SEAWARD_LEAST + DaedalusHash.pick(roll >>> 16, SEAWARD_MOST - SEAWARD_LEAST + 1);
                int inland = ShoresTide.REACH - seaward;
                var origin = TakenOrigin.draw((roll >>> 32 & 0xFFFF) / 65536.0);
                washed.add(new Washed(along, inland, origin, leftAt(inland)));
                break;
            }
        }
        return washed;
    }

    private static boolean crowded(int x, List<Washed> others)
    {
        for (var other : others)
        {
            if (Math.abs(other.x() - x) < APART)
                return true;
        }
        return false;
    }

    /** How long into a fall the tide's line passes a place this far inland, leaving it dry. */
    public static int leftAt(int inland)
    {
        int low = 0;
        int high = ShoresTide.FALL;
        int falls = ShoresTide.start(ShoresTide.Phase.FALLING);
        while (low < high)
        {
            int mid = (low + high) / 2;
            if (ShoresTide.covers(falls + mid, inland))
                low = mid + 1;
            else
                high = mid;
        }
        return low;
    }

    /** The tide time the next rising tide after one covers a place this far inland, taking back what lies there. */
    public static long takenAt(double tideTime, int inland)
    {
        long rises = tide(tideTime) * ShoresTide.CYCLE + ShoresTide.start(ShoresTide.Phase.RISING);
        if (tideTime >= rises)
            rises += ShoresTide.CYCLE;
        int low = 0;
        int high = ShoresTide.RISE;
        while (low < high)
        {
            int mid = (low + high) / 2;
            if (ShoresTide.covers(rises + mid, inland))
                high = mid;
            else
                low = mid + 1;
        }
        return rises + low;
    }
}
