package net.voxelindustry.voidheart.common.world.shores;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A frieze on a gate's south face z, from west column x and lower row y; tiles run west to east along the top row, then the bottom. Pure.
 */
public record ShoresRelief(int x, int y, int z, ShoresPilgrim pilgrim, boolean fromLast)
{
    public static final int COLUMNS  = 2 * ShoresCitadel.KERB + 3;
    public static final int ROWS     = 2;
    public static final int TILES    = COLUMNS * ROWS;
    public static final int PICTURES = ShoresPilgrim.values().length * 2;

    public int picture()
    {
        return pilgrim.ordinal() * 2 + (fromLast ? 1 : 0);
    }

    public int tile(int atX, int atY, int atZ)
    {
        int column = atX - x;
        int row = y + ROWS - 1 - atY;
        if (atZ != z || column < 0 || column >= COLUMNS || row < 0 || row >= ROWS)
            return -1;
        return row * COLUMNS + column;
    }

    public String line()
    {
        return line(picture());
    }

    public static String line(int picture)
    {
        var pilgrim = ShoresPilgrim.values()[picture / 2];
        return MODID + ".shores.relief." + pilgrim.name().toLowerCase(Locale.ROOT) + (picture % 2 == 0 ? ".came" : ".brought");
    }
}
