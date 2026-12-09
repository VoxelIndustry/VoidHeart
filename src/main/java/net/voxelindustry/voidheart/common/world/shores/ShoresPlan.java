package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The coast's order for one world: which pilgrim holds each dominion, the seed shuffling the six around their Precentor in the middle and the sealed one at
 * the east end, and whether a ridge or a ravine parts each dominion from the one west of it. Pure.
 */
public final class ShoresPlan
{
    public static final int DOMINIONS          = ShoresLanding.DOMINIONS;
    /** The Precentor's dominion, in the middle of the seven that can be reached by opening. */
    public static final int PRECENTOR_DOMINION = 3;

    private static final Map<Long, ShoresPlan> CACHE = new ConcurrentHashMap<>();
    private static final int CACHE_LIMIT = 8;
    private static final long ORDER_SALT = 0x5A0E5L;
    private static final long CITADEL_SALT = 0xC17A_DE1L;
    /** How far a citadel may stand from its dominion's middle, so no two line up along the coast. */
    static final int CITADEL_SHIFT = 40;

    /** What parts two dominions: both can be crossed on foot. */
    public enum Border
    {
        RIDGE,
        RAVINE
    }

    private final long seed;
    private final ShoresPilgrim[] byDominion = new ShoresPilgrim[DOMINIONS];
    private final Border[] borders = new Border[DOMINIONS];
    private final int[] citadelX = new int[DOMINIONS];
    private final ShoresCitadel[] citadels = new ShoresCitadel[DOMINIONS];

    private ShoresPlan(long seed)
    {
        this.seed = seed;
        var random = new SplittableRandom(seed ^ ORDER_SALT);
        var six = new ArrayList<>(ShoresPilgrim.SIX);
        for (int index = six.size() - 1; index > 0; index--)
        {
            int other = random.nextInt(index + 1);
            var held = six.get(index);
            six.set(index, six.get(other));
            six.set(other, held);
        }
        int next = 0;
        for (int dominion = 0; dominion < DOMINIONS; dominion++)
        {
            if (dominion == PRECENTOR_DOMINION)
                byDominion[dominion] = ShoresPilgrim.PRECENTOR;
            else if (dominion == ShoresLanding.SEALED)
                byDominion[dominion] = ShoresPilgrim.SEALED;
            else
                byDominion[dominion] = six.get(next++);
        }
        // Ridges and ravines take turns from a seeded start, so no two neighbouring borders look alike
        boolean ridge = random.nextBoolean();
        for (int dominion = 1; dominion < DOMINIONS; dominion++)
        {
            borders[dominion] = ridge ? Border.RIDGE : Border.RAVINE;
            ridge = !ridge;
        }
        var shift = new SplittableRandom(seed ^ CITADEL_SALT);
        for (int dominion = 0; dominion < DOMINIONS; dominion++)
            citadelX[dominion] = VoidShores.dominionWest(dominion) + VoidShores.DOMINION_WIDTH / 2 + shift.nextInt(-CITADEL_SHIFT, CITADEL_SHIFT + 1);
    }

    public static ShoresPlan of(long seed)
    {
        var plan = CACHE.get(seed);
        if (plan != null)
            return plan;
        if (CACHE.size() >= CACHE_LIMIT)
            CACHE.clear();
        return CACHE.computeIfAbsent(seed, ShoresPlan::new);
    }

    public long seed()
    {
        return seed;
    }

    public ShoresPilgrim pilgrim(int dominion)
    {
        return byDominion[dominion];
    }

    public int dominionOf(ShoresPilgrim pilgrim)
    {
        for (int dominion = 0; dominion < DOMINIONS; dominion++)
        {
            if (byDominion[dominion] == pilgrim)
                return dominion;
        }
        throw new IllegalArgumentException(pilgrim.name());
    }

    /**
     * What parts a dominion from the one west of it, for dominions 1 to 7.
     */
    public Border borderWest(int dominion)
    {
        return borders[dominion];
    }

    /** The line a dominion's processional way and citadel stand on, running inland. */
    public int citadelX(int dominion)
    {
        return citadelX[dominion];
    }

    /** A dominion's processional way and citadel, laid out on first use. */
    public ShoresCitadel citadel(int dominion)
    {
        var citadel = citadels[dominion];
        if (citadel == null)
        {
            synchronized (citadels)
            {
                citadel = citadels[dominion];
                if (citadel == null)
                {
                    citadel = new ShoresCitadel(this, dominion);
                    citadels[dominion] = citadel;
                }
            }
        }
        return citadel;
    }
}
