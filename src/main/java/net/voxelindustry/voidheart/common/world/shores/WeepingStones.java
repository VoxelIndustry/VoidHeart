package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * The Weeper's mark: three to five pale menhirs leaning in round a hollow five to nine across, a black runnel down each from the hollow eyes near its
 * top. Between Weepings the hollow is a dry crust; while one falls the stones weep and it fills with black blood ring by ring from its middle out
 * ({@link WeepingTarn}). Each stone is two blocks thick and about two wide, its upper courses set a block inward so it hangs over the rim, and the
 * pale urn stands under the tallest one's overhang. Laid on a pad levelled for it, its shoulders blending back into the land. Pure.
 */
public final class WeepingStones implements ShoresMark
{
    public static final double HOLLOW_LEAST = 2.5;
    public static final double HOLLOW_MOST  = 4.5;
    /** How far the hollow's edge wanders in and out, in blocks. */
    static final double RAGGED   = 0.6;
    /** The dry ground between the hollow and the stones' feet, and the stones' thickness. */
    static final double RIM      = 1.5;
    static final double THICK    = 2;
    /** How wide a stone stands across, kept under its height so it reads as a standing stone and not a boulder. */
    static final double WIDE_LEAST = 1.6;
    static final double WIDE_MOST  = 2.3;
    public static final int  STONES_LEAST = 3;
    public static final int  STONES_MOST  = 5;
    public static final int  SHORTEST     = 3;
    public static final int  TALLEST      = 5;
    /** How often a stone stands only {@link #SHORTEST} tall, the rest standing a course or two taller. */
    static final double      SHORT_SHARE  = 0.2;
    /** The walkable ground kept round the stones' outer faces, then how far the land blends back from the pad. */
    static final double APRON    = 2;
    static final int    SHOULDER = 4;
    /** The most the land under the pad may rise and fall before levelling, so it never cuts a pit or a cliff. */
    static final int    RELIEF   = 6;

    /** What a menhir block shows on its marked face. */
    public static final int PLAIN  = 0;
    public static final int EYE    = 1;
    public static final int RUNNEL = 2;
    public static final int FOOT   = 3;

    private final int    x;
    private final int    z;
    private final int    feet;
    private final double hollow;
    private final int    reach;
    private final double pad;
    private final int    rings;
    private final int[]  urn;
    private final int    tallest;
    // Per column, the menhir code of each course from the pad up, -1 for none
    private final Map<Long, int[]>   stones = new HashMap<>();
    private final Map<Long, Integer> tarn   = new HashMap<>();
    private final List<int[]>        tarnCells = new ArrayList<>();
    private final List<Stone>        laid   = new ArrayList<>();

    /** One menhir: its middle line's bearing from the mark's middle, how far out, wide and tall it stands, and where its eyes look out from. */
    public record Stone(double angle, double radius, double width, int height, int leanFrom, int eyeCourse, int[] eye, Direction face)
    {
    }

    private WeepingStones(int x, int z, int feet, double hollow, int[] urn, int tallest)
    {
        this.x = x;
        this.z = z;
        this.feet = feet;
        this.hollow = hollow;
        this.pad = hollow + RIM + THICK + APRON;
        this.reach = (int) Math.ceil(pad + SHOULDER);
        this.rings = Math.max(2, (int) Math.round(hollow));
        this.urn = urn;
        this.tallest = tallest;
    }

    /**
     * Lays one at a column, or null where the land won't take it.
     *
     * @param ground the top of a column as what was laid before has levelled it, or {@link ShoresTerrain#NONE}
     */
    public static @Nullable WeepingStones lay(int x, int z, long seed, IntBinaryOperator ground)
    {
        var random = new SplittableRandom(seed);
        double hollow = HOLLOW_LEAST + random.nextDouble() * (HOLLOW_MOST - HOLLOW_LEAST);
        double padRadius = hollow + RIM + THICK + APRON;
        int reach = (int) Math.ceil(padRadius + SHOULDER);

        // The pad stands at the land's middle height under it, and the land round it may not rise and fall too far
        var heights = new ArrayList<Integer>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                double distance = Math.sqrt((dx + 0.5) * (dx + 0.5) + (dz + 0.5) * (dz + 0.5));
                if (distance > reach)
                    continue;
                int top = ground.applyAsInt(x + dx, z + dz);
                if (top == NONE)
                    return null;
                low = Math.min(low, top);
                high = Math.max(high, top);
                if (distance <= padRadius)
                    heights.add(top);
            }
        }
        if (high - low > RELIEF)
            return null;
        heights.sort(Integer::compare);
        int feet = heights.get(heights.size() / 2);

        int count = random.nextInt(STONES_LEAST, STONES_MOST + 1);
        double start = random.nextDouble() * Math.PI * 2;
        double step = Math.PI * 2 / count;
        var stones = new ArrayList<double[]>();
        int tallestIndex = 0;
        int[] heightsOf = new int[count];
        for (int index = 0; index < count; index++)
        {
            heightsOf[index] = random.nextDouble() < SHORT_SHARE ? SHORTEST : random.nextInt(SHORTEST + 1, TALLEST + 1);
            if (heightsOf[index] > heightsOf[tallestIndex])
                tallestIndex = index;
        }
        // One stands taller than the rest, so the ring has a head and the urn a place
        heightsOf[tallestIndex] = Math.max(heightsOf[tallestIndex], TALLEST - 1);
        for (int index = 0; index < count; index++)
        {
            double angle = start + index * step + (random.nextDouble() - 0.5) * step * 0.3;
            double width = WIDE_LEAST + random.nextDouble() * (WIDE_MOST - WIDE_LEAST);
            stones.add(new double[] { angle, width });
        }
        double phaseOne = random.nextDouble() * Math.PI * 2;
        double phaseTwo = random.nextDouble() * Math.PI * 2;

        var mark = new WeepingStones(x, z, feet, hollow, new int[3], tallestIndex);
        double radius = hollow + RIM + THICK / 2;
        for (int index = 0; index < count; index++)
            mark.raise(stones.get(index)[0], radius, stones.get(index)[1], heightsOf[index]);
        mark.dig(phaseOne, phaseTwo);
        if (!mark.placeUrn())
            return null;
        return mark;
    }

    private static int leanFrom(int height)
    {
        return height >= TALLEST ? 3 : 2;
    }

    private static int eyeCourse(int height)
    {
        return height >= TALLEST ? height - 2 : height - 1;
    }

    private void raise(double angle, double radius, double width, int height)
    {
        double dirX = Math.cos(angle);
        double dirZ = Math.sin(angle);
        int lean = leanFrom(height);
        int eyeAt = eyeCourse(height);
        // The face its marks are cut on, the one nearest to looking in at the hollow
        var face = Math.abs(dirX) >= Math.abs(dirZ) ? dirX > 0 ? Direction.WEST : Direction.EAST : dirZ > 0 ? Direction.NORTH : Direction.SOUTH;
        int bound = (int) Math.ceil(radius + THICK + width);
        int[] eye = null;
        for (int course = 0; course < height; course++)
        {
            double wide = width;
            double out = radius - (course >= lean ? 1 : 0);
            long faceKey = 0;
            double faceInward = Double.NEGATIVE_INFINITY;
            double faceAcross = Double.MAX_VALUE;
            var cells = new ArrayList<Long>();
            for (int dz = -bound; dz <= bound; dz++)
            {
                for (int dx = -bound; dx <= bound; dx++)
                {
                    // A column's middle, from the mark's middle
                    double px = dx;
                    double pz = dz;
                    double along = px * dirX + pz * dirZ;
                    double across = -px * dirZ + pz * dirX;
                    if (across < -wide / 2 || across >= wide / 2 || along - out < -THICK / 2 || along - out >= THICK / 2)
                        continue;
                    long key = ShoresMarks.key(x + dx, z + dz);
                    cells.add(key);
                    double inward = -along;
                    if (inward > faceInward + 1e-6 || Math.abs(inward - faceInward) <= 1e-6 && Math.abs(across) < faceAcross)
                    {
                        faceInward = inward;
                        faceAcross = Math.abs(across);
                        faceKey = key;
                    }
                }
            }
            for (long key : cells)
            {
                var courses = stones.computeIfAbsent(key, ignored -> blank());
                courses[course] = PLAIN << 2 | face.get2DDataValue();
            }
            if (cells.isEmpty())
                continue;
            int part = course == eyeAt ? EYE : course == 0 ? FOOT : course < eyeAt ? RUNNEL : PLAIN;
            stones.get(faceKey)[course] = part << 2 | face.get2DDataValue();
            if (course == eyeAt)
                eye = new int[] { ShoresMarks.keyX(faceKey), feet + 1 + course, ShoresMarks.keyZ(faceKey) };
        }
        laid.add(new Stone(angle, radius, width, height, lean, eyeAt, eye, face));
    }

    private static int[] blank()
    {
        int[] courses = new int[TALLEST];
        java.util.Arrays.fill(courses, -1);
        return courses;
    }

    private void dig(double phaseOne, double phaseTwo)
    {
        int bound = (int) Math.ceil(hollow + RAGGED) + 1;
        for (int dz = -bound; dz <= bound; dz++)
        {
            for (int dx = -bound; dx <= bound; dx++)
            {
                double distance = Math.sqrt(dx * dx + dz * dz);
                double bearing = Math.atan2(dz, dx);
                double edge = hollow + RAGGED * (0.6 * Math.sin(3 * bearing + phaseOne) + 0.4 * Math.sin(5 * bearing + phaseTwo));
                if (distance > edge || nearStone(x + dx, z + dz))
                    continue;
                long key = ShoresMarks.key(x + dx, z + dz);
                int ring = Math.min(rings - 1, (int) Math.floor(distance / edge * rings));
                tarn.put(key, ring);
                tarnCells.add(new int[] { x + dx, z + dz, ring });
            }
        }
        tarnCells.sort((one, other) -> Integer.compare(one[2], other[2]));
    }

    /** Whether a column is a stone's or beside one, which the hollow keeps off so every stone stands on its rim. */
    private boolean nearStone(int columnX, int columnZ)
    {
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                if (stones.containsKey(ShoresMarks.key(columnX + dx, columnZ + dz)))
                    return true;
            }
        }
        return false;
    }

    /** Sets the urn on the rim under the tallest stone's overhang, inward of its foot. */
    private boolean placeUrn()
    {
        var stone = laid.get(tallest);
        double dirX = Math.cos(stone.angle());
        double dirZ = Math.sin(stone.angle());
        // Step in from the stone's foot along its bearing until the ground is clear of the stone's lower courses and not the hollow
        for (double along = stone.radius() - THICK / 2 - 0.5; along > hollow; along -= 0.5)
        {
            int columnX = (int) Math.floor(x + along * dirX + 0.5);
            int columnZ = (int) Math.floor(z + along * dirZ + 0.5);
            long key = ShoresMarks.key(columnX, columnZ);
            var courses = stones.get(key);
            if (tarn.containsKey(key))
                return false;
            if (courses == null || courses[0] < 0 && courses[1] < 0)
            {
                urn[0] = columnX;
                urn[1] = feet + 1;
                urn[2] = columnZ;
                return true;
            }
        }
        return false;
    }

    // ---- What it is

    @Override
    public ShoresPilgrim pilgrim()
    {
        return ShoresPilgrim.WEEPER;
    }

    @Override
    public int x()
    {
        return x;
    }

    @Override
    public int z()
    {
        return z;
    }

    @Override
    public int feet()
    {
        return feet;
    }

    @Override
    public int reach()
    {
        return reach;
    }

    @Override
    public int[] urn()
    {
        return urn;
    }

    /** The radius of its hollow, before its edge wanders. */
    public double hollow()
    {
        return hollow;
    }

    public List<Stone> stones()
    {
        return laid;
    }

    /** The tallest stone, the one the urn stands under. */
    public Stone tallest()
    {
        return laid.get(tallest);
    }

    /** How many rings its tarn fills in, from its middle out. */
    public int rings()
    {
        return rings;
    }

    /** The hollow's columns, each its x, z and ring, the middle first. */
    public List<int[]> tarnCells()
    {
        return tarnCells;
    }

    /** The ring a column of the hollow fills at, or -1 off it. */
    public int ring(int columnX, int columnZ)
    {
        return tarn.getOrDefault(ShoresMarks.key(columnX, columnZ), -1);
    }

    /** What a menhir block shows, its part in the high bits and its marked face's 2D data value in the low two, or -1 where no stone stands. */
    public int menhir(int columnX, int y, int columnZ)
    {
        var courses = stones.get(ShoresMarks.key(columnX, columnZ));
        int course = y - feet - 1;
        if (courses == null || course < 0 || course >= courses.length)
            return -1;
        return courses[course];
    }

    // ---- The land under it

    private double distance(int columnX, int columnZ)
    {
        double dx = columnX - x;
        double dz = columnZ - z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public int groundTop(int columnX, int columnZ, int top)
    {
        if (top == NONE)
            return top;
        if (tarn.containsKey(ShoresMarks.key(columnX, columnZ)))
            return feet - 1;
        double distance = distance(columnX, columnZ);
        if (distance <= pad)
            return feet;
        if (distance > pad + SHOULDER)
            return top;
        double share = (distance - pad) / SHOULDER;
        share = share * share * (3 - 2 * share);
        return (int) Math.round(feet + (top - feet) * share);
    }

    @Override
    public ShoresBuild at(int columnX, int y, int columnZ)
    {
        long key = ShoresMarks.key(columnX, columnZ);
        if (y == feet - 1 && tarn.containsKey(key))
            return ShoresBuild.CRUST;
        if (columnX == urn[0] && y == urn[1] && columnZ == urn[2])
            return ShoresBuild.URN;
        var courses = stones.get(key);
        int course = y - feet - 1;
        if (courses != null && course >= 0 && course < courses.length && courses[course] >= 0)
            return ShoresBuild.MENHIR;
        return ShoresBuild.EMPTY;
    }

    @Override
    public int @Nullable [] builtSpan(int columnX, int columnZ)
    {
        long key = ShoresMarks.key(columnX, columnZ);
        if (tarn.containsKey(key))
            return new int[] { feet - 1, feet - 1 };
        int bottom = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        var courses = stones.get(key);
        if (courses != null)
        {
            for (int course = 0; course < courses.length; course++)
            {
                if (courses[course] < 0)
                    continue;
                bottom = Math.min(bottom, feet + 1 + course);
                top = Math.max(top, feet + 1 + course);
            }
        }
        if (columnX == urn[0] && columnZ == urn[2])
        {
            bottom = Math.min(bottom, urn[1]);
            top = Math.max(top, urn[1]);
        }
        return top < bottom ? null : new int[] { bottom, top };
    }
}
