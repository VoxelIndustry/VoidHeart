package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * The fragments of the halls a fallen shard holds in the air round it, going slowly round it on rings square to its own length, all one way, each
 * turning over as it goes. One whose ring crosses a bridge, a loft or the crystal swings to and fro along the widest stretch of it that is free
 * instead, so none ever passes through anything standing. They are no blocks: worked out from the key and the time alone, every client draws the same.
 */
public final class ShardDrift
{
    static final int FRAGMENTS = 44;
    /** Blocks a second a fragment goes along its ring, at the least and the most. */
    static final double SLOWEST = 0.35;
    static final double FASTEST = 0.8;
    /** Seconds a fragment takes to turn over once, at the least. */
    private static final double TUMBLE = 50;
    /** A ring is looked at from this many places round it. */
    private static final int STEPS = 72;
    /** The least stretch of a ring worth swinging along, in steps. */
    private static final int LEAST_SWING = 9;
    private static final int TRIES = 10;
    /** How far a fragment keeps from anything standing, and from the next one's ring. */
    private static final double KEEP = 1;
    private static final long SALT = 0x6472696674536861L;
    private static final PalatineMaterial[] DEBRIS = { STONE, STONE, STONE, STONE, DECK, DECK, METAL, METAL, CARVED_DARK, GLYPH, LIGHT };

    /**
     * A fragment and its ring.
     *
     * @param middle  the ring's middle, on the shard's own line
     * @param side    a way across the ring, and {@code other} the way across it square to that
     * @param from    where on the ring it starts, or the middle of the stretch it swings along, in radians
     * @param swing   how far to either side of {@code from} it swings, in radians, or 0 if it goes all the way round
     * @param speed   radians a second it goes, at its fastest where it swings; below 0 the other way
     * @param spin    the axis it turns over about, and {@code turning} the radians a second it does
     * @param size    how many blocks wide, high and deep it is
     * @param shape   what its broken edges are drawn from
     */
    public record Fragment(double[] middle, double[] side, double[] other, double radius, double from, double swing, double speed, double[] spin, double turning,
                           double turned, int[] size, PalatineMaterial material, long shape)
    {
        /** Where its middle is at a time: {x, y, z}. */
        public double[] at(double seconds)
        {
            return on(swing == 0 ? from + speed * seconds : from + swing * Math.sin(speed / swing * seconds + turned));
        }

        double[] on(double angle)
        {
            double cos = Math.cos(angle) * radius;
            double sin = Math.sin(angle) * radius;
            return new double[] { middle[0] + side[0] * cos + other[0] * sin, middle[1] + side[1] * cos + other[1] * sin, middle[2] + side[2] * cos + other[2] * sin };
        }

        /** How far it has turned over at a time, in radians. */
        public double turn(double seconds)
        {
            return (turned + turning * seconds) % (Math.PI * 2);
        }

        /** Whether a block of it is still there, its corners broken off here and there. */
        public boolean holds(int i, int j, int k)
        {
            if (i < 0 || j < 0 || k < 0 || i >= size[0] || j >= size[1] || k >= size[2])
                return false;
            boolean corner = (i == 0 || i == size[0] - 1) && (k == 0 || k == size[2] - 1);
            return !corner || PalatineRandom.unit(PalatineRandom.hash(shape, i, j, k)) < 0.45;
        }

        /** How far its furthest corner lies from its middle. */
        double reach()
        {
            return Math.sqrt(size[0] * size[0] + size[1] * size[1] + size[2] * size[2]) / 2;
        }
    }

    /** What a shard holds round it, and the block of its crystal nearest its middle that no way cuts through. */
    public record Held(double x, double y, double z, List<Fragment> fragments)
    {
    }

    /** What stands at a place, for the rings to keep clear of. */
    @FunctionalInterface
    interface Standing
    {
        boolean at(int x, int y, int z);
    }

    /** The well's air round a shard as the cells lay it, and the block of its crystal left standing nearest its middle. */
    private record Round(Standing standing, double[] crystal)
    {
    }

    private ShardDrift()
    {
    }

    /** What the shards whose wells lie within reach of a place on x and z hold. Plans the cells round each, so not for a frame or a tick to wait on. */
    public static List<Held> near(long key, int x, int z, int reach)
    {
        var held = new ArrayList<Held>();
        for (var shard : FallenShard.near(key, x - reach, z - reach, x + reach, z + reach))
            held.add(held(key, shard));
        return held;
    }

    static Held held(long key, FallenShard shard)
    {
        var round = round(key, shard);
        return new Held(round.crystal()[0], round.crystal()[1], round.crystal()[2], of(key, shard, round.standing()));
    }

    static List<Fragment> of(long key, FallenShard shard)
    {
        return of(key, shard, round(key, shard).standing());
    }

    static List<Fragment> of(long key, FallenShard shard, Standing standing)
    {
        var random = new PalatineRandom(key, SALT, shard.well().hash());
        double way = random.chance(0.5) ? 1 : -1;
        double usable = Math.min(shard.well().x1() - shard.well().x0() + 1, shard.well().z1() - shard.well().z0() + 1) / 2.0 - FallenShard.CLEAR;
        double wellX = (shard.well().x0() + shard.well().x1() + 1) / 2.0;
        double wellZ = (shard.well().z0() + shard.well().z1() + 1) / 2.0;
        var found = new ArrayList<Fragment>();
        for (int n = 0; n < FRAGMENTS; n++)
        {
            int[] size = { random.between(3, 8), random.between(1, 2), random.between(2, 6) };
            var material = DEBRIS[random.nextInt(DEBRIS.length)];
            double[] spin = unitVector(random);
            double turning = Math.PI * 2 / (TUMBLE * (1 + 2 * unit(random))) * (random.chance(0.5) ? 1 : -1);
            double turned = unit(random) * Math.PI * 2;
            double along = SLOWEST + (FASTEST - SLOWEST) * unit(random);
            long shape = random.nextLong();
            Fragment best = null;
            for (int t = 0; t < TRIES; t++)
            {
                double share = -0.85 + 1.75 * unit(random);
                double out = unit(random);
                double from = unit(random) * Math.PI * 2;
                double[] middle = { shard.cx() + shard.axis()[0] * share * shard.half(), shard.cy() + shard.axis()[1] * share * shard.half(),
                        shard.cz() + shard.axis()[2] * share * shard.half() };
                double reach = Math.sqrt(size[0] * size[0] + size[1] * size[1] + size[2] * size[2]) / 2 + KEEP;
                double least = shard.radiusAt(share) * 1.2 + reach;
                double most = usable - Math.max(Math.abs(middle[0] - wellX), Math.abs(middle[2] - wellZ)) - reach;
                if (most < least)
                    continue;
                double radius = least + (most - least) * Math.sqrt(out);
                var ring = new Fragment(middle, shard.side(), shard.other(), radius, from, 0, way * along / radius, spin, turning, turned, size, material, shape);
                if (meetsAnother(found, ring, shard.axis()))
                    continue;
                var fitted = fit(ring, reach, standing);
                if (fitted == null)
                    continue;
                if (best == null || fitted.swing() == 0 || fitted.swing() > best.swing())
                    best = fitted;
                if (fitted.swing() == 0)
                    break;
            }
            if (best != null)
                found.add(best);
        }
        return List.copyOf(found);
    }

    /** Whether a ring runs near enough another's for their fragments to touch. */
    private static boolean meetsAnother(List<Fragment> found, Fragment ring, double[] axis)
    {
        for (var other : found)
        {
            double up = 0;
            for (int k = 0; k < 3; k++)
                up += (other.middle()[k] - ring.middle()[k]) * axis[k];
            if (Math.hypot(up, other.radius() - ring.radius()) < other.reach() + ring.reach() + KEEP)
                return true;
        }
        return false;
    }

    /** A ring as it can be gone round: wholly, along its widest free stretch, or null if it has none worth it. */
    private static Fragment fit(Fragment ring, double reach, Standing standing)
    {
        var free = new boolean[STEPS];
        int count = 0;
        for (int s = 0; s < STEPS; s++)
        {
            free[s] = clear(ring.on(s * Math.PI * 2 / STEPS), reach, standing);
            if (free[s])
                count++;
        }
        if (count == STEPS)
            return ring;
        int bestStart = 0;
        int bestLength = 0;
        int length = 0;
        for (int s = 0; s < STEPS * 2; s++)
        {
            length = free[s % STEPS] ? length + 1 : 0;
            if (length > bestLength)
            {
                bestLength = length;
                bestStart = s - length + 1;
            }
        }
        if (bestLength < LEAST_SWING)
            return null;
        double half = (bestLength - 1) / 2.0;
        double step = Math.PI * 2 / STEPS;
        return new Fragment(ring.middle(), ring.side(), ring.other(), ring.radius(), (bestStart + half) * step, half * step, ring.speed(), ring.spin(), ring.turning(),
                ring.turned(), ring.size(), ring.material(), ring.shape());
    }

    private static boolean clear(double[] at, double reach, Standing standing)
    {
        int r = (int) Math.ceil(reach);
        for (int dy = -r; dy <= r; dy++)
        {
            for (int dz = -r; dz <= r; dz++)
            {
                for (int dx = -r; dx <= r; dx++)
                {
                    if (dx * dx + dy * dy + dz * dz <= reach * reach
                            && standing.at((int) Math.floor(at[0] + dx), (int) Math.floor(at[1] + dy), (int) Math.floor(at[2] + dz)))
                        return false;
                }
            }
        }
        return true;
    }

    /** What the cells round a shard lay in its well's clear air, from the foot of its crystal to the roof, and everything outside that counted as standing. */
    private static Round round(long key, FallenShard shard)
    {
        int[] in = shard.inside();
        int width = in[2] - in[0] + 1;
        int depth = in[3] - in[1] + 1;
        int low = Math.max(Palatine.MIN_Y, (int) Math.floor(shard.cy() - shard.half()) - 32);
        int high = shard.well().y1();
        var filled = new BitSet(width * depth * (high - low + 1));
        var column = new byte[16 * 16 * Palatine.HEIGHT];
        var cells = new java.util.HashMap<NodePos, CellPlan>();
        double[] crystal = { shard.cx(), shard.cy(), shard.cz() };
        double nearest = Double.MAX_VALUE;
        for (int cz = in[1] >> 4; cz <= in[3] >> 4; cz++)
        {
            for (int cx = in[0] >> 4; cx <= in[2] >> 4; cx++)
            {
                // Planned here, as the horizon's cells are, so as not to push out the ones the server is writing
                cells.computeIfAbsent(NodePos.containing(cx << 4, cz << 4), node -> VolumePlan.cell(key, node)).paintChunk(cx << 4, cz << 4, column);
                for (int y = low; y <= high; y++)
                {
                    for (int z = Math.max(in[1], cz << 4); z <= Math.min(in[3], (cz << 4) + 15); z++)
                    {
                        for (int x = Math.max(in[0], cx << 4); x <= Math.min(in[2], (cx << 4) + 15); x++)
                        {
                            byte material = column[CellPlan.index(x & 15, y, z & 15)];
                            if (material == (byte) AIR.ordinal())
                                continue;
                            filled.set(((y - low) * depth + z - in[1]) * width + x - in[0]);
                            if (material != (byte) SHARD.ordinal())
                                continue;
                            double dx = x + 0.5 - shard.cx();
                            double dy = y + 0.5 - shard.cy();
                            double dz = z + 0.5 - shard.cz();
                            double off = dx * dx + dy * dy + dz * dz;
                            if (off < nearest)
                            {
                                nearest = off;
                                crystal = new double[] { x + 0.5, y + 0.5, z + 0.5 };
                            }
                        }
                    }
                }
            }
        }
        return new Round((x, y, z) -> x < in[0] || x > in[2] || z < in[1] || z > in[3] || y < low || y > high
                || filled.get(((y - low) * depth + z - in[1]) * width + x - in[0]), crystal);
    }

    private static double unit(PalatineRandom random)
    {
        return PalatineRandom.unit(random.nextLong());
    }

    private static double[] unitVector(PalatineRandom random)
    {
        double up = unit(random) * 2 - 1;
        double around = unit(random) * Math.PI * 2;
        double flat = Math.sqrt(1 - up * up);
        return new double[] { flat * Math.cos(around), up, flat * Math.sin(around) };
    }
}
