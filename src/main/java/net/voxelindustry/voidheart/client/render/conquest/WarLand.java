package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.client.render.conquest.Voxels.Stuff;
import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.Territory;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A world's plan made into a country in small: its land in voxels a cell wide, its woods, roads, towns and the portal it is entered by, with where on it
 * anybody can stand. The same plan always makes the same one.
 */
final class WarLand
{
    static final int TALL = 48;

    private static final int    BASE          = 3;
    private static final int    RELIEF        = 13;
    private static final double RELIEF_CURVE  = 1.3;
    /** How far over the sea a lake's own ground may rise and still be under it, in shares of the whole relief. */
    private static final double LAKE_DEPTH    = 0.1;
    private static final double MARSH_POOLS   = 0.4;
    private static final int    CLEARING      = 5;
    private static final int    ROCK_DROP     = 2;
    private static final double RAGGEDNESS    = 0.45;
    private static final int    LANDING_ROOM  = 5;
    private static final float  ROAD_STEP     = 0.05F;

    final WorldPlan  plan;
    final int        span;
    final Voxels     voxels;
    final Roads      roads;
    /** The first empty voxel over each cell's ground, or -1 past the land. */
    final int[]      tops;
    final boolean[]  water;
    /** Cells something stands on. */
    final boolean[]  taken;
    /** The share of its territory that is steeped before each cell is. */
    final float[]    thirst;
    final float      lowX;
    final float      lowZ;
    final float      highX;
    final float      highZ;
    /** Where a watchfire would burn in each territory, as x then z. */
    final int[][]    watches;
    /** The foot of the portal's light, in the middle of it. */
    final float[]    portal;

    private final boolean[] paved;
    /** Cells some road goes over, paved or not. */
    private final boolean[] trodden;

    WarLand(WorldPlan plan)
    {
        this.plan = plan;
        this.span = plan.span();
        this.voxels = new Voxels(span, TALL);
        this.tops = new int[span * span];
        this.water = new boolean[span * span];
        this.taken = new boolean[span * span];
        this.paved = new boolean[span * span];
        this.trodden = new boolean[span * span];
        this.thirst = new float[span * span];
        this.watches = new int[plan.size()][];
        raise();
        for (var territory : plan.territories())
            level(territory);
        this.roads = new Roads(plan, tops, water);
        pave();
        lay();
        var builder = new WarTowns(this);
        for (var territory : plan.territories())
            if (territory.site() != Site.NONE)
                builder.build(territory);
        builder.landing();
        this.portal = builder.portal();
        for (var territory : plan.territories())
            watches[territory.index()] = watch(territory);
        plant();
        steep();

        float lowX = span;
        float lowZ = span;
        float highX = 0;
        float highZ = 0;
        for (int z = 0; z < span; z++)
        {
            for (int x = 0; x < span; x++)
            {
                if (plan.owner(x, z) == WorldPlan.OUTSIDE)
                    continue;
                lowX = Math.min(lowX, x);
                lowZ = Math.min(lowZ, z);
                highX = Math.max(highX, x + 1);
                highZ = Math.max(highZ, z + 1);
            }
        }
        this.lowX = lowX;
        this.lowZ = lowZ;
        this.highX = highX;
        this.highZ = highZ;
    }

    static int roomOf(Site site)
    {
        return switch (site)
        {
            case NONE -> 0;
            case SETTLEMENT -> 5;
            case CITY -> 6;
            case CAPITAL -> 8;
        };
    }

    private int room(Territory territory)
    {
        return territory.index() == plan.landing() ? LANDING_ROOM : roomOf(territory.site());
    }

    int cell(int x, int z)
    {
        return z * span + x;
    }

    int top(int x, int z)
    {
        return plan.owner(x, z) == WorldPlan.OUTSIDE ? -1 : tops[cell(x, z)];
    }

    boolean wet(int x, int z)
    {
        return plan.owner(x, z) != WorldPlan.OUTSIDE && water[cell(x, z)];
    }

    boolean trodden(int x, int z)
    {
        return plan.owner(x, z) != WorldPlan.OUTSIDE && trodden[cell(x, z)];
    }

    /** How far into the rent its ground would tear along a cell is. */
    float rent(int x, int z)
    {
        return Rent.depth(Rent.byteAt(plan, x, z));
    }

    /** Whether somebody could stand there on dry or wading ground. */
    boolean open(int x, int z)
    {
        return plan.owner(x, z) != WorldPlan.OUTSIDE && !taken[cell(x, z)];
    }

    static double chance(int x, int y, int z)
    {
        long hash = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        hash = (hash ^ hash >>> 30) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 27) * 0x94D049BB133111EBL;
        return ((hash ^ hash >>> 31) & 0xFFFFFF) / (double) 0x1000000;
    }

    static int mix(int from, int to, double share)
    {
        int mixed = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            mixed |= (int) Math.round((from >> shift & 0xFF) * (1 - share) + (to >> shift & 0xFF) * share) << shift;
        return mixed;
    }

    static int shade(int rgb, double by)
    {
        int shaded = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            shaded |= (int) Math.min(255, (rgb >> shift & 0xFF) * by) << shift;
        return shaded;
    }

    private void raise()
    {
        float lowest = Float.MAX_VALUE;
        float highest = -Float.MAX_VALUE;
        for (int z = 0; z < span; z++)
        {
            for (int x = 0; x < span; x++)
            {
                if (plan.owner(x, z) == WorldPlan.OUTSIDE)
                    continue;
                lowest = Math.min(lowest, plan.height(x, z));
                highest = Math.max(highest, plan.height(x, z));
            }
        }
        double sea = (plan.sea() - lowest) / (highest - lowest);
        for (int z = 0; z < span; z++)
        {
            for (int x = 0; x < span; x++)
            {
                if (plan.owner(x, z) == WorldPlan.OUTSIDE)
                {
                    tops[cell(x, z)] = -1;
                    continue;
                }
                var ground = plan.territory(plan.owner(x, z)).ground();
                double height = (plan.height(x, z) - lowest) / (highest - lowest);
                boolean wet = height < sea + (ground == Ground.WATER ? LAKE_DEPTH : 0);
                boolean pool = ground == Ground.MARSH && ShoresNoise.smooth(x / 3.5F, z / 3.5F, 71) < MARSH_POOLS;
                water[cell(x, z)] = wet || pool;
                tops[cell(x, z)] = BASE + (int) Math.round(Math.pow(wet ? sea : Math.max(sea, height), RELIEF_CURVE) * RELIEF) + (wet || pool ? 0 : 1);
            }
        }
    }

    private void level(Territory territory)
    {
        int room = room(territory);
        if (room == 0)
            return;
        int base = tops[cell(territory.x(), territory.z())] + (water[cell(territory.x(), territory.z())] ? 1 : 0);
        for (int z = territory.z() - room - RELIEF; z <= territory.z() + room + RELIEF; z++)
        {
            for (int x = territory.x() - room - RELIEF; x <= territory.x() + room + RELIEF; x++)
            {
                if (plan.owner(x, z) == WorldPlan.OUTSIDE)
                    continue;
                int past = (int) Math.ceil(Math.max(0, Math.hypot(x - territory.x(), z - territory.z()) - room));
                int at = cell(x, z);
                if (past == 0)
                    water[at] = false;
                if (!water[at])
                    tops[at] = Math.clamp(tops[at], base - past, base + past);
            }
        }
    }

    /** Only the ways that lead from each town to the capital are paved. */
    private void pave()
    {
        for (var territory : plan.territories())
            for (int near : territory.neighbours())
                for (int cell : under(roads.between(territory.index(), near)))
                    trodden[cell] = true;
        if (!plan.spec().people().builds())
            return;
        for (var territory : plan.territories())
        {
            if (territory.site() == Site.NONE)
                continue;
            int at = territory.index();
            while (at != plan.capital())
            {
                int next = at;
                for (int near : plan.territory(at).neighbours())
                    if (plan.steps(near, plan.capital()) < plan.steps(next, plan.capital()))
                        next = near;
                for (int cell : under(roads.between(at, next)))
                    paved[cell] = !water[cell];
                at = next;
            }
        }
    }

    private int[] under(Roads.Road road)
    {
        var cells = new int[(int) (road.length() / ROAD_STEP) + 1];
        for (int step = 0; step < cells.length; step++)
        {
            var spot = road.at(step * ROAD_STEP);
            cells[step] = cell((int) spot[0], (int) spot[1]);
        }
        return cells;
    }

    private void lay()
    {
        var land = plan.spec().land();
        for (int z = 0; z < span; z++)
        {
            for (int x = 0; x < span; x++)
            {
                int top = top(x, z);
                if (top < 0)
                    continue;
                var ground = plan.territory(plan.owner(x, z)).ground();
                boolean wet = water[cell(x, z)];
                int lowest = lowestBeside(x, z);
                int surface = wet ? WarColours.water(land, ground) : WarColours.ground(land, ground, top - lowest > ROCK_DROP, top - BASE > RELIEF * 0.7);
                if (paved[cell(x, z)])
                    surface = WarColours.road(land);
                surface = shade(surface, 0.93 + 0.14 * chance(x, 1, z));
                var stuff = !wet ? Stuff.GROUND : land == Land.VOLCANIC ? Stuff.LAVA : Stuff.WATER;
                for (int y = Math.min(lowest, top - 1); y < top; y++)
                {
                    int under = top - 1 - y;
                    int colour = under == 0 || wet && under < 2 ? surface : under < ROCK_DROP ? shade(surface, 0.72) : WarColours.rock(land, y,
                            chance(x, y, z));
                    voxels.set(x, Math.max(0, y), z, colour, under == 0 || wet && under < 2 ? stuff : Stuff.GROUND);
                }
            }
        }
    }

    private int lowestBeside(int x, int z)
    {
        int lowest = top(x, z) - 1;
        for (int side = 0; side < 4; side++)
        {
            int beside = top(x + (side == 0 ? 1 : side == 1 ? -1 : 0), z + (side == 2 ? 1 : side == 3 ? -1 : 0));
            lowest = Math.min(lowest, Math.max(0, beside));
        }
        return lowest;
    }

    private int[] watch(Territory territory)
    {
        int near = room(territory) + 1;
        for (int away = near; away < near + 6; away++)
        {
            for (int turn = 0; turn < 12; turn++)
            {
                double angle = (turn + chance(territory.index(), 41, 0) * 12) * Math.PI / 6;
                int x = territory.x() + (int) Math.round(Math.cos(angle) * away);
                int z = territory.z() + (int) Math.round(Math.sin(angle) * away);
                if (plan.owner(x, z) != territory.index() || !open(x, z) || water[cell(x, z)] || trodden(x, z))
                    continue;
                taken[cell(x, z)] = true;
                return new int[] { x, z };
            }
        }
        return new int[] { territory.x(), territory.z() };
    }

    private void plant()
    {
        var land = plan.spec().land();
        for (int z = 1; z < span - 1; z++)
        {
            for (int x = 1; x < span - 1; x++)
            {
                int owner = plan.owner(x, z);
                if (owner == WorldPlan.OUTSIDE || !open(x, z) || water[cell(x, z)] || trodden(x, z))
                    continue;
                var territory = plan.territory(owner);
                double away = Math.hypot(x - territory.x(), z - territory.z());
                boolean clearing = away < Math.max(CLEARING, room(territory) + 1);
                double thick = WarColours.trees(land, territory.ground()) * (0.5 + ShoresNoise.smooth(x / 5F, z / 5F, 17));
                if (clearing || chance(x, 9, z) > thick || !roomForTree(x, z))
                    continue;
                WarColours.tree(voxels, land, x, tops[cell(x, z)], z, chance(x, 4, z));
                taken[cell(x, z)] = true;
            }
        }
    }

    private boolean roomForTree(int x, int z)
    {
        for (int aside = -1; aside <= 1; aside++)
            for (int along = -1; along <= 1; along++)
                if (plan.owner(x + aside, z + along) == WorldPlan.OUTSIDE || taken[cell(x + aside, z + along)] || trodden(x + aside, z + along))
                    return false;
        return true;
    }

    /** Out from the middle of each territory, where the chain comes in, but raggedly. */
    private void steep()
    {
        var cells = new ArrayList<List<double[]>>();
        for (int index = 0; index < plan.size(); index++)
            cells.add(new ArrayList<>());
        for (int z = 0; z < span; z++)
        {
            for (int x = 0; x < span; x++)
            {
                int owner = plan.owner(x, z);
                if (owner == WorldPlan.OUTSIDE)
                    continue;
                var middle = plan.territory(owner);
                double reach = Math.sqrt(middle.cells() / Math.PI);
                double order = Math.hypot(x - middle.x(), z - middle.z()) / reach * (1 - RAGGEDNESS)
                        + (0.7 * ShoresNoise.smooth(x / 4F, z / 4F, 5) + 0.3 * chance(x, 6, z)) * 2 * RAGGEDNESS;
                cells.get(owner).add(new double[] { order, cell(x, z) });
            }
        }
        for (var own : cells)
        {
            own.sort(Comparator.comparingDouble(cell -> cell[0]));
            for (int turn = 0; turn < own.size(); turn++)
                thirst[(int) own.get(turn)[1]] = (turn + 0.5F) / own.size();
        }
    }
}
