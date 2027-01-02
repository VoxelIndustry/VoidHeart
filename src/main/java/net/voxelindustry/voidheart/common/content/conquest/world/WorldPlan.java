package net.voxelindustry.voidheart.common.content.conquest.world;

import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.SplittableRandom;
import java.util.function.IntPredicate;
import java.util.function.IntToDoubleFunction;

/**
 * A world's land: heights over a square of cells, cut into territories that each hold together, with the landing on its rim and the capital as far from it
 * as the land allows. A pure function of the spec, so neither side ever has to save or send it.
 */
public final class WorldPlan
{
    public static final byte OUTSIDE = -1;

    private static final int    CANDIDATES   = 16;
    private static final int    SETTLINGS    = 3;
    private static final double CLIMB_COST   = 16;
    private static final double SHORE_COST   = 5;
    private static final int    LEAST_BORDER = 3;
    private static final int[]  STEP_X       = { 1, -1, 0, 0 };
    private static final int[]  STEP_Z       = { 0, 0, 1, -1 };

    private final WorldSpec       spec;
    private final int             span;
    private final float[]         heights;
    private final float           sea;
    private final byte[]          owners;
    private final List<Territory> territories;
    private final int[][]         steps;
    private final int             landing;
    private final int             capital;

    private WorldPlan(WorldSpec spec, float[] heights, float sea, byte[] owners, List<Territory> territories, int[][] steps, int landing, int capital)
    {
        this.spec = spec;
        this.span = spec.size().span;
        this.heights = heights;
        this.sea = sea;
        this.owners = owners;
        this.territories = List.copyOf(territories);
        this.steps = steps;
        this.landing = landing;
        this.capital = capital;
    }

    public static WorldPlan of(WorldSpec spec)
    {
        return new Surveyor(spec).survey();
    }

    public WorldSpec spec()
    {
        return spec;
    }

    public int span()
    {
        return span;
    }

    public float height(int x, int z)
    {
        return heights[z * span + x];
    }

    public float sea()
    {
        return sea;
    }

    /** The territory a cell belongs to, {@link #OUTSIDE} past the land's edge. */
    public int owner(int x, int z)
    {
        return x < 0 || z < 0 || x >= span || z >= span ? OUTSIDE : owners[z * span + x];
    }

    public List<Territory> territories()
    {
        return territories;
    }

    public Territory territory(int index)
    {
        return territories.get(index);
    }

    public int size()
    {
        return territories.size();
    }

    /** How many borders lie between two territories. */
    public int steps(int from, int to)
    {
        return steps[from][to];
    }

    public int landing()
    {
        return landing;
    }

    public int capital()
    {
        return capital;
    }

    private static final class Surveyor
    {
        private final WorldSpec        spec;
        private final Land             land;
        private final int              span;
        private final int              count;
        private final SplittableRandom random;
        private final float[]          heights;
        private final boolean[]        inside;
        private final byte[]           owners;
        private final int[]            seats;
        private float                  sea;
        private float                  hillLine;

        private Surveyor(WorldSpec spec)
        {
            this.spec = spec;
            this.land = spec.land();
            this.span = spec.size().span;
            this.count = spec.size().territories;
            this.random = new SplittableRandom(spec.seed() ^ 0xC0A57L);
            this.heights = new float[span * span];
            this.inside = new boolean[span * span];
            this.owners = new byte[span * span];
            this.seats = new int[count];
        }

        private WorldPlan survey()
        {
            shape();
            seat();
            for (int settling = 0; settling < SETTLINGS; settling++)
            {
                grow();
                if (settling < SETTLINGS - 1)
                    recentre();
            }
            var borders = borders();
            var steps = steps(borders);
            var grounds = grounds(borders);
            var rim = rim();
            int landing = landing(borders, grounds, rim);
            int capital = farthest(landing, steps, grounds);
            var sites = sites(steps, grounds, landing, capital);

            var cells = new int[count];
            for (byte owner : owners)
                if (owner != OUTSIDE)
                    cells[owner]++;
            var territories = new ArrayList<Territory>();
            for (int index = 0; index < count; index++)
                territories.add(new Territory(index, seats[index] % span, seats[index] / span, cells[index], grounds[index], sites[index], rim[index],
                        List.copyOf(borders.get(index))));
            return new WorldPlan(spec, heights, sea, owners, territories, steps, landing, capital);
        }

        private void shape()
        {
            long seed = spec.seed();
            float middle = (span - 1) / 2F;
            for (int z = 0; z < span; z++)
            {
                for (int x = 0; x < span; x++)
                {
                    float away = (float) Math.hypot(x - middle, z - middle) / middle;
                    inside[z * span + x] = away < 0.82F + 0.34F * (ShoresNoise.smooth(x / 15F, z / 15F, seed ^ 1) - 0.5F);
                    heights[z * span + x] = 0.55F * ShoresNoise.smooth(x / 27F, z / 27F, seed ^ 2) + 0.3F * ShoresNoise.smooth(x / 13F, z / 13F, seed ^ 3)
                            + 0.15F * ShoresNoise.smooth(x / 5F, z / 5F, seed ^ 4);
                }
            }
            keepReached((int) middle * span + (int) middle);

            var sorted = new float[span * span];
            int held = 0;
            for (int cell = 0; cell < heights.length; cell++)
                if (inside[cell])
                    sorted[held++] = heights[cell];
            Arrays.sort(sorted, 0, held);
            sea = sorted[(int) (land.waterShare * (held - 1))];
            hillLine = sorted[(int) ((1 - land.hillShare) * (held - 1))];
        }

        private void keepReached(int from)
        {
            var reached = new boolean[inside.length];
            var open = new ArrayDeque<Integer>();
            open.add(from);
            reached[from] = true;
            while (!open.isEmpty())
            {
                int cell = open.poll();
                for (int side = 0; side < STEP_X.length; side++)
                {
                    int next = beside(cell, side);
                    if (next >= 0 && inside[next] && !reached[next])
                    {
                        reached[next] = true;
                        open.add(next);
                    }
                }
            }
            System.arraycopy(reached, 0, inside, 0, inside.length);
        }

        private int beside(int cell, int side)
        {
            int x = cell % span + STEP_X[side];
            int z = cell / span + STEP_Z[side];
            return x < 0 || z < 0 || x >= span || z >= span ? -1 : z * span + x;
        }

        /** Mitchell's best candidate, so that no two seats crowd each other. */
        private void seat()
        {
            for (int index = 0; index < count; index++)
            {
                double best = -1;
                for (int tried = 0; tried < CANDIDATES; tried++)
                {
                    int cell;
                    do
                        cell = random.nextInt(inside.length);
                    while (!inside[cell]);
                    double nearest = Double.MAX_VALUE;
                    for (int other = 0; other < index; other++)
                        nearest = Math.min(nearest, away(cell, seats[other]));
                    if (nearest > best)
                    {
                        best = nearest;
                        seats[index] = cell;
                    }
                }
            }
        }

        private double away(int cell, int other)
        {
            return Math.hypot(cell % span - other % span, cell / span - other / span);
        }

        private record Claim(double cost, int cell, byte owner)
        {
        }

        /** Every seat spreads at once, slowed by slopes and shores, so borders come to lie along them and no territory is ever in two pieces. */
        private void grow()
        {
            Arrays.fill(owners, OUTSIDE);
            var open = new PriorityQueue<>(Comparator.comparingDouble(Claim::cost).thenComparingInt(Claim::cell));
            for (int index = 0; index < count; index++)
                open.add(new Claim(0, seats[index], (byte) index));
            while (!open.isEmpty())
            {
                var claim = open.poll();
                if (owners[claim.cell] != OUTSIDE)
                    continue;
                owners[claim.cell] = claim.owner;
                for (int side = 0; side < STEP_X.length; side++)
                {
                    int next = beside(claim.cell, side);
                    if (next < 0 || !inside[next] || owners[next] != OUTSIDE)
                        continue;
                    double cost = 1 + CLIMB_COST * Math.abs(heights[next] - heights[claim.cell]);
                    if (heights[next] < sea != heights[claim.cell] < sea)
                        cost += SHORE_COST;
                    open.add(new Claim(claim.cost + cost, next, claim.owner));
                }
            }
        }

        private void recentre()
        {
            var x = new double[count];
            var z = new double[count];
            var cells = new int[count];
            for (int cell = 0; cell < owners.length; cell++)
            {
                if (owners[cell] == OUTSIDE)
                    continue;
                x[owners[cell]] += cell % span;
                z[owners[cell]] += cell / span;
                cells[owners[cell]]++;
            }
            var nearest = new double[count];
            Arrays.fill(nearest, Double.MAX_VALUE);
            for (int cell = 0; cell < owners.length; cell++)
            {
                int owner = owners[cell];
                if (owner == OUTSIDE)
                    continue;
                double away = Math.hypot(cell % span - x[owner] / cells[owner], cell / span - z[owner] / cells[owner]);
                if (away < nearest[owner])
                {
                    nearest[owner] = away;
                    seats[owner] = cell;
                }
            }
        }

        private List<List<Integer>> borders()
        {
            var touching = new int[count][count];
            for (int cell = 0; cell < owners.length; cell++)
            {
                for (int side = 0; side < STEP_X.length; side += 2)
                {
                    int next = beside(cell, side);
                    if (next < 0 || owners[cell] == OUTSIDE || owners[next] == OUTSIDE || owners[cell] == owners[next])
                        continue;
                    touching[owners[cell]][owners[next]]++;
                    touching[owners[next]][owners[cell]]++;
                }
            }
            var borders = new ArrayList<List<Integer>>();
            for (int index = 0; index < count; index++)
            {
                var near = new ArrayList<Integer>();
                for (int other = 0; other < count; other++)
                    if (touching[index][other] >= LEAST_BORDER)
                        near.add(other);
                borders.add(near);
            }
            joinStragglers(borders, touching);
            return borders;
        }

        /** Borders too short to walk are dropped, but never the one that keeps a territory in reach of the rest. */
        private void joinStragglers(List<List<Integer>> borders, int[][] touching)
        {
            for (var reached = reach(borders, 0); ; reached = reach(borders, 0))
            {
                int from = -1;
                int to = -1;
                for (int index = 0; index < count; index++)
                    for (int other = 0; other < count; other++)
                        if (reached[index] >= 0 && reached[other] < 0 && touching[index][other] > (from < 0 ? 0 : touching[from][to]))
                        {
                            from = index;
                            to = other;
                        }
                if (from < 0)
                    return;
                borders.get(from).add(to);
                borders.get(to).add(from);
            }
        }

        private int[] reach(List<List<Integer>> borders, int from)
        {
            var steps = new int[count];
            Arrays.fill(steps, -1);
            steps[from] = 0;
            var open = new ArrayDeque<Integer>();
            open.add(from);
            while (!open.isEmpty())
            {
                int at = open.poll();
                for (int next : borders.get(at))
                {
                    if (steps[next] >= 0)
                        continue;
                    steps[next] = steps[at] + 1;
                    open.add(next);
                }
            }
            return steps;
        }

        private int[][] steps(List<List<Integer>> borders)
        {
            var steps = new int[count][];
            for (int index = 0; index < count; index++)
                steps[index] = reach(borders, index);
            return steps;
        }

        private double[] share(IntPredicate counted)
        {
            return mean(cell -> counted.test(cell) ? 1 : 0);
        }

        private double[] mean(IntToDoubleFunction measured)
        {
            var sum = new double[count];
            var cells = new int[count];
            for (int cell = 0; cell < owners.length; cell++)
            {
                if (owners[cell] == OUTSIDE)
                    continue;
                sum[owners[cell]] += measured.applyAsDouble(cell);
                cells[owners[cell]]++;
            }
            for (int index = 0; index < count; index++)
                sum[index] /= Math.max(1, cells[index]);
            return sum;
        }

        private boolean[] rim()
        {
            var rim = new boolean[count];
            for (int cell = 0; cell < owners.length; cell++)
            {
                if (owners[cell] == OUTSIDE)
                    continue;
                for (int side = 0; side < STEP_X.length; side++)
                {
                    int next = beside(cell, side);
                    if (next < 0 || !inside[next])
                        rim[owners[cell]] = true;
                }
            }
            return rim;
        }

        private Ground[] grounds(List<List<Integer>> borders)
        {
            var wet = share(cell -> heights[cell] < sea);
            var high = share(cell -> heights[cell] > hillLine);
            var height = mean(cell -> heights[cell]);
            var damp = mean(cell -> ShoresNoise.smooth(cell % span / 19F, cell / span / 19F, spec.seed() ^ 5));
            var rim = rim();

            var grounds = new Ground[count];
            var open = new ArrayList<Integer>();
            for (int index = 0; index < count; index++)
            {
                if (wet[index] > 0.55)
                    grounds[index] = Ground.WATER;
                else if (high[index] > 0.5)
                    grounds[index] = Ground.HILLS;
                else
                    open.add(index);
            }
            for (int index = 0; index < count; index++)
            {
                if (grounds[index] != Ground.HILLS)
                    continue;
                int above = 0;
                for (int near : borders.get(index))
                    if ((grounds[near] == Ground.HILLS || grounds[near] == Ground.PASS) && height[near] > height[index])
                        above++;
                if (above >= 2)
                    grounds[index] = Ground.PASS;
            }
            open.sort(Comparator.comparingDouble(index -> -damp[index]));
            int marshes = (int) Math.round(land.marshShare * count);
            int forests = (int) Math.round(land.treeShare * count);
            for (int place = 0; place < open.size(); place++)
            {
                int index = open.get(place);
                if (place < marshes)
                    grounds[index] = Ground.MARSH;
                else if (place < marshes + forests)
                    grounds[index] = Ground.FOREST;
                else
                    grounds[index] = rim[index] ? Ground.COAST : Ground.PLAIN;
            }
            return grounds;
        }

        private int landing(List<List<Integer>> borders, Ground[] grounds, boolean[] rim)
        {
            var open = new ArrayList<Integer>();
            for (int index = 0; index < count; index++)
                if (rim[index] && grounds[index] == Ground.COAST && dryNeighbours(borders, grounds, index) >= 2)
                    open.add(index);
            for (int index = 0; open.isEmpty() && index < count; index++)
                if (rim[index] && grounds[index] != Ground.WATER && dryNeighbours(borders, grounds, index) >= 1)
                    open.add(index);
            return open.isEmpty() ? 0 : open.get(random.nextInt(open.size()));
        }

        private static int dryNeighbours(List<List<Integer>> borders, Ground[] grounds, int index)
        {
            int dry = 0;
            for (int near : borders.get(index))
                if (grounds[near] != Ground.WATER)
                    dry++;
            return dry;
        }

        private int farthest(int from, int[][] steps, Ground[] grounds)
        {
            int best = from;
            double farthest = -1;
            for (int index = 0; index < count; index++)
            {
                double away = steps[from][index] + away(seats[from], seats[index]) / (2.0 * span);
                if (grounds[index] != Ground.WATER && away > farthest)
                {
                    farthest = away;
                    best = index;
                }
            }
            return best;
        }

        private Site[] sites(int[][] steps, Ground[] grounds, int landing, int capital)
        {
            var sites = new Site[count];
            Arrays.fill(sites, Site.NONE);
            sites[capital] = Site.CAPITAL;
            place(Site.CITY, spec.people().cities(spec.size()), 3, sites, steps, grounds, landing);
            place(Site.SETTLEMENT, spec.people().settlements(spec.size()), 2, sites, steps, grounds, landing);
            return sites;
        }

        private void place(Site site, int wanted, int offLanding, Site[] sites, int[][] steps, Ground[] grounds, int landing)
        {
            for (int placed = 0; placed < wanted; placed++)
            {
                int best = -1;
                double score = 0;
                for (int index = 0; index < count; index++)
                {
                    if (sites[index] != Site.NONE || grounds[index] == Ground.WATER || steps[landing][index] < offLanding)
                        continue;
                    int nearest = Integer.MAX_VALUE;
                    for (int other = 0; other < count; other++)
                        if (sites[other] != Site.NONE)
                            nearest = Math.min(nearest, steps[index][other]);
                    double drawn = nearest + random.nextDouble();
                    if (drawn > score)
                    {
                        score = drawn;
                        best = index;
                    }
                }
                if (best < 0)
                    return;
                sites[best] = site;
            }
        }
    }
}
