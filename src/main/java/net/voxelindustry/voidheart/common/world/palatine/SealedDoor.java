package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;

import org.jspecify.annotations.Nullable;

/**
 * A sealed door: two leaves of living metal 96 high in a gallery's wall, light leaking round them and down the seam between, never opened, and at the
 * foot of one leaf a wicket door of 3, the measure of whoever stands before it. Now and then a gallery four storeys high holds one in a long wall, on the
 * stretch nearest its middle where the wall is whole, and opens no loggia.
 * <p>
 * Its parts lie in the wall's four layers from the gallery out: the jambs and lintel in the face, the leaves one behind them, the wicket's own leaf
 * one further, and the outer layer kept whole.
 *
 * @param axis   the axis the gallery and its wall run along, {@link PalatineVolumes#X} or {@link PalatineVolumes#Z}
 * @param side   which of the gallery's walls: 0 and 1 its low and high x, 2 and 3 its low and high z
 * @param face   across the gallery, the wall's layer facing into it
 * @param into   which way is into the wall from its face, across the gallery
 * @param middle along the gallery, the door's axis lying between this block and the one before
 */
public record SealedDoor(Volume gallery, int axis, int side, int face, int into, int middle, int floor)
{
    /** The leaves' height, and how many storeys a gallery needs to hold one under its vault. */
    public static final int HEIGHT = 96;
    public static final int STOREYS = 4;
    /** How far the door's bays reach along the gallery either side of its axis. */
    public static final int HALF_SPAN = 32;
    /** Half the leaves' width together, from the axis; the jambs, frames and pilasters stand outside them. */
    public static final int HALF_LEAVES = 24;
    /** The wicket in the low leaf: how far its near side stands from the axis, and its size. */
    public static final int WICKET_FROM_AXIS = 5;
    public static final int WICKET_WIDE = 2;
    public static final int WICKET_HIGH = 3;

    /** Rings of regions searched round a point for the nearest door; doors stand about one in twelve cells, so the first ring nearly always holds one. */
    private static final int SEARCH_RINGS = 3;

    /**
     * The sealed door nearest a point, its wicket's foot measured, among those in the ring of regions round it where one is first found and the ring
     * past it; null if none stands within {@link #SEARCH_RINGS} rings.
     */
    public static @Nullable SealedDoor nearest(long key, int x, int y, int z)
    {
        int rx = PalatineReach.regionOf(x);
        int rz = PalatineReach.regionOf(z);
        SealedDoor nearest = null;
        double best = Double.MAX_VALUE;
        int lastRing = SEARCH_RINGS;
        for (int ring = 0; ring <= lastRing; ring++)
        {
            for (int j = -ring; j <= ring; j++)
            {
                for (int i = -ring; i <= ring; i++)
                {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring)
                        continue;
                    for (var door : PalatineReach.of(key, rx + i, rz + j).doors())
                    {
                        int u = door.wicketU();
                        double distance = sq(door.x(u, door.face()) - x) + sq(door.floor() - y) + sq(door.z(u, door.face()) - z);
                        if (distance < best)
                        {
                            best = distance;
                            nearest = door;
                        }
                    }
                }
            }
            if (nearest != null)
                lastRing = Math.min(lastRing, ring + 1);
        }
        return nearest;
    }

    private static double sq(double value)
    {
        return value * value;
    }

    /** Whether a bay starting here along the gallery is one of the door's, on its wall. */
    public boolean holdsBay(int b0, int wallSide)
    {
        return wallSide == side && b0 >= middle - HALF_SPAN && b0 < middle + HALF_SPAN;
    }

    /** The layer the leaves stand in, one behind the face. */
    public int leaves()
    {
        return face + into;
    }

    /** Along the gallery, the wicket's lowest block. */
    public int wicketU()
    {
        return middle - WICKET_FROM_AXIS - WICKET_WIDE;
    }

    /** World x and z of a point along and across the gallery. */
    public int x(int u, int v)
    {
        return axis == PalatineVolumes.X ? u : v;
    }

    public int z(int u, int v)
    {
        return axis == PalatineVolumes.X ? v : u;
    }

    /** The same door in another plan's copy of its gallery. */
    SealedDoor in(Volume copy)
    {
        return new SealedDoor(copy, axis, side, face, into, middle, floor);
    }

    /** Whether the door's stretch of wall, reached out this much further, meets the columns given. */
    public boolean meets(int minX, int minZ, int maxX, int maxZ, int reach)
    {
        int u0 = middle - HALF_SPAN - 8 - reach;
        int u1 = middle + HALF_SPAN + 8 + reach;
        int c0 = Math.min(face, face + into * (PalatineVolumes.WALL - 1)) - reach;
        int c1 = Math.max(face, face + into * (PalatineVolumes.WALL - 1)) + reach;
        return x(u0, c0) <= maxX && x(u1, c1) >= minX && z(u0, c0) <= maxZ && z(u1, c1) >= minZ;
    }
}
