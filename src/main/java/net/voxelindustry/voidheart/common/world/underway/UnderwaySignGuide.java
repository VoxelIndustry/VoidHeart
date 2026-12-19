package net.voxelindustry.voidheart.common.world.underway;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayWayfinding.Lead;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Which way each arrow sign under a district points: along its wall, to the side whose walk to the way out is shorter. The district is drawn whole with
 * its own chasms, and the walk measured back from where the way leaves it, down every stair and through every door, so a sign never points into a dead end.
 * <p>
 * The way out is its sector's ({@link UnderwayWayfinding#wayOut}): a face of the district, the mouth of a hub's gallery to its atelier or, past a shut gate,
 * the gate itself. Planned once per district and kept, since drawing a district whole is slow.
 */
public final class UnderwaySignGuide
{
    /** Neither way is shorter, or the sign stands where the way out can't be walked to. */
    public static final int POINT_NONE = 0;
    public static final int POINT_LEFT = 1;
    public static final int POINT_RIGHT = 2;
    /** How far along its wall a sign looks to tell the two ways apart. */
    private static final int LOOK_ALONG = 4;
    private static final int CACHE_SIZE = 64;
    private static final int[][] STEPS = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    /** What a sign shows: which way its arrow points and where it leads. */
    public record Sign(int point, Lead lead)
    {
        public static final Sign BLANK = new Sign(POINT_NONE, Lead.NONE);
    }

    private record Key(long seed, DistrictPos pos)
    {
    }

    private static final Cache<Key, Map<Long, Sign>> SIGNS = CacheBuilder.newBuilder().maximumSize(CACHE_SIZE).build();

    private UnderwaySignGuide()
    {
    }

    public static void clear()
    {
        SIGNS.invalidateAll();
    }

    /** @return what the arrow sign written there shows, blank when no sign of the plan stands there */
    public static Sign at(long seed, int x, int y, int z)
    {
        var pos = DistrictPos.at(x, z);
        try
        {
            return SIGNS.get(new Key(seed, pos), () -> plan(seed, pos)).getOrDefault(pack(x, y, z), Sign.BLANK);
        } catch (ExecutionException e)
        {
            throw new IllegalStateException("Could not point the signs under " + pos, e);
        }
    }

    static long pack(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (y & 0xFFF);
    }

    /** @return every arrow sign drawn in a district's square of the lattice, with its chasms to the east and south, and what it shows */
    static Map<Long, Sign> plan(long seed, DistrictPos pos)
    {
        var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
        canvas.reset(pos.originX(), pos.originZ());
        UnderwayPlans.paint(seed, canvas);
        return plan(seed, pos, canvas);
    }

    static Map<Long, Sign> plan(long seed, DistrictPos pos, UnderwayCanvas canvas)
    {
        var signs = new HashMap<Long, Sign>();
        int width = canvas.width, depth = canvas.depth, height = UnderwayLevels.HEIGHT;
        var way = UnderwayWayfinding.wayOut(seed, pos);
        boolean any = false;
        for (int y = UnderwayLevels.MIN_Y; y <= UnderwayLevels.TOP_Y && !any; y++)
            for (int z = canvas.minZ(); z <= canvas.maxZ() && !any; z++)
                for (int x = canvas.minX(); x <= canvas.maxX() && !any; x++)
                    any = canvas.propAt(x, y, z) == UnderwayProp.ARROW_SIGN;
        if (!any || way.lead() == Lead.NONE)
            return signs;

        // The gallery's first leg leaves the atrium's wall straight out, along z
        var first = way.lead() == Lead.ATELIER ? AtelierGallery.legs(Ateliers.ofHub(seed, pos)).getFirst() : null;
        short[] distance = new short[width * depth * height];
        java.util.Arrays.fill(distance, (short) -1);
        int[] queue = new int[distance.length];
        int head = 0, tail = 0;
        for (int y = UnderwayLevels.MIN_Y; y <= UnderwayLevels.TOP_Y; y++)
        {
            for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
            {
                for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                {
                    if (isWayOut(pos, way, first, canvas, x, y, z))
                    {
                        int index = index(canvas, x, y, z);
                        distance[index] = 0;
                        queue[tail++] = index;
                    }
                }
            }
        }
        while (head < tail)
        {
            int index = queue[head++];
            int x = index % width + canvas.minX();
            int z = index / width % depth + canvas.minZ();
            int y = index / (width * depth) + UnderwayLevels.MIN_Y;
            for (var step : STEPS)
            {
                int nx = x + step[0], ny = y + step[1], nz = z + step[2];
                if (nx < canvas.minX() || nx > canvas.maxX() || nz < canvas.minZ() || nz > canvas.maxZ() || ny < UnderwayLevels.MIN_Y || ny > UnderwayLevels.TOP_Y)
                    continue;
                int next = index(canvas, nx, ny, nz);
                if (distance[next] >= 0 || !isWalked(canvas.get(nx, ny, nz)))
                    continue;
                distance[next] = (short) Math.min(Short.MAX_VALUE, distance[index] + 1);
                queue[tail++] = next;
            }
        }

        for (int y = UnderwayLevels.MIN_Y; y <= UnderwayLevels.TOP_Y; y++)
        {
            for (int z = canvas.minZ(); z <= canvas.maxZ(); z++)
            {
                for (int x = canvas.minX(); x <= canvas.maxX(); x++)
                {
                    if (canvas.propAt(x, y, z) != UnderwayProp.ARROW_SIGN)
                        continue;
                    int point = point(canvas, distance, x, y, z, canvas.propFacing(x, y, z));
                    signs.put(pack(x, y, z), point == POINT_NONE ? Sign.BLANK : new Sign(point, way.lead()));
                }
            }
        }
        return signs;
    }

    /** @return the side, as someone reading it sees it, whose walk out is shorter */
    static int point(UnderwayCanvas canvas, short[] distance, int x, int y, int z, int facing)
    {
        // Read from in front, so the reader's right is a quarter turn anticlockwise of the way the sign faces
        int right = Math.floorMod(facing - 1, Compass.COUNT);
        int left = Compass.opposite(right);
        for (int along = 1; along <= LOOK_ALONG; along++)
        {
            int toRight = distanceAt(canvas, distance, x + Compass.dx(right) * along, y, z + Compass.dz(right) * along);
            int toLeft = distanceAt(canvas, distance, x + Compass.dx(left) * along, y, z + Compass.dz(left) * along);
            if (toRight < 0 && toLeft < 0)
                return POINT_NONE;
            if (toLeft < 0 || toRight >= 0 && toRight < toLeft)
                return POINT_RIGHT;
            if (toRight < 0 || toLeft < toRight)
                return POINT_LEFT;
        }
        return POINT_NONE;
    }

    private static int distanceAt(UnderwayCanvas canvas, short[] distance, int x, int y, int z)
    {
        if (x < canvas.minX() || x > canvas.maxX() || z < canvas.minZ() || z > canvas.maxZ())
            return -1;
        return distance[index(canvas, x, y, z)];
    }

    private static int index(UnderwayCanvas canvas, int x, int y, int z)
    {
        return ((y - UnderwayLevels.MIN_Y) * canvas.depth + (z - canvas.minZ())) * canvas.width + (x - canvas.minX());
    }

    /** @return whether a player walks through it: air, water, doors and rails as {@link UnderwayMaterial#isOpen}, and stairs */
    static boolean isWalked(UnderwayMaterial material)
    {
        return material.isOpen() || material == UnderwayMaterial.STAIRS_NORTH || material == UnderwayMaterial.STAIRS_EAST || material == UnderwayMaterial.STAIRS_SOUTH
               || material == UnderwayMaterial.STAIRS_WEST;
    }

    private static boolean isWayOut(DistrictPos pos, UnderwayWayfinding.Way way, AtelierGallery.@org.jspecify.annotations.Nullable Leg first, UnderwayCanvas canvas, int x, int y,
                                    int z)
    {
        var material = canvas.get(x, y, z);
        if (first != null)
        {
            return isWalked(material) && Math.abs(x - first.x0()) <= AtelierGallery.WIDTH / 2 && z == first.z0();
        }
        // A shut sector's way ends at the gate in the chasm ahead, when that chasm is this district's own
        if (material == UnderwayMaterial.GATE && way.lead() == Lead.SHUT)
            return way.direction() == Compass.EAST && x >= pos.originX() + DistrictPos.SIZE || way.direction() == Compass.SOUTH && z >= pos.originZ() + DistrictPos.SIZE;
        if (!isWalked(material))
            return false;
        return switch (way.direction())
        {
            case Compass.NORTH -> z == canvas.minZ();
            case Compass.SOUTH -> z == canvas.maxZ();
            case Compass.WEST -> x == canvas.minX();
            case Compass.EAST -> x == canvas.maxX();
            default -> false;
        };
    }
}
