package net.voxelindustry.voidheart.common.content.glebe;

import java.util.List;

/**
 * Where a root head's thicket stands: a row of columns over the head, square to the way its foe comes, the middle one first so it grows outward. A great
 * plant's is wider and taller. Pure, and unit tested.
 */
public final class GlebeThicket
{
    /** A column of a thicket, by its place on the ground. */
    public record Column(int x, int z)
    {
    }

    private GlebeThicket()
    {
    }

    /**
     * The columns that stand between a foe and what lies past the head, or none while the foe is in their way.
     *
     * @param foeX      the middle of the foe
     * @param halfWidth half as wide as the foe is
     */
    public static List<Column> row(int headX, int headZ, double foeX, double foeZ, double halfWidth, boolean great)
    {
        double dx = foeX - (headX + 0.5);
        double dz = foeZ - (headZ + 0.5);
        boolean alongZ = Math.abs(dx) >= Math.abs(dz);
        if (Math.max(Math.abs(dx), Math.abs(dz)) < 0.5 + halfWidth)
            return List.of();
        var row = new java.util.ArrayList<Column>();
        row.add(new Column(headX, headZ));
        for (int out = 1; out <= (great ? GlebeBalance.GREAT_THICKET_SIDE : GlebeBalance.THICKET_SIDE); out++)
        {
            row.add(alongZ ? new Column(headX, headZ - out) : new Column(headX - out, headZ));
            row.add(alongZ ? new Column(headX, headZ + out) : new Column(headX + out, headZ));
        }
        return List.copyOf(row);
    }

    public static int height(boolean great)
    {
        return great ? GlebeBalance.GREAT_THICKET_HEIGHT : GlebeBalance.THICKET_HEIGHT;
    }
}
