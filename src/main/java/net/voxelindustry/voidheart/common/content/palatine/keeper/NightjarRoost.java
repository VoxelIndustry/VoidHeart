package net.voxelindustry.voidheart.common.content.palatine.keeper;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.NightjarBalance.HANG;

/**
 * Where a Nightjar can hang: under stone broad and thick enough for its feet, with room round it for its wings to open. Pure and unit tested.
 */
public final class NightjarRoost
{
    /** How far round its feet the vault must be whole, how thick, and how far round it and under its place the air must be clear. */
    private static final int GRIP = 1, THICK = 2, ROOM = 4, BELOW = 8;

    private NightjarRoost()
    {
    }

    /** The height of the first stone over a place, no further than {@code reach} up, or {@link Integer#MIN_VALUE}. */
    public static int vaultOver(HallGround ground, int x, int y, int z, int reach)
    {
        for (int up = 0; up <= reach; up++)
        {
            if (ground.solid(x, y + up, z))
                return y + up;
        }
        return Integer.MIN_VALUE;
    }

    /** Whether one could hang from a vault whose lowest stone lies at a height. */
    public static boolean holds(HallGround ground, int x, int vault, int z)
    {
        for (int dz = -GRIP; dz <= GRIP; dz++)
        {
            for (int dx = -GRIP; dx <= GRIP; dx++)
            {
                for (int up = 0; up < THICK; up++)
                {
                    if (!ground.solid(x + dx, vault + up, z + dz))
                        return false;
                }
            }
        }
        for (int y = vault - 1; y >= vault - HANG - BELOW; y -= 2)
        {
            for (int dz = -ROOM; dz <= ROOM; dz += 2)
            {
                for (int dx = -ROOM; dx <= ROOM; dx += 2)
                {
                    if (ground.solid(x + dx, y, z + dz))
                        return false;
                }
            }
        }
        return true;
    }
}
