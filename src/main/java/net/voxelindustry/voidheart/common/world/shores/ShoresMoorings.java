package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The moorings along one dominion's strand: two or three, each holding a world of a different kind, and in the sealed dominion one whose chain is snapped.
 * Their towers keep clear of the landing, the muster's road, the wrecks and each other, so the worlds they hold never touch. Pure.
 */
public final class ShoresMoorings implements ShoresStructure
{
    public static final int LEAST = 2;
    public static final int MOST  = 3;
    /** How far a tower keeps from its dominion's ends, which leaves its world inside the dominion. */
    private static final int EDGE          = 80;
    /** How far a tower keeps from the landing and from the line of the muster's road. */
    public static final int LANDING_CLEAR = 40;
    public static final int ROAD_CLEAR    = 30;
    /** How far apart two towers stand, so their worlds never touch. */
    public static final int APART         = 76;
    /** How far a tower and its chain keep from a wreck's box. */
    private static final int WRECK_CLEAR  = 6;
    /** The steps a tower is tried further inland in, to stand clear of the wrecks. */
    private static final int SOUTH_STEP   = 2;
    private static final int TRIES        = 60;
    private static final long SALT        = 0x300E_1A6L;
    private static final int  NO_ROOM     = -1;

    private final List<ShoresMooring> moorings;

    ShoresMoorings(ShoresPlan plan, int dominion)
    {
        var random = new SplittableRandom(plan.seed() ^ SALT ^ dominion * 0xBF58_476D_1CE4_E5B9L);
        var kinds = new ArrayList<>(List.of(ShoresWreck.Kind.DUNGEON, ShoresWreck.Kind.DAEDALUS, ShoresWreck.Kind.OVERWORLD));
        Collections.shuffle(kinds, new java.util.Random(random.nextLong()));
        boolean sealed = dominion == ShoresLanding.SEALED;
        int count = sealed ? 1 : random.nextInt(LEAST, MOST + 1);
        var site = new Site(plan, dominion);
        var laid = new ArrayList<ShoresMooring>();
        for (int slot = 0; slot < count; slot++)
        {
            var kind = sealed ? null : kinds.get(slot % kinds.size());
            for (int attempt = 0; attempt < TRIES; attempt++)
            {
                int x = random.nextInt(site.west + EDGE, site.east - EDGE + 1);
                int south = site.south(x, laid);
                if (south == NO_ROOM)
                    continue;
                var mooring = ShoresMooring.lay(plan, x, south, kind, random);
                if (mooring != null)
                {
                    laid.add(mooring);
                    break;
                }
            }
        }
        moorings = Collections.unmodifiableList(laid);
    }

    public List<ShoresMooring> moorings()
    {
        return moorings;
    }

    /** Whether any mooring has a block in a box of columns, so a chunk of the sea is written though it has no land. */
    public boolean touches(int minX, int minZ, int maxX, int maxZ)
    {
        for (int z = minZ; z <= maxZ; z++)
        {
            for (int x = minX; x <= maxX; x++)
            {
                if (builtSpan(x, z) != null)
                    return true;
            }
        }
        return false;
    }

    /** The mooring whose tower, chain or world has a block in a column, or null. */
    public @Nullable ShoresMooring at(int x, int z)
    {
        for (var mooring : moorings)
        {
            if (mooring.span(x, z) != null)
                return mooring;
        }
        return null;
    }

    /** The chain's block at a place, or null. */
    public MooringChain.@Nullable Piece chainAt(int x, int y, int z)
    {
        for (var mooring : moorings)
        {
            var piece = mooring.chain().at(x, y, z);
            if (piece != null)
                return piece;
        }
        return null;
    }

    /** The moored world with a block at a column, or null. */
    public @Nullable ShoresWreck worldAt(int x, int z)
    {
        for (var mooring : moorings)
        {
            var world = mooring.world();
            if (world != null && world.span(x, z) != null)
                return world;
        }
        return null;
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        for (var mooring : moorings)
        {
            if (mooring.inTowerGround(x, z))
                return mooring.base();
        }
        return top;
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        for (var mooring : moorings)
        {
            var build = mooring.at(x, y, z);
            if (build != ShoresBuild.EMPTY)
                return build;
        }
        return ShoresBuild.EMPTY;
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        int[] span = null;
        for (var mooring : moorings)
        {
            var own = mooring.span(x, z);
            if (own == null)
                continue;
            span = span == null ? own : new int[] { Math.min(span[0], own[0]), Math.max(span[1], own[1]) };
        }
        return span;
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }

    /** Where a dominion's moorings may stand. */
    private static final class Site
    {
        private final int west;
        private final int east;
        private final int landingX;
        private final int axis;
        private final List<ShoresWreck> wrecks;
        private final @Nullable ShoresMuster muster;
        private final ShoresCitadel citadel;

        Site(ShoresPlan plan, int dominion)
        {
            west = VoidShores.dominionWest(dominion);
            east = west + VoidShores.DOMINION_WIDTH - 1;
            landingX = VoidShores.landing(dominion).getX();
            axis = plan.citadelX(dominion);
            wrecks = plan.wrecks(dominion).wrecks();
            muster = plan.muster(dominion);
            citadel = plan.citadel(dominion);
        }

        /**
         * How far inland a tower at a column stands: as near the tide as it can, clear of the wrecks on the strand and of the muster and the way, the chain
         * passing high over the wrecks seaward of it; or {@link #NO_ROOM}.
         */
        int south(int x, List<ShoresMooring> laid)
        {
            if (Math.abs(x - landingX) < LANDING_CLEAR || Math.abs(x - axis) < ROAD_CLEAR)
                return NO_ROOM;
            for (var other : laid)
            {
                if (Math.abs(x - other.x()) < APART)
                    return NO_ROOM;
            }
            int reach = ShoresMooring.TOWER_HALF + ShoresMooring.APRON + WRECK_CLEAR;
            for (int south = ShoresMooring.SOUTH_LEAST; south <= ShoresMooring.SOUTH_MOST; south += SOUTH_STEP)
            {
                if (clear(x, south, reach))
                    return south;
            }
            return NO_ROOM;
        }

        private boolean clear(int x, int south, int reach)
        {
            int towerSouth = south - ShoresMooring.APRON - WRECK_CLEAR;
            int towerNorth = south + ShoresMooring.TOWER_LENGTH - 1 + ShoresMooring.APRON + WRECK_CLEAR;
            for (var wreck : wrecks)
            {
                if (wreck.maxX() < x - reach || wreck.minX() > x + reach)
                    continue;
                // A wreck wholly inland of the tower is passed by nothing of it, and one wholly seaward of it only by the chain, high over it
                if (-wreck.maxZ() > towerNorth || -wreck.minZ() < towerSouth)
                    continue;
                return false;
            }
            // Nothing else the pilgrims built stands where the tower and the chain over the strand go
            int half = ShoresMooring.TOWER_HALF + ShoresMooring.APRON;
            for (int in = 0; in <= towerNorth; in++)
            {
                for (int bx = x - half; bx <= x + half; bx++)
                {
                    if (muster != null && muster.builtSpan(bx, -in) != null || citadel.builtSpan(bx, -in) != null)
                        return false;
                }
            }
            return true;
        }
    }
}
