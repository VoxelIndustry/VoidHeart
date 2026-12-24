package net.voxelindustry.voidheart.common.world.palatine;

/**
 * Where the pans of a {@link WeighingHall}'s balance hang, as the halls' cells keep them for what is weighed there. Pure.
 *
 * @param x      the socket in the low pan's dais
 * @param panX   the middle of the high pan, on its deck, feet height
 * @param radius the pans' radius
 */
public record Balance(int x, int y, int z, int panX, int panY, int panZ, int radius)
{
    /** How far a block of its pans lies from their middles at most, along either axis. */
    public static final int REACH = 21;
    /** A pan's deck and what one standing on it might use. */
    private static final int UNDER = 2;

    public boolean isSocket(int blockX, int blockY, int blockZ)
    {
        return blockX == x && blockY == y && blockZ == z;
    }

    /** Whether a block is of the high pan's deck. */
    public boolean isHighPan(int blockX, int blockY, int blockZ)
    {
        return blockY < panY && blockY >= panY - UNDER && Math.hypot(blockX - panX, blockZ - panZ) <= radius + 0.5;
    }

    /** Whether any of it that is used stands in a cell. */
    boolean meets(int minX, int minZ, int maxX, int maxZ)
    {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ || panX >= minX && panX <= maxX && panZ >= minZ && panZ <= maxZ;
    }
}
