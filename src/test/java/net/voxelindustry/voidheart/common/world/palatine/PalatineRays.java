package net.voxelindustry.voidheart.common.world.palatine;

/**
 * Casts rays block by block through the halls until one meets something opaque. Glass is seen through, and counted.
 */
final class PalatineRays
{
    static final int WEST = 0;
    static final int EAST = 1;
    static final int DOWN = 2;
    static final int UP = 3;
    static final int NORTH = 4;
    static final int SOUTH = 5;

    /**
     * @param face  the face struck, as the direction it looks: {@link #UP} for a floor seen from above
     * @param glass how many blocks of glass the ray passed through first
     */
    record Hit(double distance, int x, int y, int z, int face, PalatineMaterial material, int glass)
    {
        boolean missed()
        {
            return material == null;
        }
    }

    private PalatineRays()
    {
    }

    static Hit cast(PalatineRegion region, double ox, double oy, double oz, double dx, double dy, double dz, double max)
    {
        int x = (int) Math.floor(ox);
        int y = (int) Math.floor(oy);
        int z = (int) Math.floor(oz);
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        double deltaX = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dx);
        double deltaY = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dy);
        double deltaZ = dz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dz);
        double maxX = dx == 0 ? Double.POSITIVE_INFINITY : (dx > 0 ? x + 1 - ox : ox - x) * deltaX;
        double maxY = dy == 0 ? Double.POSITIVE_INFINITY : (dy > 0 ? y + 1 - oy : oy - y) * deltaY;
        double maxZ = dz == 0 ? Double.POSITIVE_INFINITY : (dz > 0 ? z + 1 - oz : oz - z) * deltaZ;
        int glass = 0;
        double travelled = 0;
        while (travelled <= max)
        {
            int face;
            if (maxX < maxY && maxX < maxZ)
            {
                x += stepX;
                travelled = maxX;
                maxX += deltaX;
                face = stepX > 0 ? WEST : EAST;
            }
            else if (maxY < maxZ)
            {
                y += stepY;
                travelled = maxY;
                maxY += deltaY;
                face = stepY > 0 ? DOWN : UP;
            }
            else
            {
                z += stepZ;
                travelled = maxZ;
                maxZ += deltaZ;
                face = stepZ > 0 ? NORTH : SOUTH;
            }
            if (y < Palatine.MIN_Y - 1 || y > Palatine.MAX_Y + 1)
                break;
            var material = region.get(x, y, z);
            if (material == PalatineMaterial.GLASS)
                glass++;
            else if (material.isOpaque())
                return new Hit(travelled, x, y, z, face, material, glass);
        }
        return new Hit(max, x, y, z, -1, null, glass);
    }
}
