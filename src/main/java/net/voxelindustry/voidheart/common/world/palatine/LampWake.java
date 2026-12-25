package net.voxelindustry.voidheart.common.world.palatine;

import org.jspecify.annotations.Nullable;

/**
 * A lampadarium's dark lamps know a warp shard as the halls' sockets do ({@link SocketWake}): round whoever carries one they kindle in a ripple running
 * out from them, further than the sockets, so a hall of dark lamps comes out in stars round its bearer, and dim slowly once it is carried away.
 */
public final class LampWake
{
    /** Blocks from the bearer's eyes within which a lamp kindles: across a hall, as few hang close to anyone in a sparse one. */
    public static final double REACH = 96;
    /** Blocks a second the first kindling runs out from the bearer. */
    public static final double RIPPLE = 24;
    /** How bright a lamp at the edge of reach kindles, and within how many blocks one kindles wholly. */
    public static final double FARTHEST = 0.45;
    public static final double NEAR = 24;
    /** A lamp's body is a cube this wide. */
    public static final int BODY = 3;
    /** One block in this many is looked at. */
    public static final int SAMPLE = 7;

    /** What stands in the halls, as far as finding a lamp goes. */
    public interface Looks
    {
        boolean glass(int x, int y, int z);

        boolean steel(int x, int y, int z);
    }

    private LampWake()
    {
    }

    /**
     * The middle block of the dark lamp a block of glass belongs to, {x, y, z}, or null if it belongs to none: a cube of glass 3 wide between its cap of
     * steel and its finial, which no pane, slit or case of the halls has.
     */
    public static int @Nullable [] lampOf(Looks looks, int x, int y, int z)
    {
        for (int cy = y - 1; cy <= y + 1; cy++)
        {
            for (int cx = x - 1; cx <= x + 1; cx++)
            {
                for (int cz = z - 1; cz <= z + 1; cz++)
                {
                    if (looks.steel(cx, cy - 2, cz) && looks.steel(cx + 1, cy + 2, cz + 1) && looks.steel(cx - 1, cy + 2, cz - 1) && body(looks, cx, cy, cz))
                        return new int[] { cx, cy, cz };
                }
            }
        }
        return null;
    }

    /**
     * Whether a block is one of those a dark lamp is looked for at: one in seven, on a lattice that takes exactly one of any block and the six round it,
     * so of a lamp's middle and the middles of its faces, which always stand whole.
     */
    public static boolean sampled(int x, int y, int z)
    {
        return firstSampled(x, y, z) == 0;
    }

    /** How far on from a block along x the first sampled one lies, 0 to 6. */
    public static int firstSampled(int x, int y, int z)
    {
        return Math.floorMod(-(x + 2 * y + 3 * z), SAMPLE);
    }

    /** The middle block of the dark lamp a sampled block of glass is the middle of or a face's middle, so that each lamp is found at one sample alone; else null. */
    public static int @Nullable [] lampAt(Looks looks, int x, int y, int z)
    {
        int[] lamp = lampOf(looks, x, y, z);
        return lamp != null && Math.abs(lamp[0] - x) + Math.abs(lamp[1] - y) + Math.abs(lamp[2] - z) <= 1 ? lamp : null;
    }

    /** Whether the middle of a body and of each of its faces are glass: a corner or an edge may be lost to the dressing of what hangs beside it. */
    private static boolean body(Looks looks, int cx, int cy, int cz)
    {
        return looks.glass(cx, cy, cz) && looks.glass(cx - 1, cy, cz) && looks.glass(cx + 1, cy, cz) && looks.glass(cx, cy - 1, cz) && looks.glass(cx, cy + 1, cz)
                && looks.glass(cx, cy, cz - 1) && looks.glass(cx, cy, cz + 1);
    }

    /** Whether the first kindling has run out this far, so many seconds after the shard was first borne. */
    public static boolean reached(double bearingSeconds, double distance)
    {
        return distance <= REACH && bearingSeconds >= distance / RIPPLE;
    }

    /** How bright a lamp kindles this far from the bearer, the nearest wholly, none past reach. */
    public static double brightness(double distance)
    {
        return SocketWake.brightness(distance, REACH, NEAR, FARTHEST);
    }
}
