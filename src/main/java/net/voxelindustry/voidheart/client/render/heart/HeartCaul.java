package net.voxelindustry.voidheart.client.render.heart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Random;

import static net.voxelindustry.voidheart.client.render.heart.HeartShape.SIZE;

/**
 * The skin the Skin of the Void grows over the pocket heart: one hull over the heart, its ribs, the twin and the vein between them, standing a pixel out
 * from all of them and stretched across the gaps between, as a caul would be. It is the closing of what it covers, grown out by {@value #GROW} pixels and
 * shrunk back by one less, so it fills hollows narrower than that and never touches what is inside; the floor counts as covered, so the skin meets it
 * rather than curling under. Built in whole pixels of the first heart's grid, which run past its block toward the twin, and drawn only where the hull meets
 * the open air, with nothing on the floor itself. What it covers casts down onto the floor first, so the skin falls to the floor around it like a tent.
 * <p>
 * Each face pixel knows how far it lies from the middle of the bridge, where the skin starts to grow, and a few chosen ones hold the stars caught in it.
 */
public final class HeartCaul
{
    /** How far out the skin is first grown, so it closes over hollows up to about twice this wide before it is drawn back to a pixel out. */
    private static final int GROW  = 3;
    private static final int PAD   = GROW + 1;
    private static final int STARS = 6;
    /** Stars keep at least this many pixels apart, so they read as caught here and there rather than in a clump. */
    private static final int STAR_SPACING = 5;

    /**
     * @param face   one pixel of the skin's surface, in the first heart's pixels
     * @param spread how far it lies from where the skin starts, in pixels
     */
    public record Pixel(HeartShape.Face face, int spread)
    {
    }

    /**
     * @param pixels every pixel of the surface, for drawing it while it grows
     * @param merged the whole surface merged into rectangles that never cross a 16 pixel tile of the texture, for drawing it grown
     * @param reach  the spread of its furthest pixel
     * @param stars  the pixels that hold its stars
     * @param hull   which pixels it covers, indexed from {@code origin}
     */
    public record Caul(List<Pixel> pixels, List<HeartShape.Face> merged, int reach, List<Pixel> stars, boolean[][][] hull, int[] origin)
    {
        public boolean covers(int x, int y, int z)
        {
            int gx = x - origin[0], gy = y - origin[1], gz = z - origin[2];
            return gx >= 0 && gy >= 0 && gz >= 0 && gx < hull.length && gy < hull[0].length && gz < hull[0][0].length && hull[gx][gy][gz];
        }
    }

    private HeartCaul()
    {
    }

    /**
     * @param heart      the first heart's flesh
     * @param bone       its ribs
     * @param twin       the twin in its own grid, set {@code twinOffset} pixels aside
     * @param bridge     the vein's pixels from the first heart to the twin, in the first heart's grid
     * @param seed       picks where its stars are caught
     */
    public static Caul build(boolean[][][] heart, boolean[][][] bone, boolean[][][] twin, int twinOffset, List<int[]> bridge, int seed)
    {
        int minX = Math.min(0, twinOffset) - PAD, maxX = Math.max(SIZE, twinOffset + SIZE) + PAD;
        int minZ = -PAD, maxZ = SIZE + PAD;
        int sizeX = maxX - minX, sizeY = SIZE + PAD, sizeZ = maxZ - minZ;
        int[] origin = { minX, 0, minZ };

        var covered = new boolean[sizeX][sizeY][sizeZ];
        for (int x = 0; x < SIZE; x++)
        {
            for (int y = 0; y < SIZE; y++)
            {
                for (int z = 0; z < SIZE; z++)
                {
                    if (heart[x][y][z] || bone[x][y][z])
                        covered[x - minX][y][z - minZ] = true;
                    if (twin[x][y][z])
                        covered[x + twinOffset - minX][y][z - minZ] = true;
                }
            }
        }
        for (var pixel : bridge)
        {
            int gx = pixel[0] - minX, gz = pixel[2] - minZ;
            if (gx >= 0 && gx < sizeX && pixel[1] >= 0 && pixel[1] < sizeY && gz >= 0 && gz < sizeZ)
                covered[gx][pixel[1]][gz] = true;
        }

        // What it covers casts down onto the floor, so the skin comes down to it as a tent would rather than floating under the heart
        for (int x = 0; x < sizeX; x++)
        {
            for (int z = 0; z < sizeZ; z++)
            {
                for (int y = 1; y < sizeY && !covered[x][0][z]; y++)
                    covered[x][0][z] = covered[x][y][z];
            }
        }

        // Grown out, then drawn back toward what it covers; past the floor is never open air, so the skin comes down to it
        var hull = complement(within(complement(within(covered, GROW)), GROW - 1));

        int[] start = start(bridge, twinOffset);
        var pixels = new ArrayList<Pixel>();
        int reach = 0;
        for (int x = 0; x < sizeX; x++)
        {
            for (int y = 0; y < sizeY; y++)
            {
                for (int z = 0; z < sizeZ; z++)
                {
                    if (!hull[x][y][z])
                        continue;
                    int px = x + minX, pz = z + minZ;
                    int spread = (int) Math.round(Math.sqrt(square(px + 0.5 - start[0]) + square(y + 0.5 - start[1]) + square(pz + 0.5 - start[2])));
                    for (int axis = 0; axis < 3; axis++)
                    {
                        for (int sign = -1; sign <= 1; sign += 2)
                        {
                            int nx = x + (axis == 0 ? sign : 0), ny = y + (axis == 1 ? sign : 0), nz = z + (axis == 2 ? sign : 0);
                            // Nothing is drawn on the floor, nor where the skin goes on into itself
                            if (ny < 0 || inside(hull, nx, ny, nz))
                                continue;
                            boolean positive = sign > 0;
                            var face = switch (axis)
                            {
                                case 0 -> new HeartShape.Face(0, positive, px + (positive ? 1 : 0), y, pz, y + 1, pz + 1);
                                case 1 -> new HeartShape.Face(1, positive, y + (positive ? 1 : 0), px, pz, px + 1, pz + 1);
                                default -> new HeartShape.Face(2, positive, pz + (positive ? 1 : 0), px, y, px + 1, y + 1);
                            };
                            pixels.add(new Pixel(face, spread));
                            reach = Math.max(reach, spread);
                        }
                    }
                }
            }
        }
        return new Caul(List.copyOf(pixels), merge(pixels), reach, stars(pixels, seed), hull, origin);
    }

    /** Where the skin starts: the middle of the bridge, or between the hearts without one. */
    private static int[] start(List<int[]> bridge, int twinOffset)
    {
        if (bridge.isEmpty())
            return new int[] { SIZE / 2 + twinOffset / 2, SIZE / 2, SIZE / 2 };
        return bridge.get(bridge.size() / 2);
    }

    private static double square(double value)
    {
        return value * value;
    }

    private static boolean[][][] complement(boolean[][][] set)
    {
        var out = new boolean[set.length][set[0].length][set[0][0].length];
        for (int x = 0; x < set.length; x++)
        {
            for (int y = 0; y < set[0].length; y++)
            {
                for (int z = 0; z < set[0][0].length; z++)
                    out[x][y][z] = !set[x][y][z];
            }
        }
        return out;
    }

    /** Every pixel within this distance of one in the set, nothing past the grid's edges counting. */
    private static boolean[][][] within(boolean[][][] set, int distance)
    {
        int sx = set.length, sy = set[0].length, sz = set[0][0].length;
        var out = new boolean[sx][sy][sz];
        int limit = distance * distance;
        for (int x = 0; x < sx; x++)
        {
            for (int y = 0; y < sy; y++)
            {
                for (int z = 0; z < sz; z++)
                {
                    search:
                    for (int dx = -distance; dx <= distance; dx++)
                    {
                        for (int dy = -distance; dy <= distance; dy++)
                        {
                            for (int dz = -distance; dz <= distance; dz++)
                            {
                                if (dx * dx + dy * dy + dz * dz > limit)
                                    continue;
                                if (inside(set, x + dx, y + dy, z + dz))
                                {
                                    out[x][y][z] = true;
                                    break search;
                                }
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    private static boolean inside(boolean[][][] set, int x, int y, int z)
    {
        return x >= 0 && y >= 0 && z >= 0 && x < set.length && y < set[0].length && z < set[0][0].length && set[x][y][z];
    }

    /** A few pixels of the skin, never on its underside, spaced apart. */
    private static List<Pixel> stars(List<Pixel> pixels, int seed)
    {
        var candidates = new ArrayList<Pixel>();
        for (var pixel : pixels)
        {
            if (pixel.face().axis() != 1 || pixel.face().positive())
                candidates.add(pixel);
        }
        var random = new Random(seed);
        var stars = new ArrayList<Pixel>();
        for (int attempt = 0; attempt < STARS * 20 && stars.size() < STARS && !candidates.isEmpty(); attempt++)
        {
            var pick = candidates.get(random.nextInt(candidates.size()));
            if (stars.stream().allMatch(star -> distance(star.face(), pick.face()) >= STAR_SPACING))
                stars.add(pick);
        }
        return List.copyOf(stars);
    }

    private static double distance(HeartShape.Face a, HeartShape.Face b)
    {
        var pa = center(a);
        var pb = center(b);
        return Math.sqrt(square(pa[0] - pb[0]) + square(pa[1] - pb[1]) + square(pa[2] - pb[2]));
    }

    /** A face's middle in pixels. */
    public static double[] center(HeartShape.Face face)
    {
        double a = (face.a0() + face.a1()) / 2.0, b = (face.b0() + face.b1()) / 2.0;
        return switch (face.axis())
        {
            case 0 -> new double[] { face.plane(), a, b };
            case 1 -> new double[] { a, face.plane(), b };
            default -> new double[] { a, b, face.plane() };
        };
    }

    /** Pixels on one plane facing one way merged into rectangles, never across a 16 pixel tile, so each takes its texels from one tile of the texture. */
    private static List<HeartShape.Face> merge(List<Pixel> pixels)
    {
        record Plane(int axis, boolean positive, int plane, int tileA, int tileB)
        {
        }
        var planes = new HashMap<Plane, boolean[][]>();
        for (var pixel : pixels)
        {
            var face = pixel.face();
            int tileA = Math.floorDiv(face.a0(), SIZE), tileB = Math.floorDiv(face.b0(), SIZE);
            planes.computeIfAbsent(new Plane(face.axis(), face.positive(), face.plane(), tileA, tileB), key -> new boolean[SIZE][SIZE])
                    [face.a0() - tileA * SIZE][face.b0() - tileB * SIZE] = true;
        }

        var merged = new ArrayList<HeartShape.Face>();
        var keys = new ArrayList<>(planes.keySet());
        keys.sort(Comparator.comparingInt(Plane::axis).thenComparing(Plane::positive).thenComparingInt(Plane::plane).thenComparingInt(Plane::tileA)
                .thenComparingInt(Plane::tileB));
        for (var key : keys)
        {
            var open = planes.get(key);
            int baseA = key.tileA() * SIZE, baseB = key.tileB() * SIZE;
            for (int a = 0; a < SIZE; a++)
            {
                for (int b = 0; b < SIZE; b++)
                {
                    if (!open[a][b])
                        continue;
                    int b1 = b + 1;
                    while (b1 < SIZE && open[a][b1])
                        b1++;
                    int a1 = a + 1;
                    while (a1 < SIZE && rowOpen(open[a1], b, b1))
                        a1++;
                    for (int clearA = a; clearA < a1; clearA++)
                    {
                        for (int clearB = b; clearB < b1; clearB++)
                            open[clearA][clearB] = false;
                    }
                    merged.add(new HeartShape.Face(key.axis(), key.positive(), key.plane(), baseA + a, baseB + b, baseA + a1, baseB + b1));
                }
            }
        }
        return List.copyOf(merged);
    }

    private static boolean rowOpen(boolean[] row, int from, int to)
    {
        for (int b = from; b < to; b++)
        {
            if (!row[b])
                return false;
        }
        return true;
    }
}
