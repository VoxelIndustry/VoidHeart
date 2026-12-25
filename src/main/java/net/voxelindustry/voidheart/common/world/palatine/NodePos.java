package net.voxelindustry.voidheart.common.world.palatine;

/**
 * A node of the lattice the halls are laid in, {@link Palatine#PITCH} apart on both axes. Its cell is the square of columns nearest it.
 */
public record NodePos(int i, int j)
{
    public static NodePos containing(int x, int z)
    {
        return new NodePos(Palatine.nodeOf(x), Palatine.nodeOf(z));
    }

    public int centreX()
    {
        return i * Palatine.PITCH;
    }

    public int centreZ()
    {
        return j * Palatine.PITCH;
    }

    public int minX()
    {
        return Palatine.cellMin(i);
    }

    public int minZ()
    {
        return Palatine.cellMin(j);
    }

    public int maxX()
    {
        return Palatine.cellMax(i);
    }

    public int maxZ()
    {
        return Palatine.cellMax(j);
    }

    public NodePos offset(int di, int dj)
    {
        return new NodePos(i + di, j + dj);
    }
}
