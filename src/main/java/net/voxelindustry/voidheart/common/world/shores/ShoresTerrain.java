package net.voxelindustry.voidheart.common.world.shores;

import java.util.List;

/**
 * The coast's land, column by column, from the seed alone: one long slab over the void, its strand along the sea of nothing to the south and its land rising
 * north through the musters and the processional way to an escarpment, with the headlands' plateau over it. A ridge or a ravine parts each dominion from the
 * next, the coast frays into islets past its ends, and its underside thickens inland. Inland is north, so a place's depth inland is minus its z. Pure.
 */
public final class ShoresTerrain
{
    public static final int NONE       = Integer.MIN_VALUE;
    /** The strand's top block: a player stands on it at {@link VoidShores#STRAND_Y}. */
    public static final int STRAND_TOP = VoidShores.STRAND_Y - 1;

    // The bands inland of the surf, in blocks
    public static final int TIDE    = 40;
    public static final int STRAND  = 96;
    public static final int MUSTERS = 320;
    public static final int WAY     = 480;
    public static final int DEPTH   = 640;

    /** The coast's ends, and how far past them it frays into islets before there is nothing. */
    public static final int WEST = -VoidShores.DOMINIONS / 2 * VoidShores.DOMINION_WIDTH;
    public static final int EAST = WEST + VoidShores.DOMINIONS * VoidShores.DOMINION_WIDTH;
    public static final int FRAY = 192;

    // How far the land has risen over the strand at each band's end
    private static final float STRAND_RISE = 1;
    private static final float MUSTER_RISE = 13;
    private static final float WAY_RISE    = 43;
    static final int           ESCARP_FOOT = 496;
    static final int           ESCARP_TOP  = 518;
    private static final float FOOT_RISE   = 46;
    private static final float CLIFF_RISE  = 74;
    private static final float CROWN_RISE  = 77;
    /** How far the escarpment wanders inland or seaward along the coast, and how jagged its face is. */
    private static final float ESCARP_WANDER = 14;
    private static final float ESCARP_JAG    = 3;

    // The surf's edge and the land's torn back
    private static final float SHORE_WANDER = 6;
    private static final float SHORE_FRET   = 2;
    private static final float BACK_TEAR    = 10;

    // Relief on top of the rise
    private static final float DUNE_HEIGHT  = 3;
    private static final float MUSTER_SWELL = 2.5F;
    private static final float WAY_ROUGH    = 5;
    private static final float CROWN_SWELL  = 3;

    // The borders between dominions: a ridge with a pass through the musters, or a ravine, both fading out before the tide zone
    private static final float BORDER_REACH_LOW  = 18;
    private static final float BORDER_REACH_HIGH = 34;
    private static final float RIDGE_LOW         = 8;
    private static final float RIDGE_HIGH        = 28;
    private static final float RAVINE_DEPTH      = 18;
    static final float         PASS_AT           = 210;
    private static final float PASS_HALF         = 28;
    private static final float PASS_DROP         = 0.85F;

    // The headland holds out behind each citadel
    private static final float HOLD_OUT   = 36;
    private static final float HOLD_REACH = 64;

    // The islets past the ends: the land breaks up where its noise falls under a floor rising toward the fray's end
    private static final float ISLET_SCALE = 30;
    private static final float ISLET_FINE  = 9;
    private static final float FRAY_BITE   = 0.6F;
    private static final float FRAY_FLOOR  = 0.92F;
    private static final float ISLET_BUMP  = 3;

    // The underside hangs under the strand's level, deeper inland, whatever the land does over it
    private static final float UNDER_BASE  = 4;
    private static final float UNDER_SLOPE = 0.075F;
    private static final float UNDER_TEAR  = 10;
    private static final float UNDER_EDGE  = 1.5F;
    private static final float FRAY_THIN   = 0.6F;
    /** The least a column is thick, so a ravine's floor stays land. */
    private static final int   UNDER_LEAST = 3;

    // What lies on top
    /** How much steeper than its neighbours a column inland must be to show bare rock. */
    public static final int    ROCK_STEEP   = 2;
    private static final float GLASS_REACH  = 2;
    private static final float GLASS_SPREAD = 3;
    private static final float GLASS_STREAK = 0.78F;
    private static final float STREAK_SCALE = 11;
    private static final float SAND_BLEND   = 16;

    /** What a column's top is made of, the rock under it all. */
    public enum Ground
    {
        BONE_SAND(4),
        /** Where the surf licks the strand: glass over sand. */
        BLACK_GLASS(2),
        ASH(3),
        ROCK(0);

        /** How many blocks of it lie on the rock. */
        public final int depth;

        Ground(int depth)
        {
            this.depth = depth;
        }
    }

    private ShoresTerrain()
    {
    }

    /**
     * @return the top block of a column, or {@link #NONE} where there is nothing but the void
     */
    public static int top(long seed, int x, int z)
    {
        return top(ShoresPlan.of(seed), x, z);
    }

    /**
     * @return the land's own top block, before any way or citadel levels it, or {@link #NONE} where there is nothing but the void
     */
    public static int top(ShoresPlan plan, int x, int z)
    {
        float height = height(plan, x, z);
        return Float.isNaN(height) ? NONE : Math.round(height);
    }

    /**
     * @return the top block of a column as it is written: the land, levelled where a muster, way or citadel stands on it
     */
    public static int surface(ShoresPlan plan, int x, int z)
    {
        return graded(plan, x, z, top(plan, x, z));
    }

    /**
     * @return the top block of a column whose own land top is given, once what the pilgrims built there has levelled it
     */
    public static int graded(ShoresPlan plan, int x, int z, int land)
    {
        int top = land;
        for (var structure : plan.levelling(dominionNear(x)))
            top = structure.groundTop(x, z, top);
        return top;
    }

    /**
     * @return the highest solid block of a column as it is written, what the pilgrims built over it included, or {@link #NONE} where there is nothing
     */
    public static int writtenTop(ShoresPlan plan, int x, int z)
    {
        int land = top(plan, x, z);
        int ground = graded(plan, x, z, land);
        var structures = plan.structures(dominionNear(x));
        int high = ground;
        int low = ground == NONE ? Integer.MAX_VALUE : ground;
        for (var structure : structures)
        {
            var span = structure.builtSpan(x, z);
            if (span != null)
            {
                high = Math.max(high, span[1]);
                low = Math.min(low, span[0]);
            }
        }
        if (low == Integer.MAX_VALUE)
            return NONE;
        for (int y = high; y >= low; y--)
        {
            var build = builtAt(structures, x, y, z, land);
            if (build == ShoresBuild.EMPTY ? ground != NONE && y <= ground : build.solid())
                return y;
        }
        return ground;
    }

    private static ShoresBuild builtAt(List<ShoresStructure> structures, int x, int y, int z, int land)
    {
        for (var structure : structures)
        {
            var span = structure.builtSpan(x, z);
            if (span == null || y < span[0] || y > span[1])
                continue;
            var build = structure.at(x, y, z, land);
            if (build != ShoresBuild.EMPTY)
                return build;
        }
        return ShoresBuild.EMPTY;
    }

    /**
     * @return the lowest block of a column whose top is given, its underside over the void
     */
    public static int bottom(long seed, int x, int z, int top)
    {
        float inland = -z;
        float fromSurf = inland - shoreline(x, seed);
        float hang = UNDER_BASE + Math.max(0, inland) * UNDER_SLOPE + ShoresNoise.smooth(x / 16F, inland / 16F, seed + 13) * UNDER_TEAR;
        hang = Math.min(hang, 1 + fromSurf * UNDER_EDGE);
        float fray = fray(x);
        if (fray > 0)
            hang *= 1 - fray * FRAY_THIN;
        return Math.clamp(STRAND_TOP - Math.round(hang), 1, top - UNDER_LEAST + 1);
    }

    /**
     * What a column's top is made of.
     *
     * @param steep how many blocks higher or lower than it its steepest neighbour stands
     */
    public static Ground ground(long seed, int x, int z, int steep)
    {
        float inland = -z;
        if (steep >= ROCK_STEEP && inland >= STRAND)
            return Ground.ROCK;
        float fromSurf = inland - shoreline(x, seed);
        if (fromSurf < GLASS_REACH + ShoresNoise.smooth(x / 6F, seed + 17) * GLASS_SPREAD)
            return Ground.BLACK_GLASS;
        if (inland < TIDE && ShoresNoise.smooth(x / STREAK_SCALE, inland / STREAK_SCALE * 2, seed + 19) > GLASS_STREAK)
            return Ground.BLACK_GLASS;
        float sandTo = STRAND + (ShoresNoise.smooth(x / 20F, inland / 20F, seed + 23) - 0.5F) * 2 * SAND_BLEND;
        return inland < sandTo ? Ground.BONE_SAND : Ground.ASH;
    }

    /**
     * The dominion a column lies in, the nearest one past the coast's ends.
     */
    public static int dominionNear(int x)
    {
        return Math.clamp(Math.floorDiv(x - WEST, VoidShores.DOMINION_WIDTH), 0, VoidShores.DOMINIONS - 1);
    }

    /**
     * How far inland of z 0 the surf meets the land along the coast.
     */
    static float shoreline(int x, long seed)
    {
        return (ShoresNoise.smooth(x / 36F, seed + 1) - 0.5F) * 2 * SHORE_WANDER + (ShoresNoise.smooth(x / 7F, seed + 2) - 0.5F) * 2 * SHORE_FRET;
    }

    /**
     * How far past the coast's ends a column lies, as a share of the fray: 0 along the dominions, 1 where nothing is left.
     */
    static float fray(int x)
    {
        if (x < WEST)
            return (WEST - x) / (float) FRAY;
        if (x >= EAST)
            return (x - EAST + 1) / (float) FRAY;
        return 0;
    }

    static float height(ShoresPlan plan, int x, int z)
    {
        long seed = plan.seed();
        float inland = -z;
        float edge = shoreline(x, seed);
        if (inland < edge)
            return Float.NaN;
        float fray = fray(x);
        if (fray >= 1)
            return Float.NaN;

        float back = DEPTH + (ShoresNoise.smooth(x / 30F, seed + 3) - 0.5F) * 2 * BACK_TEAR + holdOut(plan, x);
        if (inland > back)
            return Float.NaN;
        if (fray > 0)
        {
            float islet = ShoresNoise.smooth(x / ISLET_SCALE, inland / ISLET_SCALE, seed + 5) * 0.7F + ShoresNoise.smooth(x / ISLET_FINE, inland / ISLET_FINE, seed + 6) * 0.3F;
            if (islet < Math.pow(fray, FRAY_BITE) * FRAY_FLOOR)
                return Float.NaN;
        }

        // The escarpment wanders along the coast, which the musters' band never feels
        float wander = (ShoresNoise.smooth(x / 48F, seed + 7) - 0.5F) * 2 * ESCARP_WANDER * ShoresNoise.ramp(MUSTERS + 80, WAY, inland);
        float cliff = inland + wander;
        float rise = rise(cliff);

        rise += DUNE_HEIGHT * square(ShoresNoise.smooth(x / 12F, inland / 12F, seed + 29)) * ShoresNoise.ramp(TIDE, TIDE + 16, inland)
                * (1 - ShoresNoise.ramp(STRAND, STRAND + 24, inland));
        rise += signed(ShoresNoise.smooth(x / 34F, inland / 34F, seed + 31)) * MUSTER_SWELL * ShoresNoise.ramp(STRAND, STRAND + 24, inland)
                * (1 - ShoresNoise.ramp(MUSTERS, MUSTERS + 40, inland));
        rise += signed(ShoresNoise.smooth(x / 22F, inland / 22F, seed + 37)) * WAY_ROUGH * ShoresNoise.ramp(MUSTERS, MUSTERS + 40, inland)
                * (1 - ShoresNoise.ramp(ESCARP_FOOT - 8, ESCARP_FOOT, cliff));
        rise += signed(ShoresNoise.smooth(x / 5F, inland / 5F, seed + 41)) * ESCARP_JAG * ShoresNoise.ramp(ESCARP_FOOT - 4, ESCARP_FOOT, cliff)
                * (1 - ShoresNoise.ramp(ESCARP_TOP, ESCARP_TOP + 6, cliff));
        rise += ShoresNoise.smooth(x / 40F, inland / 40F, seed + 43) * CROWN_SWELL * ShoresNoise.ramp(ESCARP_TOP, ESCARP_TOP + 20, cliff);
        rise += border(plan, x, inland);

        if (fray > 0)
            rise = rise * (1 - fray) * (1 - fray) + ShoresNoise.smooth(x / 7F, inland / 7F, seed + 47) * ISLET_BUMP * fray;
        return STRAND_TOP + rise;
    }

    /**
     * The height the land rises to at a depth inland, before its relief and before the escarpment wanders: what the sea-fret's top follows.
     */
    public static float baseline(float inland)
    {
        return STRAND_TOP + rise(inland);
    }

    /**
     * How far the land has risen over the strand at a depth inland, before its relief.
     */
    private static float rise(float inland)
    {
        if (inland < TIDE)
            return 0;
        if (inland < STRAND)
            return lerp(inland, TIDE, STRAND, 0, STRAND_RISE);
        if (inland < MUSTERS)
            return lerp(inland, STRAND, MUSTERS, STRAND_RISE, MUSTER_RISE);
        if (inland < WAY)
            return lerp(inland, MUSTERS, WAY, MUSTER_RISE, WAY_RISE);
        if (inland < ESCARP_FOOT)
            return lerp(inland, WAY, ESCARP_FOOT, WAY_RISE, FOOT_RISE);
        if (inland < ESCARP_TOP)
            return lerp(inland, ESCARP_FOOT, ESCARP_TOP, FOOT_RISE, CLIFF_RISE);
        return lerp(Math.min(inland, DEPTH), ESCARP_TOP, DEPTH, CLIFF_RISE, CROWN_RISE);
    }

    /**
     * The ridge or ravine parting a dominion from the one west of it, highest or deepest on the border and gone a little either side; a ridge drops low
     * through the musters, so it can be walked over there too.
     */
    private static float border(ShoresPlan plan, int x, float inland)
    {
        int nearest = Math.round((x - WEST) / (float) VoidShores.DOMINION_WIDTH);
        if (nearest < 1 || nearest >= VoidShores.DOMINIONS)
            return 0;
        float across = Math.abs(x - (WEST + nearest * VoidShores.DOMINION_WIDTH));
        float climb = ShoresNoise.ramp(STRAND, WAY, inland);
        float reach = BORDER_REACH_LOW + (BORDER_REACH_HIGH - BORDER_REACH_LOW) * climb;
        if (across >= reach)
            return 0;
        float shape = 1 - across / reach;
        shape = shape * shape * (3 - 2 * shape);
        float fade = ShoresNoise.ramp(TIDE, STRAND + 16, inland);
        float jag = 0.75F + 0.5F * ShoresNoise.smooth(x / 9F, inland / 9F, plan.seed() + 53 + nearest);
        return switch (plan.borderWest(nearest))
        {
            case RIDGE -> fade * shape * jag * (RIDGE_LOW + (RIDGE_HIGH - RIDGE_LOW) * climb)
                          * (1 - PASS_DROP * (1 - ShoresNoise.ramp(PASS_HALF / 2, PASS_HALF, Math.abs(inland - PASS_AT))));
            case RAVINE -> -fade * shape * jag * RAVINE_DEPTH;
        };
    }

    /**
     * How much further the headland reaches behind a dominion's citadel, so its hall never stands over the back edge.
     */
    private static float holdOut(ShoresPlan plan, int x)
    {
        float across = Math.abs(x - plan.citadelX(dominionNear(x)));
        if (across >= HOLD_REACH)
            return 0;
        float shape = 1 - across / HOLD_REACH;
        return HOLD_OUT * shape * shape * (3 - 2 * shape);
    }

    private static float lerp(float value, float from, float to, float low, float high)
    {
        return low + (high - low) * (value - from) / (to - from);
    }

    private static float square(float value)
    {
        return value * value;
    }

    private static float signed(float noise)
    {
        return (noise - 0.5F) * 2;
    }
}
