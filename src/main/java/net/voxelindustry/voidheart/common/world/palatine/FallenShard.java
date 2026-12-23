package net.voxelindustry.voidheart.common.world.palatine;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.ExecutionException;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * A fallen shard, at most one to a 4096-block tile: a black, starred crystal too large to carry, fallen through a well's roof and lodged in its air,
 * tilted, splinters broken off it. The fragments of the halls it holds in the air round it are no blocks but go round it ({@link ShardDrift}).
 * <p>
 * It is drawn from the key and its well alone, and laid with the well's own carving, before anything else in the cell: every bridge, tier, loft and
 * flight laid after cuts its way through it, so it never takes a way, and a well holding one holds no armillary. Only a well whose crossing spaces leave
 * most of it standing holds one. It keeps in from the well's walls past
 * its tiers' rims, and breaks out through the roof only where nothing stands over it.
 */
public record FallenShard(Volume well, double cx, double cy, double cz, double[] axis, double[] side, double[] other, double half, double radius,
                          double[] facets, boolean pierces, int clear, List<Splinter> splinters)
{
    static final int PITCH = 4096;
    static final double ODDS = 0.7;
    /** The least half width of a well that can hold one. */
    static final int LEAST_HALF = 48;
    /** The least share of its length the spaces crossing its well must leave standing. */
    static final double LEAST_LEFT = 0.7;
    /** How far in from the well's walls it keeps, past the tiers' rims. */
    static final int CLEAR = VolumePlan.RIM + 3;
    /** How far its tip breaks out over the roof, and how far round the break the roof crumbles. */
    static final int PIERCE = 22;
    static final int CRUMBLE = 4;
    /** Where along it the foot breaks off, from its middle, and how steeply across it the break runs. */
    static final double BREAK = -0.82;
    static final double SLANT = 0.14;
    private static final long SALT = 0x66616C6C656E5348L;
    private static final long SHAPE_SALT = 0x7368617264536861L;
    private static final Cache<Long, Optional<Volume>> TILES = CacheBuilder.newBuilder().maximumSize(256).build();
    private static final Cache<Long, Boolean> CLEAR_OVER = CacheBuilder.newBuilder().maximumSize(256).build();
    private static final Cache<Long, FallenShard> SHAPES = CacheBuilder.newBuilder().maximumSize(64).build();

    /** A smaller crystal broken off the shard, from a point inside it outward. */
    record Splinter(double x, double y, double z, double[] axis, double length, double radius)
    {
    }

    /** The well of a tile that holds its shard, or null if the tile holds none. */
    static @Nullable Volume wellOf(long key, int i, int j)
    {
        try
        {
            return TILES.get(key * 31 + PalatineRandom.hash(i, j), () -> Optional.ofNullable(pick(key, i, j))).orElse(null);
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable Volume pick(long key, int i, int j)
    {
        var random = new PalatineRandom(key, SALT, i, j);
        if (!random.chance(ODDS))
            return null;
        int tx = i * PITCH + random.nextInt(PITCH);
        int tz = j * PITCH + random.nextInt(PITCH);
        var wells = new ArrayList<Volume>();
        for (var well : PalatineVolumes.wells(key, i * PITCH, j * PITCH, i * PITCH + PITCH - 1, j * PITCH + PITCH - 1))
        {
            int half = Math.min(well.x1() - well.x0() + 1, well.z1() - well.z0() + 1) / 2;
            if (half >= LEAST_HALF)
                wells.add(well);
        }
        wells.sort(Comparator.comparingDouble(well -> Math.hypot(well.centreX() - tx, well.centreZ() - tz)));
        for (var well : wells)
        {
            if (shaped(key, well).left(key) >= LEAST_LEFT)
                return well;
        }
        return null;
    }

    /** The share of its length no space carved after its well, no lightwell and no rift takes, from every space as scattered. */
    double left(long key)
    {
        int[] in = inside();
        var field = PalatineVolumes.scatter(key, in[0], in[1], in[2], in[3]);
        var over = field.volumes().stream()
                .filter(v -> v.kind() != PalatineVolumes.Kind.TIER && v.order() > well.order()).toList();
        int left = 0;
        int all = 0;
        for (double t = BREAK; t < 0.95; t += 0.02)
        {
            int x = (int) Math.floor(cx + axis[0] * t * half);
            int y = (int) Math.floor(cy + axis[1] * t * half);
            int z = (int) Math.floor(cz + axis[2] * t * half);
            all++;
            if (over.stream().noneMatch(v -> v.holds(x, z) && y >= v.y0() && y <= v.y1())
                    && field.lightwells().stream().noneMatch(l -> l.rect().holds(x, z) && y >= l.lowStorey() * Palatine.STOREY && y < (l.highStorey() + 1) * Palatine.STOREY)
                    && field.rifts().stream().noneMatch(rift -> rift.rect().holds(x, z) && y <= rift.top()))
                left++;
        }
        return (double) left / all;
    }

    /** The shard a well holds, or null if it holds none. */
    static @Nullable FallenShard in(long key, Volume well)
    {
        if (well.kind() != PalatineVolumes.Kind.WELL)
            return null;
        var chosen = wellOf(key, Math.floorDiv(well.centreX(), PITCH), Math.floorDiv(well.centreZ(), PITCH));
        if (chosen == null || !chosen.equals(well))
            return null;
        return shaped(key, well);
    }

    private static FallenShard shaped(long key, Volume well)
    {
        try
        {
            return SHAPES.get(key * 31 + well.hash(), () -> shape(key, well, clearOver(key, well)));
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /** The shards whose wells meet the columns given. */
    static List<FallenShard> near(long key, int minX, int minZ, int maxX, int maxZ)
    {
        var found = new ArrayList<FallenShard>();
        for (int j = Math.floorDiv(minZ - PITCH / 8, PITCH); j <= Math.floorDiv(maxZ + PITCH / 8, PITCH); j++)
        {
            for (int i = Math.floorDiv(minX - PITCH / 8, PITCH); i <= Math.floorDiv(maxX + PITCH / 8, PITCH); i++)
            {
                var well = wellOf(key, i, j);
                if (well != null && well.meets(minX, minZ, maxX, maxZ, 0))
                    found.add(shaped(key, well));
            }
        }
        return found;
    }

    /** Which fallen shard the well over a column holds, by its tile, if it holds one. */
    public static OptionalLong at(long key, int x, int z)
    {
        for (var shard : near(key, x, z, x, z))
        {
            var well = shard.well();
            return OptionalLong.of((long) Math.floorDiv(well.centreX(), PITCH) << 32 | Math.floorDiv(well.centreZ(), PITCH) & 0xFFFFFFFFL);
        }
        return OptionalLong.empty();
    }

    /** Whether nothing stands over the well's roof within reach of the shard's tip, from every space as scattered, so it may break out there. */
    private static boolean clearOver(long key, Volume well)
    {
        try
        {
            return CLEAR_OVER.get(key * 31 + well.hash(), () ->
            {
                int x0 = well.x0() + CLEAR;
                int z0 = well.z0() + CLEAR;
                int x1 = well.x1() - CLEAR;
                int z1 = well.z1() - CLEAR;
                int top = well.roof() + PIERCE + 8;
                for (var v : PalatineVolumes.scatter(key, x0, z0, x1, z1).volumes())
                {
                    if (!v.equals(well) && v.x0() - PalatineVolumes.WALL <= x1 && v.x1() + PalatineVolumes.WALL >= x0 && v.z0() - PalatineVolumes.WALL <= z1
                            && v.z1() + PalatineVolumes.WALL >= z0 && v.shellBottom() <= top && v.roof() > well.roof())
                        return false;
                }
                return true;
            });
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static FallenShard shape(long key, Volume well, boolean pierces)
    {
        var random = new PalatineRandom(key, SHAPE_SALT, well.hash());
        int halfWidth = Math.min(well.x1() - well.x0() + 1, well.z1() - well.z0() + 1) / 2;
        double usable = halfWidth - CLEAR;
        double radius = Math.max(6, Math.min(10, usable * 0.24));
        double half = random.between(60, 80);
        double sinMax = Math.min(Math.sin(Math.toRadians(30)), (usable - 3 - radius) / half);
        double tilt = Math.asin(Math.max(0.05, sinMax)) * (0.6 + 0.4 * unit(random));
        double bearing = unit(random) * Math.PI * 2;
        double[] axis = { Math.sin(tilt) * Math.cos(bearing), Math.cos(tilt), Math.sin(tilt) * Math.sin(bearing) };
        double[] side = normalize(cross(axis, new double[] { -Math.sin(bearing), 0, Math.cos(bearing) }));
        double spin = unit(random) * Math.PI / 3;
        side = rotate(side, axis, spin);
        double[] other = cross(axis, side);
        double[] facets = new double[3];
        for (int k = 0; k < 3; k++)
            facets[k] = 0.68 + 0.45 * unit(random);
        // Its middle over the well's, its tip over the roof or under it
        double tip = pierces ? well.roof() + PIERCE : well.y1() - 6;
        double cx = (well.x0() + well.x1() + 1) / 2.0;
        double cz = (well.z0() + well.z1() + 1) / 2.0;
        double cy = tip - axis[1] * half;

        var splinters = new ArrayList<Splinter>();
        int count = random.between(2, 4);
        for (int n = 0; n < count; n++)
        {
            double t = -0.4 + 0.75 * unit(random);
            double around = unit(random) * Math.PI * 2;
            double[] out = add(scale(side, Math.cos(around)), scale(other, Math.sin(around)));
            double lean = Math.toRadians(30 + 25 * unit(random));
            double[] dir = normalize(add(scale(axis, Math.cos(lean) * (n % 2 == 0 ? 1 : -1)), scale(out, Math.sin(lean))));
            double r = radius * (0.3 + 0.15 * unit(random));
            double length = 14 + 14 * unit(random);
            splinters.add(new Splinter(cx + axis[0] * t * half + out[0] * radius * 0.4, cy + axis[1] * t * half, cz + axis[2] * t * half + out[2] * radius * 0.4,
                    dir, length, r));
        }

        return new FallenShard(well, cx, cy, cz, axis, side, other, half, radius, facets, pierces, CLEAR, List.copyOf(splinters));
    }

    /** The tip's height, over the roof when it breaks out. */
    int tip()
    {
        return (int) Math.floor(cy + axis[1] * half);
    }

    /** The shard's radius at a share along it from its middle, -1 its foot and 1 its tip: pointed at the tip, broken off blunter at its foot. */
    double radiusAt(double t)
    {
        if (t > 1 || t < -1)
            return 0;
        return t >= 0 ? radius * Math.min(1, (1 - t) / 0.55) : radius * Math.min(1, (1 + t) / 0.12);
    }

    /** Whether a point lies inside the shard itself. */
    boolean holds(double x, double y, double z)
    {
        double qx = x - cx;
        double qy = y - cy;
        double qz = z - cz;
        double along = qx * axis[0] + qy * axis[1] + qz * axis[2];
        double r = radiusAt(along / half);
        if (r <= 0)
            return false;
        double u = qx * side[0] + qy * side[1] + qz * side[2];
        double w = qx * other[0] + qy * other[1] + qz * other[2];
        // Broken off at its foot on a slant
        if (along / half < BREAK + SLANT * u / radius)
            return false;
        return hexagon(u, w, facets) <= r;
    }

    /** A hexagon's distance with its faces at different reaches, so its facets read uneven. */
    private static double hexagon(double u, double w, double[] facets)
    {
        double d = Math.abs(u) / facets[0];
        d = Math.max(d, Math.abs(u * 0.5 + w * 0.866) / facets[1]);
        return Math.max(d, Math.abs(u * 0.5 - w * 0.866) / facets[2]);
    }

    private static boolean inSplinter(Splinter s, double x, double y, double z)
    {
        double qx = x - s.x();
        double qy = y - s.y();
        double qz = z - s.z();
        double along = qx * s.axis()[0] + qy * s.axis()[1] + qz * s.axis()[2];
        if (along < 0 || along > s.length())
            return false;
        double r = s.radius() * Math.min(1, (s.length() - along) / (s.length() * 0.5));
        double px = qx - s.axis()[0] * along;
        double py = qy - s.axis()[1] * along;
        double pz = qz - s.axis()[2] * along;
        return Math.max(Math.abs(px), Math.max(Math.abs(py), Math.abs(pz))) <= r;
    }

    /** The well's clear air, which nothing of it leaves under the roof: {x0, z0, x1, z1}. */
    int[] inside()
    {
        return new int[] { well.x0() + clear, well.z0() + clear, well.x1() - clear, well.z1() - clear };
    }

    /**
     * Lays the shard, its splinters and, where it breaks out, the crumbled hole in the roof, as columns, keeping inside the
     * well's clear air under its roof and over it.
     */
    void lay(List<PlanBox> out, int minX, int minZ, int maxX, int maxZ)
    {
        int[] in = inside();
        int x0 = Math.max(in[0], minX);
        int z0 = Math.max(in[1], minZ);
        int x1 = Math.min(in[2], maxX);
        int z1 = Math.min(in[3], maxZ);
        if (x0 > x1 || z0 > z1)
            return;
        int top = pierces ? tip() + 2 : well.y1();
        int roofLow = well.y1() + 1;
        int roofHigh = well.roof();
        // Each part's bounds, {x0, y0, z0, x1, y1, z1}: the shard and its crumbling, then its splinters
        var parts = new ArrayList<int[]>();
        double reachX = Math.abs(axis[0]) * half + radius + CRUMBLE + 2;
        double reachY = Math.abs(axis[1]) * half + radius + 2;
        double reachZ = Math.abs(axis[2]) * half + radius + CRUMBLE + 2;
        parts.add(bounds(cx, cy, cz, reachX, reachY, reachZ));
        for (var s : splinters)
        {
            double ex = s.x() + s.axis()[0] * s.length();
            double ey = s.y() + s.axis()[1] * s.length();
            double ez = s.z() + s.axis()[2] * s.length();
            parts.add(new int[] { (int) Math.floor(Math.min(s.x(), ex) - s.radius() - 1), (int) Math.floor(Math.min(s.y(), ey) - s.radius() - 1),
                    (int) Math.floor(Math.min(s.z(), ez) - s.radius() - 1), (int) Math.ceil(Math.max(s.x(), ex) + s.radius() + 1),
                    (int) Math.ceil(Math.max(s.y(), ey) + s.radius() + 1), (int) Math.ceil(Math.max(s.z(), ez) + s.radius() + 1) });
        }
        var touching = new ArrayList<Integer>();
        for (int x = x0; x <= x1; x++)
        {
            for (int z = z0; z <= z1; z++)
            {
                touching.clear();
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                for (int k = 0; k < parts.size(); k++)
                {
                    int[] b = parts.get(k);
                    if (x < b[0] || x > b[3] || z < b[2] || z > b[5])
                        continue;
                    touching.add(k);
                    low = Math.min(low, b[1]);
                    high = Math.max(high, b[4]);
                }
                if (touching.isEmpty())
                    continue;
                high = Math.min(high, top);
                PalatineMaterial run = null;
                int runFrom = 0;
                for (int y = low; y <= high + 1; y++)
                {
                    var material = y > high ? null : at(touching, x + 0.5, y + 0.5, z + 0.5, y >= roofLow && y <= roofHigh);
                    if (material != run)
                    {
                        if (run != null)
                            out.add(PlanBox.of(x, runFrom, z, x, y - 1, z, run));
                        run = material;
                        runFrom = y;
                    }
                }
            }
        }
    }

    private static int[] bounds(double x, double y, double z, double rx, double ry, double rz)
    {
        return new int[] { (int) Math.floor(x - rx), (int) Math.floor(y - ry), (int) Math.floor(z - rz), (int) Math.ceil(x + rx), (int) Math.ceil(y + ry),
                (int) Math.ceil(z + rz) };
    }

    /** What stands at a point among the parts whose bounds hold its column: the shard, a splinter, the crumbled roof's air, or nothing. */
    private @Nullable PalatineMaterial at(List<Integer> touching, double x, double y, double z, boolean inRoof)
    {
        for (int k : touching)
        {
            if (k == 0 ? holds(x, y, z) : inSplinter(splinters.get(k - 1), x, y, z))
                return SHARD;
        }
        if (inRoof)
            return pierces && touching.get(0) == 0 && crumbled(x, y, z) ? AIR : null;
        return null;
    }

    /** Whether the roof is broken there, round where the shard passes through it, raggedly. */
    private boolean crumbled(double x, double y, double z)
    {
        double qx = x - cx;
        double qy = y - cy;
        double qz = z - cz;
        double along = qx * axis[0] + qy * axis[1] + qz * axis[2];
        double px = qx - axis[0] * along;
        double py = qy - axis[1] * along;
        double pz = qz - axis[2] * along;
        double distance = Math.sqrt(px * px + py * py + pz * pz);
        double angle = Math.atan2(pz, px);
        double ragged = CRUMBLE * (0.6 + 0.4 * Math.sin(angle * 5 + cx) + 0.3 * Math.sin(angle * 11 + cz));
        return distance <= radiusAt(along / half) + ragged;
    }

    private static double unit(PalatineRandom random)
    {
        return PalatineRandom.unit(random.nextLong());
    }

    private static double[] cross(double[] a, double[] b)
    {
        return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    private static double[] normalize(double[] a)
    {
        double length = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        if (length < 1e-9)
            return new double[] { 1, 0, 0 };
        return new double[] { a[0] / length, a[1] / length, a[2] / length };
    }

    private static double[] add(double[] a, double[] b)
    {
        return new double[] { a[0] + b[0], a[1] + b[1], a[2] + b[2] };
    }

    private static double[] scale(double[] a, double s)
    {
        return new double[] { a[0] * s, a[1] * s, a[2] * s };
    }

    /** A vector turned about a unit axis. */
    private static double[] rotate(double[] v, double[] k, double angle)
    {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double[] kv = cross(k, v);
        double dot = k[0] * v[0] + k[1] * v[1] + k[2] * v[2];
        return new double[] { v[0] * cos + kv[0] * sin + k[0] * dot * (1 - cos), v[1] * cos + kv[1] * sin + k[1] * dot * (1 - cos),
                v[2] * cos + kv[2] * sin + k[2] * dot * (1 - cos) };
    }
}
