package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.List;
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
    private final ShoresMuster[] musters = new ShoresMuster[DOMINIONS];
    private final ShoresWrecks[] wrecks = new ShoresWrecks[DOMINIONS];
    private final ShoresArmy[] armies = new ShoresArmy[DOMINIONS];
    private final ShoresNatives[] natives = new ShoresNatives[DOMINIONS];
    private final ShoresMoorings[] moorings = new ShoresMoorings[DOMINIONS];
    private final ShoresDroves[]   droves   = new ShoresDroves[DOMINIONS];
    private final ShoresTombs[]    tombs    = new ShoresTombs[DOMINIONS];
    private final ShoresMarks[]    marks    = new ShoresMarks[DOMINIONS];
    private volatile ShoresCamp camp;
    @SuppressWarnings("unchecked")
    private final List<ShoresStructure>[] levelling = new List[DOMINIONS];
    @SuppressWarnings("unchecked")
    private final List<ShoresStructure>[] structures = new List[DOMINIONS];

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

    /** Forgets every plan, for when what the wrecks are drafted from changes, such as which ateliers the Daedalus has. */
    public static void clear()
    {
        CACHE.clear();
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

    /** A dominion's muster, laid out on first use, or null for the sealed dominion, which has no army. */
    public ShoresMuster muster(int dominion)
    {
        if (dominion == ShoresLanding.SEALED)
            return null;
        var muster = musters[dominion];
        if (muster == null)
        {
            var citadel = citadel(dominion);
            synchronized (musters)
            {
                muster = musters[dominion];
                if (muster == null)
                {
                    muster = new ShoresMuster(this, citadel);
                    musters[dominion] = muster;
                }
            }
        }
        return muster;
    }

    /** The wrecks on a dominion's strand, laid out on first use. */
    public ShoresWrecks wrecks(int dominion)
    {
        var laid = wrecks[dominion];
        if (laid == null)
        {
            muster(dominion);
            citadel(dominion);
            synchronized (wrecks)
            {
                laid = wrecks[dominion];
                if (laid == null)
                {
                    laid = new ShoresWrecks(this, dominion);
                    wrecks[dominion] = laid;
                }
            }
        }
        return laid;
    }

    /** Where a dominion's muster stands its army at generation, worked out on first use, or null for the sealed dominion, which has none. */
    public ShoresArmy army(int dominion)
    {
        var muster = muster(dominion);
        if (muster == null)
            return null;
        var army = armies[dominion];
        if (army == null)
        {
            synchronized (armies)
            {
                army = armies[dominion];
                if (army == null)
                {
                    army = new ShoresArmy(this, muster);
                    armies[dominion] = army;
                }
            }
        }
        return army;
    }

    /** The camp in the sealed dominion, laid out on first use, or null for any other dominion. */
    public ShoresCamp camp(int dominion)
    {
        if (dominion != ShoresLanding.SEALED)
            return null;
        var laid = camp;
        if (laid == null)
        {
            synchronized (this)
            {
                laid = camp;
                if (laid == null)
                {
                    laid = new ShoresCamp(this);
                    camp = laid;
                }
            }
        }
        return laid;
    }

    /** Where the natives of a dominion's strand stand at generation, worked out on first use. */
    public ShoresNatives natives(int dominion)
    {
        var laid = natives[dominion];
        if (laid == null)
        {
            wrecks(dominion);
            synchronized (natives)
            {
                laid = natives[dominion];
                if (laid == null)
                {
                    laid = new ShoresNatives(this, dominion);
                    natives[dominion] = laid;
                }
            }
        }
        return laid;
    }

    /** The moorings along a dominion's strand, laid out on first use, clear of its wrecks. */
    public ShoresMoorings moorings(int dominion)
    {
        var laid = moorings[dominion];
        if (laid == null)
        {
            wrecks(dominion);
            synchronized (moorings)
            {
                laid = moorings[dominion];
                if (laid == null)
                {
                    laid = new ShoresMoorings(this, dominion);
                    moorings[dominion] = laid;
                }
            }
        }
        return laid;
    }

    /** The drove roads from a dominion's moorings to its muster, laid out on first use over the land its muster, way and moorings levelled. */
    public ShoresDroves droves(int dominion)
    {
        var laid = droves[dominion];
        if (laid == null)
        {
            var before = levellingBeforeDroves(dominion);
            wrecks(dominion);
            synchronized (droves)
            {
                laid = droves[dominion];
                if (laid == null)
                {
                    laid = new ShoresDroves(this, dominion, before);
                    droves[dominion] = laid;
                }
            }
        }
        return laid;
    }

    /** The Unraised's tombs in a dominion's escarpment, laid out on first use. */
    public ShoresTombs tombs(int dominion)
    {
        var laid = tombs[dominion];
        if (laid == null)
        {
            synchronized (tombs)
            {
                laid = tombs[dominion];
                if (laid == null)
                {
                    laid = new ShoresTombs(this, dominion);
                    tombs[dominion] = laid;
                }
            }
        }
        return laid;
    }

    /** A pilgrim's marks on its dominion's open land, laid out on first use over the land every other work has levelled. */
    public ShoresMarks marks(int dominion)
    {
        var laid = marks[dominion];
        if (laid == null)
        {
            var before = new ArrayList<>(levellingBeforeDroves(dominion));
            before.add(droves(dominion));
            before.add(tombs(dominion));
            var others = List.<ShoresStructure>of(wrecks(dominion));
            synchronized (marks)
            {
                laid = marks[dominion];
                if (laid == null)
                {
                    laid = new ShoresMarks(this, dominion, before, others);
                    marks[dominion] = laid;
                }
            }
        }
        return laid;
    }

    private List<ShoresStructure> levellingBeforeDroves(int dominion)
    {
        ShoresStructure first = dominion == ShoresLanding.SEALED ? camp(dominion) : muster(dominion);
        return first == null ? List.of(citadel(dominion), moorings(dominion)) : List.of(first, citadel(dominion), moorings(dominion));
    }

    /**
     * What levels a dominion's land, in order: its muster or the sealed dominion's camp, then its way and citadel, then its moorings' towers, then its
     * drove roads, then the rock of its tombs, then its pilgrim's marks.
     */
    public List<ShoresStructure> levelling(int dominion)
    {
        var levels = levelling[dominion];
        if (levels == null)
        {
            var all = new ArrayList<>(levellingBeforeDroves(dominion));
            all.add(droves(dominion));
            all.add(tombs(dominion));
            all.add(marks(dominion));
            levels = List.copyOf(all);
            levelling[dominion] = levels;
        }
        return levels;
    }

    /**
     * What stands on a dominion, in the order it levels the land: its muster or the sealed dominion's camp, then its way and citadel, then its moorings,
     * then its drove roads, then its tombs, then its marks, then the wrecks on its strand, which level nothing.
     */
    public List<ShoresStructure> structures(int dominion)
    {
        var built = structures[dominion];
        if (built == null)
        {
            var all = new ArrayList<>(levelling(dominion));
            all.add(wrecks(dominion));
            built = List.copyOf(all);
            structures[dominion] = built;
        }
        return built;
    }
}
