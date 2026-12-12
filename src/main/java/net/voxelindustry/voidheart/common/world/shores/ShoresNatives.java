package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where the natives of the coast stand when the strand generates: Gleaners on the ring of fallen pieces round each wreck, one at a wreck inland and two at
 * one in the tide zone, each facing the wreck it picks over, and in about one wreck in three a Wreckbound inside it, on the sand drifted over its floor
 * near its chest. They are placed once and never come back. Pure, so it can be tested without a world.
 */
public final class ShoresNatives
{
    /** How many Gleaners pick over a wreck inland, and one in the tide zone, and how far apart two stand. */
    static final int GLEANERS      = 1;
    static final int TIDE_GLEANERS = 2;
    static final int APART         = 4;
    /** The air a native needs over where it stands. */
    static final int HEADROOM = 3;
    /** One wreck in how many keeps a Wreckbound, and how near its chest it stands at least. */
    static final int BOUND_ONE_IN  = 3;
    static final int BOUND_OFF_CHEST = 2;

    private static final long SALT       = 0x61EA_4E25L;
    private static final long BOUND_SALT = 0x3B0D_5EA1L;

    public enum Kind
    {
        /** A scavenger of the wrecks, neutral until someone loots near it. */
        GLEANER,
        /** The last of a wreck's world, bound inside it, hostile to everyone. */
        WRECKBOUND
    }

    /**
     * One native where it stands, in world coordinates, feet on the land, and the wreck it keeps to by its place in its dominion's
     * {@link ShoresWrecks#wrecks()}.
     */
    public record Stand(int x, int y, int z, float yaw, Kind kind, int wreck)
    {
        public boolean inChunk(int chunkX, int chunkZ)
        {
            return x >> 4 == chunkX && z >> 4 == chunkZ;
        }
    }

    private final List<Stand> stands = new ArrayList<>();

    ShoresNatives(ShoresPlan plan, int dominion)
    {
        var random = new SplittableRandom(plan.seed() ^ SALT ^ dominion * 0x9E37_79B9L);
        var wrecks = plan.wrecks(dominion).wrecks();
        for (int number = 0; number < wrecks.size(); number++)
        {
            var wreck = wrecks.get(number);
            var spots = ring(wreck);
            Collections.shuffle(spots, new java.util.Random(random.nextLong()));
            int count = wreck.tide() ? TIDE_GLEANERS : GLEANERS;
            var taken = new ArrayList<int[]>();
            for (int[] spot : spots)
            {
                if (taken.size() == count)
                    break;
                if (taken.stream().anyMatch(other -> Math.max(Math.abs(other[0] - spot[0]), Math.abs(other[2] - spot[2])) < APART))
                    continue;
                taken.add(spot);
                stands.add(new Stand(spot[0], spot[1], spot[2], facing(wreck, spot[0], spot[2]), Kind.GLEANER, number));
            }
        }
        // Drawn apart from the Gleaners, so adding them moved none
        var bound = new SplittableRandom(plan.seed() ^ BOUND_SALT ^ dominion * 0x9E37_79B9L);
        for (int number = 0; number < wrecks.size(); number++)
        {
            var wreck = wrecks.get(number);
            if (bound.nextInt(BOUND_ONE_IN) != 0)
                continue;
            int[] spot = boundSpot(wreck);
            if (spot != null)
                stands.add(new Stand(spot[0], spot[1], spot[2], facing(wreck, spot[0], spot[2]), Kind.WRECKBOUND, number));
        }
    }

    /**
     * Where a wreck's Wreckbound stands: on the sand inside its footprint with headroom over it and its sides, at least {@link #BOUND_OFF_CHEST} from its
     * first chest and otherwise as near it as it can, or null if the wreck holds no such place.
     */
    static int[] boundSpot(ShoresWreck wreck)
    {
        if (wreck.chests().isEmpty())
            return null;
        int[] chest = wreck.chests().getFirst();
        int[] best = null;
        int bestAway = Integer.MAX_VALUE;
        int[] footprint = wreck.footprint();
        for (int z = footprint[1]; z <= footprint[3]; z++)
        {
            for (int x = footprint[0]; x <= footprint[2]; x++)
            {
                int land = wreck.land(x, z);
                if (land == ShoresTerrain.NONE || !clear(wreck, x, land + 1, z))
                    continue;
                boolean sides = true;
                for (int[] side : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                {
                    int sideLand = wreck.land(x + side[0], z + side[1]);
                    sides &= sideLand != ShoresTerrain.NONE && sideLand <= land && clear(wreck, x + side[0], land + 1, z + side[1]);
                }
                if (!sides)
                    continue;
                int away = Math.max(Math.abs(x - chest[0]), Math.abs(z - chest[2]));
                if (away < BOUND_OFF_CHEST || away >= bestAway)
                    continue;
                bestAway = away;
                best = new int[] { x, land + 1, z };
            }
        }
        return best;
    }

    private static boolean clear(ShoresWreck wreck, int x, int from, int z)
    {
        for (int up = 0; up < HEADROOM; up++)
        {
            if (wreck.code(x, from + up, z) != 0)
                return false;
        }
        return true;
    }

    /** Every column of a wreck's ring with bare land under it and nothing of the wreck over it, as the x, feet y and z standing on it. */
    static List<int[]> ring(ShoresWreck wreck)
    {
        var spots = new ArrayList<int[]>();
        for (int z = wreck.minZ(); z <= wreck.maxZ(); z++)
        {
            for (int x = wreck.minX(); x <= wreck.maxX(); x++)
            {
                if (wreck.inFootprint(x, z))
                    continue;
                int land = wreck.land(x, z);
                if (land == ShoresTerrain.NONE || wreck.code(x, land, z) != 0)
                    continue;
                boolean clear = true;
                for (int up = 1; up <= HEADROOM && clear; up++)
                    clear = wreck.code(x, land + up, z) == 0;
                if (clear)
                    spots.add(new int[] { x, land + 1, z });
            }
        }
        return spots;
    }

    /** The yaw that looks from a column to the middle of a wreck; vanilla's yaw 0 looks toward +z. */
    static float facing(ShoresWreck wreck, int x, int z)
    {
        double dx = (wreck.minX() + wreck.maxX()) / 2.0 - x;
        double dz = (wreck.minZ() + wreck.maxZ()) / 2.0 - z;
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    public List<Stand> stands()
    {
        return Collections.unmodifiableList(stands);
    }

    public List<Stand> inChunk(int chunkX, int chunkZ)
    {
        return stands.stream().filter(stand -> stand.inChunk(chunkX, chunkZ)).toList();
    }
}
