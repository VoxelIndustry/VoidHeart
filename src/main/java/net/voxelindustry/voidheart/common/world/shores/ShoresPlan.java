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
    private final ShoresFlocks[]  flocks  = new ShoresFlocks[DOMINIONS];
    private final ShoresMoorings[] moorings = new ShoresMoorings[DOMINIONS];
    private final ShoresDroves[]   droves   = new ShoresDroves[DOMINIONS];
    private final ShoresTombs[]    tombs    = new ShoresTombs[DOMINIONS];
    private final ShoresMarks[]    marks    = new ShoresMarks[DOMINIONS];
    /** What crosses each border, by the dominion east of it: a hold on a ridge's pass, a span over a ravine, or {@link #NOTHING} where it found no room. */
    private final ShoresStructure[] crossings = new ShoresStructure[DOMINIONS];
    private static final ShoresStructure NOTHING = new ShoresStructure()
    {
        @Override
        public int groundTop(int x, int z, int top)
        {
            return top;
        }

        @Override
        public ShoresBuild at(int x, int y, int z, int land)
        {
            return ShoresBuild.EMPTY;
        }

        @Override
        public int[] builtSpan(int x, int z)
        {
            return null;
        }

        @Override
        public boolean sealed(int x, int z)
        {
            return false;
        }
    };
    private volatile ShoresCamp camp;
    private volatile ShoresTransport transport;
    /** The snapped towers on the last islets off the west and east ends, or {@link #NOTHING} where none fitted. */
    private final ShoresStructure[] isletTowers = new ShoresStructure[2];
    private volatile ShoresSurvey survey;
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

    /** The transport wrecked in the sealed dominion, laid out on first use, or null for any other dominion. */
    public ShoresTransport transport(int dominion)
    {
        if (dominion != ShoresLanding.SEALED)
            return null;
        var laid = transport;
        if (laid == null)
        {
            synchronized (this)
            {
                laid = transport;
                if (laid == null)
                {
                    laid = new ShoresTransport(this);
                    transport = laid;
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

    /** Where a dominion's gulls settle and the flocks it keeps, worked out on first use. */
    public ShoresFlocks flocks(int dominion)
    {
        var laid = flocks[dominion];
        if (laid == null)
        {
            structures(dominion);
            natives(dominion);
            synchronized (flocks)
            {
                laid = flocks[dominion];
                if (laid == null)
                {
                    laid = new ShoresFlocks(this, dominion);
                    flocks[dominion] = laid;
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

    /**
     * What crosses the border west of a dominion, for dominions 1 to 7: the hold on a ridge's pass or the span over a ravine, laid out on first use clear
     * of everything else on both dominions; or null where it found no room, or for dominion 0.
     */
    public ShoresStructure crossing(int dominion)
    {
        if (dominion < 1 || dominion >= DOMINIONS)
            return null;
        var laid = crossings[dominion];
        if (laid == null)
        {
            var west = beforeCrossings(dominion - 1);
            var east = beforeCrossings(dominion);
            var clear = new ShoresClear(this, near -> near == dominion - 1 ? west : near == dominion ? east : List.of());
            synchronized (crossings)
            {
                laid = crossings[dominion];
                if (laid == null)
                {
                    laid = borders[dominion] == Border.RIDGE ? ShoresHold.lay(clear, dominion) : ShoresBridge.lay(clear, dominion);
                    if (laid == null)
                        laid = NOTHING;
                    crossings[dominion] = laid;
                }
            }
        }
        return laid == NOTHING ? null : laid;
    }

    /** The hold on the pass west of a dominion, or null where that border is a ravine or the hold found no room. */
    public ShoresHold hold(int dominion)
    {
        return crossing(dominion) instanceof ShoresHold hold ? hold : null;
    }

    /** The span over the ravine west of a dominion, or null where that border is a ridge or the span found no room. */
    public ShoresBridge bridge(int dominion)
    {
        return crossing(dominion) instanceof ShoresBridge bridge ? bridge : null;
    }

    /** Everything on a dominion laid before the border crossings, the wrecks included, which a crossing keeps clear of. */
    private List<ShoresStructure> beforeCrossings(int dominion)
    {
        var all = new ArrayList<>(levellingBeforeDroves(dominion));
        all.add(droves(dominion));
        all.add(tombs(dominion));
        all.add(marks(dominion));
        all.add(wrecks(dominion));
        return all;
    }

    private List<ShoresStructure> levellingBeforeDroves(int dominion)
    {
        if (dominion == ShoresLanding.SEALED)
            return List.of(camp(dominion), transport(dominion), citadel(dominion), moorings(dominion));
        return List.of(muster(dominion), citadel(dominion), moorings(dominion));
    }

    /**
     * What levels a dominion's land, in order: its muster or the sealed dominion's camp and wrecked transport, then its way and citadel, then its moorings' towers, then its
     * drove roads, then the rock of its tombs, then its pilgrim's marks, then what crosses its borders, west and east, then at either end of the coast the
     * snapped tower on the last islet past it.
     */
    public List<ShoresStructure> levelling(int dominion)
    {
        var levels = levelling[dominion];
        if (levels == null)
        {
            var all = new ArrayList<>(levellingBeforeIslets(dominion));
            var islet = dominion == 0 ? isletTower(true) : dominion == DOMINIONS - 1 ? isletTower(false) : null;
            if (islet != null)
                all.add(islet);
            levels = List.copyOf(all);
            levelling[dominion] = levels;
        }
        return levels;
    }

    private List<ShoresStructure> levellingBeforeIslets(int dominion)
    {
        var all = new ArrayList<>(levellingBeforeDroves(dominion));
        all.add(droves(dominion));
        all.add(tombs(dominion));
        all.add(marks(dominion));
        var west = crossing(dominion);
        if (west != null)
            all.add(west);
        var east = crossing(dominion + 1);
        if (east != null)
            all.add(east);
        return all;
    }

    /** The snapped tower on the last islet off the coast's west or east end it fits on, laid out on first use clear of everything else, or null. */
    public ShoresIsletTower isletTower(boolean west)
    {
        int end = west ? 0 : 1;
        var laid = isletTowers[end];
        if (laid == null)
        {
            int dominion = west ? 0 : DOMINIONS - 1;
            var before = new ArrayList<>(levellingBeforeIslets(dominion));
            before.add(wrecks(dominion));
            var clear = new ShoresClear(this, near -> near == dominion ? before : List.of());
            synchronized (isletTowers)
            {
                laid = isletTowers[end];
                if (laid == null)
                {
                    laid = ShoresIsletTower.lay(clear, west);
                    if (laid == null)
                        laid = NOTHING;
                    isletTowers[end] = laid;
                }
            }
        }
        return laid == NOTHING ? null : (ShoresIsletTower) laid;
    }

    /** The atelier's maker's survey from the sealed dominion's landing to his camp, laid out on first use over everything else there. */
    public ShoresSurvey survey()
    {
        var laid = survey;
        if (laid == null)
        {
            int dominion = ShoresLanding.SEALED;
            var before = new ArrayList<>(levelling(dominion));
            before.add(wrecks(dominion));
            var clear = new ShoresClear(this, near -> near == dominion ? before : List.of());
            synchronized (this)
            {
                laid = survey;
                if (laid == null)
                {
                    laid = ShoresSurvey.lay(clear, camp(dominion));
                    survey = laid;
                }
            }
        }
        return laid;
    }

    /**
     * What stands on a dominion, in the order it levels the land: its muster or the sealed dominion's camp and wrecked transport, then its way and citadel, then its moorings,
     * then its drove roads, then its tombs, then its marks, then what crosses its borders, then a snapped tower on the last islet at either end, then the
     * wrecks on its strand, which level nothing, and last in the sealed dominion the atelier's maker's survey.
     */
    public List<ShoresStructure> structures(int dominion)
    {
        var built = structures[dominion];
        if (built == null)
        {
            var all = new ArrayList<>(levelling(dominion));
            all.add(wrecks(dominion));
            if (dominion == ShoresLanding.SEALED)
                all.add(survey());
            built = List.copyOf(all);
            structures[dominion] = built;
        }
        return built;
    }
}
