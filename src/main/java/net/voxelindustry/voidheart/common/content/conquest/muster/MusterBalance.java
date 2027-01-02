package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;

public final class MusterBalance
{
    public static final int LEAST = 8, MOST = 12, GREATER = 16;
    public static final int PIECES = 8;
    /** The last pieces are its teeth and the rims of its eyes, which are lead. */
    public static final int BONES = 6, LEADS = PIECES - BONES;
    public static final int HOODED = 5;
    public static final int OFFERING = 600;
    public static final int OFFERING_A_POINT = 10;
    /** What a perch keeps of each: a few skulls' worth, so that a hopper never empties a chest into it. */
    public static final int STACK = 64, TANK = 4000, KEPT_SKULLS = 3;
    public static final int REACH = 32;

    private MusterBalance()
    {
    }

    /** The experience a skull needs poured in it to lead so many: none for the smallest squad, all one holds from the largest a plain perch casts one for. */
    public static int experience(int size)
    {
        return (int) Math.ceil((Math.clamp(size, LEAST, MOST) - LEAST) * ExperienceSkullTile.MAX_EXPERIENCE / (double) (MOST - LEAST));
    }

    public static int offering(int piece)
    {
        return OFFERING * (piece + 1) / PIECES - OFFERING * piece / PIECES;
    }

    public static boolean isLead(int piece)
    {
        return piece >= BONES;
    }

    public static int pieces(int standing, int size)
    {
        return size <= 0 ? 0 : Math.min(PIECES, PIECES * standing / size);
    }
}
