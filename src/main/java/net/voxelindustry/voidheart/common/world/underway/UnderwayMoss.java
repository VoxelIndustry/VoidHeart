package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.daedalus.DaedalusHash;

/**
 * The condensate moss of the living level: under about one length of steam main in {@link #ODDS}, moss creeps down the wall a block or two where the
 * main's sweat runs, on bare wall alone, never over a doorway, a prop or water. Worked out from the canvas and the main's place alone, so every chunk
 * agrees on it. Pure, so it is unit tested.
 */
public final class UnderwayMoss
{
    /** One length of main in this many sweats moss down the wall under it. */
    static final int ODDS = 3;
    /** How far down the wall it creeps from under its main, at the most. */
    static final int MOST_DRIP = 2;
    private static final long SALT = 0xC0DE_5A7EL;

    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DZ = { -1, 0, 1, 0 };

    private UnderwayMoss()
    {
    }

    /** Whether it is a length of steam main, as {@code UnderwayMainBlock.isMain} says, kept here free of the game. */
    static boolean isMain(UnderwayProp prop)
    {
        return prop == UnderwayProp.MAIN || prop == UnderwayProp.MAIN_GAUGE || prop == UnderwayProp.MAIN_VALVE || prop == UnderwayProp.MAIN_END_WEST
               || prop == UnderwayProp.MAIN_END_EAST;
    }

    /**
     * @return the compass side of the wall the moss there clings to, or -1 for none: the block must be open air with no prop, a length of main a block or
     * two over it whose drip reaches that far, and the main's own wall going on behind it
     */
    public static int wallSide(UnderwayCanvas canvas, int x, int y, int z)
    {
        if (canvas.get(x, y, z) != UnderwayMaterial.AIR || canvas.propAt(x, y, z) != null)
            return -1;
        for (int up = 1; up <= MOST_DRIP; up++)
        {
            var prop = canvas.propAt(x, y + up, z);
            if (prop == null)
            {
                // Only bare air between it and the main above
                if (canvas.get(x, y + up, z) != UnderwayMaterial.AIR)
                    return -1;
                continue;
            }
            if (!isMain(prop))
                return -1;
            long bits = DaedalusHash.mix(x, y + up, z, SALT);
            if (DaedalusHash.pick(bits, ODDS) != 0 || up > 1 + DaedalusHash.pick(bits >>> 32, MOST_DRIP))
                return -1;
            // The main faces into the room; its wall is behind it
            int wall = (canvas.propFacing(x, y + up, z) + 2) % 4;
            if (canvas.get(x + DX[wall], y, z + DZ[wall]) != UnderwayMaterial.SHELL)
                return -1;
            for (int between = 1; between < up; between++)
            {
                if (canvas.get(x + DX[wall], y + between, z + DZ[wall]) != UnderwayMaterial.SHELL)
                    return -1;
            }
            return wall;
        }
        return -1;
    }
}
