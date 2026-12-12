package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where the natives of the coast stand when the strand generates: Gleaners on the ring of fallen pieces round each wreck, one at a wreck inland and two at
 * one in the tide zone, each facing the wreck it picks over. They are placed once and never come back. Pure, so it can be tested without a world.
 */
public final class ShoresNatives
{
    /** How many Gleaners pick over a wreck inland, and one in the tide zone, and how far apart two stand. */
    static final int GLEANERS      = 1;
    static final int TIDE_GLEANERS = 2;
    static final int APART         = 4;
    /** The air a native needs over where it stands. */
    static final int HEADROOM = 3;

    private static final long SALT = 0x61EA_4E25L;

    public enum Kind
    {
        /** A scavenger of the wrecks, neutral until someone loots near it. */
        GLEANER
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
