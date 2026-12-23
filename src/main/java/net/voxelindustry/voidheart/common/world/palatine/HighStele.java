package net.voxelindustry.voidheart.common.world.palatine;

/**
 * The tallest stele of a {@link SteleField}, the one whose bands at foot and cap are lit and on which more is written than on the others, as the halls'
 * cells keep it for whoever reads it: its corners, both of the stele. Pure.
 */
public record HighStele(int x0, int y0, int z0, int x1, int y1, int z1)
{
    /** How far a block of it lies from its middle at most, along either axis. */
    public static final int REACH = 3;

    public int x()
    {
        return (x0 + x1) / 2;
    }

    public int z()
    {
        return (z0 + z1) / 2;
    }

    public boolean holds(int x, int y, int z)
    {
        return x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1;
    }
}
