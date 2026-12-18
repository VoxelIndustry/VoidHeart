package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * How the tithe lies over uneven ground. Read straight along the light, the mask would leave a gap at every step down and lay the body's dense core on
 * the far wall of a hollow, so it is laid like cloth instead: walked out from the bearer column by column along the light, it drops onto lower ground
 * where it lies, never hanging into a hollow, and climbs a wall turned to the light by the light's own slope, carrying on along the top from where the
 * climb left it. Each column keeps how much it has climbed in all, its {@link #ascent}, which pushes what it shows further along the mask.
 */
public final class TitheDrape
{
    // How far a wall may be climbed above the bearer's floor, and how far the ground may fall from one column to the next
    public static final int CLIMB = 5;
    public static final int DROP  = 4;

    private static final double EPSILON = 1.0E-4;

    /**
     * The top of the block's collision at the given block position, in world height, or {@code NaN} where nothing stands to lie on.
     */
    @FunctionalInterface
    public interface Tops
    {
        double topAt(int x, int y, int z);
    }

    public record Surface(double top, boolean open)
    {
    }

    private final TitheGround ground;
    private final int         minX;
    private final int         minZ;
    private final int         width;
    private final int         depth;
    private final double[]    surface;
    private final double[]    ascent;
    private final boolean[]   open;

    private TitheDrape(TitheGround ground, int minX, int minZ, int width, int depth)
    {
        this.ground = ground;
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        this.depth = depth;
        surface = new double[width * depth];
        ascent = new double[width * depth];
        open = new boolean[width * depth];
        Arrays.fill(surface, Double.NaN);
    }

    /**
     * Lays the mask over the columns from {@code minX, minZ} to {@code maxX, maxZ} inclusive. A column whose way back toward the light passes behind
     * the bearer, or leaves the area, starts from the bearer's floor, so nothing the light crosses before reaching them, such as the wall of the room
     * they stand in, carries the cloth off with it.
     */
    public static TitheDrape walk(TitheGround ground, double bearerX, double bearerZ, int minX, int minZ, int maxX, int maxZ, Tops tops)
    {
        int width = Math.max(0, maxX - minX + 1);
        int depth = Math.max(0, maxZ - minZ + 1);
        var drape = new TitheDrape(ground, minX, minZ, width, depth);
        if (width == 0 || depth == 0)
            return drape;

        // From the light toward where the shadow falls, so each column's way back is laid before it
        var order = new Integer[width * depth];
        var past = new double[width * depth];
        for (int i = 0; i < order.length; i++)
        {
            order[i] = i;
            past[i] = (i % width + minX + 0.5) * ground.alongX() + (i / width + minZ + 0.5) * ground.alongZ();
        }
        Arrays.sort(order, (a, b) -> Double.compare(past[a], past[b]));

        double ceiling = ground.floorY() + CLIMB;
        double bearerPast = bearerX * ground.alongX() + bearerZ * ground.alongZ();
        var level = new double[width * depth];
        for (int index : order)
        {
            int x = index % width + minX;
            int z = index / width + minZ;
            int backX = Mth.floor(x + 0.5 - ground.alongX());
            int backZ = Mth.floor(z + 0.5 - ground.alongZ());
            double from = ground.floorY();
            double climbed = 0;
            if (past[index] - 1 >= bearerPast && drape.inside(backX, backZ))
            {
                int back = drape.index(backX, backZ);
                from = level[back];
                climbed = drape.ascent[back];
            }

            var found = surfaceFrom(tops, x, z, from, ceiling);
            if (found == null)
            {
                level[index] = from;
                drape.ascent[index] = climbed;
                continue;
            }
            level[index] = found.top();
            drape.surface[index] = found.top();
            drape.open[index] = found.open();
            drape.ascent[index] = climbed + Math.max(0, found.top() - from);
        }
        return drape;
    }

    /**
     * The ground a column offers to cloth arriving at height {@code from}: the top of the stack it runs into, climbed no higher than {@code ceiling}, or
     * failing one the first top below, no more than {@link #DROP} blocks down. Null where it falls further.
     */
    public static @Nullable Surface surfaceFrom(Tops tops, int x, int z, double from, double ceiling)
    {
        int y = Mth.floor(from + EPSILON);
        double top = tops.topAt(x, y, z);
        if (!Double.isNaN(top) && top > from + EPSILON)
        {
            while (top < ceiling)
            {
                double above = tops.topAt(x, y + 1, z);
                if (Double.isNaN(above))
                    break;
                y++;
                top = above;
            }
            if (top > ceiling)
                return new Surface(ceiling, false);
            return new Surface(top, Double.isNaN(tops.topAt(x, y + 1, z)));
        }
        if (!Double.isNaN(top))
            return new Surface(top, true);
        for (int below = y - 1; below >= y - DROP; below--)
        {
            top = tops.topAt(x, below, z);
            if (!Double.isNaN(top))
                return new Surface(top, true);
        }
        return null;
    }

    public TitheGround ground()
    {
        return ground;
    }

    public int minX()
    {
        return minX;
    }

    public int minZ()
    {
        return minZ;
    }

    public int maxX()
    {
        return minX + width - 1;
    }

    public int maxZ()
    {
        return minZ + depth - 1;
    }

    public boolean inside(int x, int z)
    {
        return x >= minX && z >= minZ && x < minX + width && z < minZ + depth;
    }

    /**
     * The height the cloth lies at in this column, or {@code NaN} where it found nothing to lie on.
     */
    public double surface(int x, int z)
    {
        return inside(x, z) ? surface[index(x, z)] : Double.NaN;
    }

    /**
     * Whether the column's top is open to the air, rather than a wall climbed as high as the cloth goes.
     */
    public boolean open(int x, int z)
    {
        return inside(x, z) && open[index(x, z)];
    }

    /**
     * How much the cloth has climbed in all on its way to this column, in blocks.
     */
    public double ascent(int x, int z)
    {
        return inside(x, z) ? ascent[index(x, z)] : 0;
    }

    /**
     * Where on the mask a point lying on this column's ground, or {@code above} it, falls.
     */
    public double groundX(int columnX, int columnZ, double x, double above)
    {
        return x + ground.alongX() * ground.run() * (ascent(columnX, columnZ) + above);
    }

    public double groundZ(int columnX, int columnZ, double z, double above)
    {
        return z + ground.alongZ() * ground.run() * (ascent(columnX, columnZ) + above);
    }

    private int index(int x, int z)
    {
        return (z - minZ) * width + x - minX;
    }
}
