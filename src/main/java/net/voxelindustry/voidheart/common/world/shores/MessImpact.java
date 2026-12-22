package net.voxelindustry.voidheart.common.world.shores;

/**
 * Where a hulk was driven into a wall: the ragged hollow it broke in the wall's face and the stone cracked round it. The cracks are one picture spread over the
 * wall, {@link #COLUMNS} by {@link #ROWS} blocks from {@code .claude/tools/shores_felled_mess.lua}, which draws them round the same hollow, so they run on from
 * block to block. Distances are across the wall from the hulk's middle, to the right of whoever looks at it, and up from its feet. Pure.
 */
public final class MessImpact
{
    public static final int COLUMNS = 11;
    public static final int ROWS    = 15;
    /** The picture's column behind the hulk's middle and the row, from its foot, at the hulk's feet. */
    public static final int MIDDLE   = 5;
    public static final int FOOT_ROW = 3;
    /** How many blocks into the wall the cracks go, the hollow's own included. */
    static final int DEPTH = 4;

    private static final float HALF_WIDTH    = 2.5F;
    private static final float HALF_HEIGHT   = 4.4F;
    private static final float CENTRE        = 3.6F;
    private static final float RAGGED_HOLLOW = 0.12F;
    private static final float CRACKS_END    = 1.95F;
    private static final float RAGGED_CRACKS = 0.2F;
    private static final float LOST_A_BLOCK  = 0.25F;

    /** A block's place in the picture, and the {@link net.voxelindustry.voidheart.common.world.daedalus.Compass} way the wall it is drawn on faces. */
    public record Crack(int column, int row, int facing)
    {
    }

    private MessImpact()
    {
    }

    /** How far out from the hollow's middle a place is, 1 at its rim. */
    static float reach(int across, int up)
    {
        return (float) Math.hypot(across / HALF_WIDTH, (up - CENTRE) / HALF_HEIGHT);
    }

    /** @param roll the block's own, from 0 to 1 */
    static boolean hollow(int across, int up, float roll)
    {
        return up >= 0 && reach(across, up) + (roll * 2 - 1) * RAGGED_HOLLOW < 1;
    }

    /**
     * @param depth how many blocks behind the hollow, or before it for stone standing out of the wall
     * @param roll  the block's own, from 0 to 1
     */
    static boolean cracked(int across, int up, int depth, float roll)
    {
        return Math.abs(across) <= MIDDLE && up >= -FOOT_ROW && up < ROWS - FOOT_ROW
               && reach(across, up) + Math.max(0, depth - 1) * LOST_A_BLOCK + (roll * 2 - 1) * RAGGED_CRACKS < CRACKS_END;
    }

    static Crack crack(int across, int up, int facing)
    {
        return new Crack(across + MIDDLE, up + FOOT_ROW, facing);
    }
}
