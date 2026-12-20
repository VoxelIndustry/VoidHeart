package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * Where a dominion's gulls settle: perches along the strand's wrack, a few blocks over the tide's highest reach where it drifts thickest, and on the rings
 * of the wrecks lying dry inland of the tide, each on open, even land. Its flocks each start on a perch of their own, far apart. Pure, so it is unit
 * tested.
 */
public final class ShoresFlocks
{
    /** How far apart stretches of the strand are looked along for wrack, and how far along each its thickest drift is looked for. */
    static final int        STRETCH     = 40;
    static final int        SEARCH      = 12;
    /** How far over the tide's highest reach a perch lies, so the flood never reaches the birds. */
    public static final int OVER_TIDE   = 3;
    /** How far a perch keeps from its dominion's borders. */
    static final int        EDGE        = 16;
    /** How far round a perch the land must be open, nothing built over it, and how far it may rise and fall there. */
    static final int        CLEAR       = 4;
    static final int        ROUGH       = 1;
    /** How far a wreck's perch keeps from the Gleaners standing on its ring. */
    static final int        OFF_GLEANER = 4;
    /** How many flocks a dominion keeps at most, how far apart they start, and how many birds each has. */
    public static final int FLOCKS      = 5;
    static final int        START_APART = 64;
    public static final int BIRDS_LEAST = 6;
    public static final int BIRDS_MOST  = 14;
    private static final long SALT       = 0x6A11_F10CL;
    private static final long FLOCK_SALT = 0x6A11_B1DL;

    /** A place a flock settles, the block birds stand in on its middle. */
    public record Perch(int x, int y, int z)
    {
    }

    /** A flock as it first settles: how many birds it has, the seed its birds' places and flight are drawn from, and the perch it starts on. */
    public record Flock(int birds, long seed, int perch)
    {
    }

    private final List<Perch> perches = new ArrayList<>();
    private final List<Flock> flocks  = new ArrayList<>();

    ShoresFlocks(ShoresPlan plan, int dominion)
    {
        int west = VoidShores.dominionWest(dominion);
        var structures = plan.structures(dominion);
        // Along the wrack, a perch in each stretch where it drifts thickest
        int inland = ShoresTerrain.TIDE + OVER_TIDE;
        for (int from = west + EDGE; from + STRETCH <= west + VoidShores.DOMINION_WIDTH - EDGE; from += STRETCH)
        {
            int best = Integer.MIN_VALUE;
            float thickest = -1;
            for (int x = from + STRETCH / 2 - SEARCH; x <= from + STRETCH / 2 + SEARCH; x++)
            {
                float drift = ShoresWeeds.wrackDrift(plan.seed(), x, inland);
                if (drift > thickest)
                {
                    thickest = drift;
                    best = x;
                }
            }
            var perch = open(plan, structures, best, -inland, null);
            if (perch != null)
                perches.add(perch);
        }
        // On the ring of each wreck lying dry, away from its Gleaners
        var wrecks = plan.wrecks(dominion);
        var stands = plan.natives(dominion).stands();
        for (int number = 0; number < wrecks.wrecks().size(); number++)
        {
            var wreck = wrecks.wrecks().get(number);
            if (wreck.tide())
                continue;
            int index = number;
            int[] best = null;
            double farthest = OFF_GLEANER;
            for (int[] spot : ShoresNatives.ring(wreck))
            {
                if (-spot[2] < inland || spot[0] < west + EDGE || spot[0] >= west + VoidShores.DOMINION_WIDTH - EDGE)
                    continue;
                double away = stands.stream().filter(stand -> stand.wreck() == index)
                        .mapToDouble(stand -> Math.hypot(stand.x() - spot[0], stand.z() - spot[2])).min().orElse(Double.MAX_VALUE);
                if (away > farthest || best == null && away >= farthest)
                {
                    farthest = away;
                    best = spot;
                }
            }
            if (best != null && open(plan, structures, best[0], best[2], wrecks) != null)
                perches.add(new Perch(best[0], best[1], best[2]));
        }
        perches.sort((one, other) -> one.x() != other.x() ? Integer.compare(one.x(), other.x()) : Integer.compare(one.z(), other.z()));

        // The flocks start on perches far apart, in an order the seed shuffles
        var random = new SplittableRandom(plan.seed() ^ FLOCK_SALT ^ dominion * 0x9E37_79B9L);
        var order = new ArrayList<Integer>();
        for (int index = 0; index < perches.size(); index++)
            order.add(index);
        Collections.shuffle(order, new java.util.Random(random.nextLong()));
        var taken = new ArrayList<Perch>();
        for (int index : order)
        {
            if (flocks.size() == FLOCKS)
                break;
            var perch = perches.get(index);
            if (taken.stream().anyMatch(other -> Math.hypot(other.x() - perch.x(), other.z() - perch.z()) < START_APART))
                continue;
            taken.add(perch);
            flocks.add(new Flock(BIRDS_LEAST + random.nextInt(BIRDS_MOST - BIRDS_LEAST + 1), random.nextLong() ^ SALT, index));
        }
    }

    /**
     * A perch on a column if the land round it is open and even, nothing but the given structure built over it, or null.
     *
     * @param besides a structure the perch may stand beside, a wreck on whose ring it stands, or null
     */
    private static Perch open(ShoresPlan plan, List<ShoresStructure> structures, int x, int z, ShoresStructure besides)
    {
        int middle = ShoresTerrain.surface(plan, x, z);
        if (middle == NONE)
            return null;
        for (int dz = -CLEAR; dz <= CLEAR; dz++)
        {
            for (int dx = -CLEAR; dx <= CLEAR; dx++)
            {
                for (var structure : structures)
                {
                    if (structure != besides && structure.builtSpan(x + dx, z + dz) != null)
                        return null;
                }
                if (besides == null && Math.max(Math.abs(dx), Math.abs(dz)) <= GullFlight.REST)
                {
                    int top = ShoresTerrain.surface(plan, x + dx, z + dz);
                    if (top == NONE || Math.abs(top - middle) > ROUGH)
                        return null;
                }
            }
        }
        return new Perch(x, middle + 1, z);
    }

    /** Every place a flock of this dominion may settle. */
    public List<Perch> perches()
    {
        return perches;
    }

    /** The flocks this dominion keeps, as each first settles. */
    public List<Flock> flocks()
    {
        return flocks;
    }
}
