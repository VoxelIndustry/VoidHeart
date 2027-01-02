package net.voxelindustry.voidheart.client.render.conquest.last;

import org.jspecify.annotations.Nullable;

/** A box of space cut into half blocks, each empty or of one {@link HallStuff}. Places are told in half blocks too, a block lying between even ones. */
final class HallGrid
{
    interface Form
    {
        boolean holds(double x, double y, double z);
    }

    static final int NOTHING = -1;

    final int            lowX, lowY, lowZ;
    final int            wide, tall, deep;
    private final byte[] marks;

    HallGrid(int lowX, int lowY, int lowZ, int highX, int highY, int highZ)
    {
        this.lowX = lowX;
        this.lowY = lowY;
        this.lowZ = lowZ;
        wide = highX - lowX;
        tall = highY - lowY;
        deep = highZ - lowZ;
        marks = new byte[wide * tall * deep];
    }

    /** What stands in a half block by its order, a globe's own number added to it, or {@link #NOTHING}, also outside. */
    int mark(int x, int y, int z)
    {
        return within(x, y, z) ? marks[index(x, y, z)] - 1 : NOTHING;
    }

    @Nullable HallStuff at(int x, int y, int z)
    {
        int mark = mark(x, y, z);
        return mark == NOTHING ? null : HallStuff.ALL[Math.min(mark, HallStuff.GLOBE.ordinal())];
    }

    boolean filled(int x, int y, int z)
    {
        return mark(x, y, z) != NOTHING;
    }

    boolean solid(double x, double y, double z)
    {
        return filled((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    /** Null carves. */
    void fill(int x0, int y0, int z0, int x1, int y1, int z1, @Nullable HallStuff stuff, Form form)
    {
        byte mark = (byte) (stuff == null ? 0 : stuff.ordinal() + 1);
        for (int y = y0; y < y1; y++)
            for (int z = z0; z < z1; z++)
                for (int x = x0; x < x1; x++)
                    if (within(x, y, z) && form.holds(x + 0.5, y + 0.5, z + 0.5))
                        marks[index(x, y, z)] = mark;
    }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, @Nullable HallStuff stuff)
    {
        fill(x0, y0, z0, x1, y1, z1, stuff, (x, y, z) -> true);
    }

    /** The same on either side of the hall's middle line, told for the side whose x is above it. */
    void both(int x0, int y0, int z0, int x1, int y1, int z1, @Nullable HallStuff stuff, Form form)
    {
        fill(x0, y0, z0, x1, y1, z1, stuff, form);
        fill(-x1, y0, z0, -x0, y1, z1, stuff, (x, y, z) -> form.holds(-x, y, z));
    }

    void both(int x0, int y0, int z0, int x1, int y1, int z1, @Nullable HallStuff stuff)
    {
        both(x0, y0, z0, x1, y1, z1, stuff, (x, y, z) -> true);
    }

    /** A whole block, by its lowest corner. */
    void globe(int number, int x, int y, int z)
    {
        for (int cell = 0; cell < 8; cell++)
            marks[index(x + (cell & 1), y + (cell >> 1 & 1), z + (cell >> 2))] = (byte) (HallStuff.GLOBE.ordinal() + 1 + number);
    }

    private boolean within(int x, int y, int z)
    {
        return x >= lowX && y >= lowY && z >= lowZ && x < lowX + wide && y < lowY + tall && z < lowZ + deep;
    }

    private int index(int x, int y, int z)
    {
        return ((y - lowY) * deep + z - lowZ) * wide + x - lowX;
    }
}
