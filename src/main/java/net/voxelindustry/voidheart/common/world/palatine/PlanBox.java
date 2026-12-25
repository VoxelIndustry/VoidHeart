package net.voxelindustry.voidheart.common.world.palatine;

/**
 * A box of one material, bounds inclusive. A plan is an ordered list of them, each later one written over the earlier, so air carves. An inlay only writes over blocks that are already there and never over a stair, so a light line or socket never hangs in the air where something carved its stone away nor breaks a flight. Dressing writes only over plain stone, or only over a deck, so a wall's carvings stop where another gallery passes through it. Damage breaks only what stands, and never a stair or a leaf; litter lies only in the air.
 */
public record PlanBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, PalatineMaterial material, int mode)
{
    public static final int SET = 0;
    public static final int INLAY = 1;
    public static final int DRESS_STONE = 2;
    public static final int DRESS_DECK = 3;
    /** What broke something: writes only over blocks that are there, never over a stair nor a leaf that opens, so no flight is lost to it. */
    public static final int BREAK = 4;
    public static final int LITTER = 5;
    /** Writes only over a machine's whole plate. */
    public static final int DRESS_PLATE = 6;

    public static PlanBox of(int x0, int y0, int z0, int x1, int y1, int z1, PalatineMaterial material)
    {
        return of(x0, y0, z0, x1, y1, z1, material, SET);
    }

    public static PlanBox of(int x0, int y0, int z0, int x1, int y1, int z1, PalatineMaterial material, boolean inlay)
    {
        return of(x0, y0, z0, x1, y1, z1, material, inlay ? INLAY : SET);
    }

    public static PlanBox of(int x0, int y0, int z0, int x1, int y1, int z1, PalatineMaterial material, int mode)
    {
        return new PlanBox(Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1), Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1), material, mode);
    }

    public boolean contains(int x, int y, int z)
    {
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public boolean overlapsColumns(int x0, int z0, int x1, int z1)
    {
        return maxX >= x0 && minX <= x1 && maxZ >= z0 && minZ <= z1;
    }

    /** The material this box leaves where it lies over what was there. */
    public PalatineMaterial over(PalatineMaterial before)
    {
        return switch (mode)
        {
            case INLAY -> before.isAir() || before.isStair() ? before : material;
            case DRESS_STONE -> before == PalatineMaterial.STONE ? material : before;
            case DRESS_DECK -> before == PalatineMaterial.DECK ? material : before;
            case BREAK -> before.isAir() || before.isStair() || before.isLeaf() ? before : material;
            case LITTER -> before.isAir() ? material : before;
            case DRESS_PLATE -> before == PalatineMaterial.PLATE ? material : before;
            default -> material;
        };
    }

    /** This box cut to the columns given and the world's height, or null if none of it lies there. */
    public PlanBox clip(int x0, int z0, int x1, int z1)
    {
        int lowX = Math.max(minX, x0);
        int lowZ = Math.max(minZ, z0);
        int highX = Math.min(maxX, x1);
        int highZ = Math.min(maxZ, z1);
        int lowY = Math.max(minY, Palatine.MIN_Y);
        int highY = Math.min(maxY, Palatine.MAX_Y);
        if (lowX > highX || lowZ > highZ || lowY > highY)
            return null;
        if (lowX == minX && lowZ == minZ && highX == maxX && highZ == maxZ && lowY == minY && highY == maxY)
            return this;
        return new PlanBox(lowX, lowY, lowZ, highX, highY, highZ, material, mode);
    }
}
