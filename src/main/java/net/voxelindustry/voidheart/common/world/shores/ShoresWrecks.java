package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * The wrecks on one dominion's strand: six to ten pieces of the worlds the pilgrims took, washed up level and half sunk, at least one of each kind, a few in
 * the tide zone with the richer chests. They keep clear of the landing, the muster's road and each other, on land nothing else levels. Pure.
 */
public final class ShoresWrecks implements ShoresStructure
{
    public static final int LEAST      = 6;
    public static final int MOST       = 10;
    public static final int TIDE_LEAST = 2;
    private static final int TIDE_MOST = 3;
    /** The ring of land round a wreck's footprint its loose blocks fell on. */
    public static final int RING       = 5;
    /** How far a wreck's box stays from its dominion's ends. */
    private static final int EDGE      = 48;
    /** A wreck's footprint starts this far inland, clear of the surf. */
    public static final int SURF_CLEAR = 12;
    /** A wreck's footprint ends this far inland, its ring inside the strand. */
    public static final int STRAND_END = ShoresTerrain.STRAND - RING - 1;
    /** How far the boxes keep from the landing, and from the line of the muster's road. */
    public static final int LANDING_CLEAR = 20;
    public static final int ROAD_CLEAR    = 22;
    /** How far apart two boxes stand. */
    public static final int APART = 6;
    /** The most the land under a footprint may rise and fall. */
    private static final int MAX_RELIEF = 6;
    /** A box reaches this far under the lowest land of its columns and over the highest. */
    private static final int BELOW_LAND = 8;
    private static final int ABOVE_LAND = 28;
    private static final int TRIES      = 120;
    private static final int LOOSE_LEAST = 5;
    private static final int LOOSE_MOST  = 10;
    private static final int CHESTS      = 1;
    private static final int TIDE_CHESTS = 2;
    private static final long SALT       = 0x57EC_C5L;
    private static final long WEAR_SALT  = 0xE20DL;
    private static final long FOLIO_SALT = 0xF0110L;

    private final List<ShoresWreck> wrecks;
    private final int[]             folioChest;

    ShoresWrecks(ShoresPlan plan, int dominion)
    {
        var random = new SplittableRandom(plan.seed() ^ SALT ^ dominion * 0x9E37_79B9_7F4A_7C15L);
        int count = random.nextInt(LEAST, MOST + 1);
        int tides = random.nextInt(TIDE_LEAST, TIDE_MOST + 1);
        var placed = new ArrayList<ShoresWreck>();
        var site = new Site(plan, dominion);
        for (int slot = 0; slot < count; slot++)
        {
            boolean tide = slot < tides;
            var kind = kindFor(slot, tides, tide, random);
            var draft = WreckDrafts.draft(kind, tide, plan.seed(), random);
            if (draft == null)
                continue;
            var wreck = site.place(draft, tide, placed, random);
            if (wreck != null)
                placed.add(wreck);
        }
        wrecks = Collections.unmodifiableList(placed);
        var holding = placed.stream().filter(wreck -> !wreck.chests().isEmpty()).toList();
        folioChest = holding.isEmpty() ? null
                : holding.get(new SplittableRandom(plan.seed() ^ FOLIO_SALT ^ dominion).nextInt(holding.size())).chests().getFirst().clone();
    }

    /** The first tide wreck is a hall; inland, the first is a Daedalus corner and the second overworld land, so every kind washes up. */
    private static ShoresWreck.Kind kindFor(int slot, int tides, boolean tide, SplittableRandom random)
    {
        if (tide)
            return slot == 0 || random.nextInt(5) < 3 ? ShoresWreck.Kind.DUNGEON : ShoresWreck.Kind.OVERWORLD;
        int inland = slot - tides;
        if (inland == 0)
            return ShoresWreck.Kind.DAEDALUS;
        if (inland == 1)
            return ShoresWreck.Kind.OVERWORLD;
        int roll = random.nextInt(20);
        return roll < 9 ? ShoresWreck.Kind.DUNGEON : roll < 15 ? ShoresWreck.Kind.DAEDALUS : ShoresWreck.Kind.OVERWORLD;
    }

    public List<ShoresWreck> wrecks()
    {
        return wrecks;
    }

    /** The chest holding the folio about the dominion's pilgrim, the first of a wreck picked by the seed, in world x, y, z; null if no wreck has one. */
    public int[] folioChest()
    {
        return folioChest == null ? null : folioChest.clone();
    }

    /** The wreck whose box covers a column, or null. */
    public ShoresWreck wreckAt(int x, int z)
    {
        if (-z > ShoresTerrain.STRAND || -z < 0)
            return null;
        for (var wreck : wrecks)
        {
            if (wreck.covers(x, z))
                return wreck;
        }
        return null;
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        return top;
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        var wreck = wreckAt(x, z);
        return wreck == null || wreck.code(x, y, z) == 0 ? ShoresBuild.EMPTY : ShoresBuild.WRECK;
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        var wreck = wreckAt(x, z);
        return wreck == null ? null : wreck.span(x, z);
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }

    /** Where a dominion's wrecks may lie, and the laying of each. */
    private static final class Site
    {
        private final ShoresPlan plan;
        private final int        west;
        private final int        east;
        private final int        landingX;
        private final int        landingInland;
        private final int        axis;
        private final ShoresMuster muster;
        private final ShoresCitadel citadel;

        Site(ShoresPlan plan, int dominion)
        {
            this.plan = plan;
            west = VoidShores.dominionWest(dominion);
            east = west + VoidShores.DOMINION_WIDTH - 1;
            var landing = VoidShores.landing(dominion);
            landingX = landing.getX();
            landingInland = -landing.getZ();
            axis = plan.citadelX(dominion);
            muster = plan.muster(dominion);
            citadel = plan.citadel(dominion);
        }

        ShoresWreck place(WreckDrafts.Draft draft, boolean tide, List<ShoresWreck> placed, SplittableRandom random)
        {
            int width = draft.width();
            int depth = draft.depth();
            int boxWidth = width + 2 * RING;
            int boxDepth = depth + 2 * RING;
            int lowInland = tide ? SURF_CLEAR : ShoresTerrain.TIDE + 2;
            int highInland = tide ? ShoresTerrain.TIDE - depth : STRAND_END - depth + 1;
            int lowX = west + EDGE;
            int highX = east - EDGE - boxWidth + 1;
            if (highInland < lowInland || highX < lowX)
                return null;
            for (int attempt = 0; attempt < TRIES; attempt++)
            {
                int minX = random.nextInt(lowX, highX + 1);
                int southInland = random.nextInt(lowInland, highInland + 1);
                int footNorth = -(southInland + depth - 1);
                int minZ = footNorth - RING;
                if (!clear(minX, minZ, boxWidth, boxDepth, placed))
                    continue;
                var lands = lands(minX, minZ, boxWidth, boxDepth);
                if (lands == null)
                    continue;
                var wreck = lay(draft, tide, minX, minZ, boxWidth, boxDepth, lands, random);
                if (wreck != null)
                    return wreck;
            }
            return null;
        }

        private boolean clear(int minX, int minZ, int boxWidth, int boxDepth, List<ShoresWreck> placed)
        {
            int maxX = minX + boxWidth - 1;
            int maxZ = minZ + boxDepth - 1;
            if (maxX >= axis - ROAD_CLEAR && minX <= axis + ROAD_CLEAR)
                return false;
            if (maxX >= landingX - LANDING_CLEAR && minX <= landingX + LANDING_CLEAR && -minZ >= landingInland - LANDING_CLEAR
                && -maxZ <= landingInland + LANDING_CLEAR)
                return false;
            for (var other : placed)
            {
                if (maxX >= other.minX() - APART && minX <= other.maxX() + APART && maxZ >= other.minZ() - APART && minZ <= other.maxZ() + APART)
                    return false;
            }
            return true;
        }

        /** The land's own top over a box, or null where some of it is void, levelled or built by another structure, or too steep under the footprint. */
        private int[] lands(int minX, int minZ, int boxWidth, int boxDepth)
        {
            var lands = new int[boxWidth * boxDepth];
            int low = Integer.MAX_VALUE;
            int high = Integer.MIN_VALUE;
            for (int dz = 0; dz < boxDepth; dz++)
            {
                for (int dx = 0; dx < boxWidth; dx++)
                {
                    int x = minX + dx;
                    int z = minZ + dz;
                    int land = ShoresTerrain.top(plan, x, z);
                    if (land == NONE || levelled(x, z, land))
                        return null;
                    lands[dz * boxWidth + dx] = land;
                    if (dx >= RING && dz >= RING && dx < boxWidth - RING && dz < boxDepth - RING)
                    {
                        low = Math.min(low, land);
                        high = Math.max(high, land);
                    }
                }
            }
            return high - low > MAX_RELIEF ? null : lands;
        }

        private boolean levelled(int x, int z, int land)
        {
            int top = land;
            if (muster != null)
            {
                if (muster.builtSpan(x, z) != null)
                    return true;
                top = muster.groundTop(x, z, top);
            }
            if (citadel.builtSpan(x, z) != null)
                return true;
            return citadel.groundTop(x, z, top) != land;
        }

        private ShoresWreck lay(WreckDrafts.Draft draft, boolean tide, int minX, int minZ, int boxWidth, int boxDepth, int[] lands, SplittableRandom random)
        {
            int low = Integer.MAX_VALUE;
            int high = Integer.MIN_VALUE;
            for (int land : lands)
            {
                low = Math.min(low, land);
                high = Math.max(high, land);
            }
            int minY = Math.max(1, low - BELOW_LAND);
            int sizeY = high + ABOVE_LAND - minY + 1;
            var wreck = new ShoresWreck(draft.kind(), draft.theme(), tide, minX, minY, minZ, boxWidth, sizeY, boxDepth, RING, lands);
            long seed = plan.seed() ^ random.nextLong();
            var base = draft.lay(wreck, minX + RING, minZ + RING, random, seed);
            wreck.clip(plan.seed());
            wreck.erode(random, seed ^ WEAR_SALT, base, draft.keepLow(), draft.keepSpan(), draft.breach());
            wreck.settle();
            wreck.drift(seed);
            wreck.scatter(random, random.nextInt(LOOSE_LEAST, LOOSE_MOST + 1));
            int chests = tide ? TIDE_CHESTS : CHESTS;
            wreck.placeChests(random, chests, tide);
            if (wreck.chests().size() < chests)
                return null;
            wreck.seal();
            return wreck;
        }
    }
}
