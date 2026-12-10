package net.voxelindustry.voidheart.client.curse;

import java.util.Random;

import static net.voxelindustry.voidheart.client.screen.MawFlesh.*;

/**
 * A mouth gaping across a chest's slots, as a grid of two-unit cells in the maw's palette: lumpy lips along the top and bottom, a gullet darkening
 * towards its middle in dithered steps, and rows of crooked teeth on both lips pointing across it, outlined dark.
 */
public final class TabernacleShape
{
    public static final int CELL = 2;

    private static final int   LIP_MIN       = 2;
    private static final int   LIP_MORE      = 2;
    private static final int   CORNER        = 2;
    private static final int   TOOTH_WIDEST  = 3;
    private static final int   TOOTH_TALLEST = 6;
    private static final float TOOTH_REACH   = 0.42F;
    private static final float BROKEN        = 0.18F;

    private TabernacleShape()
    {
    }

    /**
     * The colour of each cell, row by row.
     */
    public static int[] grid(int columns, int rows, long seed)
    {
        var random = new Random(seed);
        int[] cells = new int[columns * rows];

        // How deep each lip runs at each column, lumpy, thickening into the mouth's corners
        int[] upper = new int[columns];
        int[] lower = new int[columns];
        for (int column = 0; column < columns; column++)
        {
            int corner = Math.max(0, CORNER - Math.min(column, columns - 1 - column));
            upper[column] = LIP_MIN + Math.round(hash(column / 3, 0, seed) * LIP_MORE) + corner;
            lower[column] = LIP_MIN + Math.round(hash(column / 3, 1, seed) * LIP_MORE) + corner;
        }

        for (int row = 0; row < rows; row++)
            for (int column = 0; column < columns; column++)
            {
                boolean side = column == 0 || column == columns - 1;
                int fromTop = row;
                int fromBottom = rows - 1 - row;
                int color;
                if (side || fromTop < upper[column] || fromBottom < lower[column])
                {
                    boolean edge = fromTop == upper[column] - 1 || fromBottom == lower[column] - 1;
                    int lump = column / 4 + (fromTop < upper[column] ? 0 : 2);
                    color = edge ? fleshLit(lump) : flesh(lump);
                    if (hash(column, row, seed + 3) < 0.12F)
                        color = FLESH_SPECK;
                }
                else
                {
                    // Darkest at the middle of the gullet, in dithered steps out to its rim
                    float depth = Math.min(fromTop - upper[column], fromBottom - lower[column]) / (rows / 2F);
                    float shade = depth * 3 + bayer(column, row) - 0.5F;
                    color = shade < 0.5F ? GULLET_RIM : shade < 1.5F ? GULLET_MID : GULLET_DEEP;
                }
                cells[row * columns + column] = color;
            }

        teeth(cells, columns, rows, upper, true, random);
        teeth(cells, columns, rows, lower, false, random);
        outline(cells, columns, rows);
        return cells;
    }

    /**
     * Teeth along one lip, each a crooked wedge from its root on the lip to a point across the gullet, a few broken short.
     */
    private static void teeth(int[] cells, int columns, int rows, int[] lip, boolean fromTop, Random random)
    {
        int column = 1 + random.nextInt(2);
        int reach = Math.max(2, Math.min(TOOTH_TALLEST, Math.round(rows * TOOTH_REACH)));
        while (column < columns - 2)
        {
            int width = 2 + random.nextInt(TOOTH_WIDEST - 1);
            int height = Math.max(2, reach - random.nextInt(3));
            if (random.nextFloat() < BROKEN)
                height = Math.max(1, height / 2);
            int lean = random.nextInt(3) - 1;
            for (int step = 0; step < height; step++)
            {
                int across = Math.max(1, Math.round(width * (1 - step / (float) height)));
                int start = column + (width - across + 1) / 2 + (step * lean) / Math.max(1, height - 1);
                int lipAt = lip[Math.min(columns - 1, column + width / 2)];
                int row = fromTop ? lipAt + step : rows - 1 - lipAt - step;
                if (row < 0 || row >= rows)
                    continue;
                for (int x = start; x < start + across && x < columns - 1; x++)
                    cells[row * columns + x] = x == start + across - 1 && across > 1 || step == height - 1 ? BONE_SHADE : BONE;
            }
            column += width + 1 + random.nextInt(2);
        }
    }

    /**
     * Darkens the gullet where it meets a tooth, so each tooth stands out dark-edged as the maw's do.
     */
    private static void outline(int[] cells, int columns, int rows)
    {
        int[] before = cells.clone();
        for (int row = 0; row < rows; row++)
            for (int column = 0; column < columns; column++)
            {
                int here = before[row * columns + column];
                if (!gullet(here))
                    continue;
                if (bone(before, columns, rows, column - 1, row) || bone(before, columns, rows, column + 1, row)
                        || bone(before, columns, rows, column, row - 1) || bone(before, columns, rows, column, row + 1))
                    cells[row * columns + column] = FLESH_DARK;
            }
    }

    private static boolean bone(int[] cells, int columns, int rows, int column, int row)
    {
        if (column < 0 || column >= columns || row < 0 || row >= rows)
            return false;
        int color = cells[row * columns + column];
        return color == BONE || color == BONE_SHADE;
    }

    public static boolean gullet(int color)
    {
        return color == GULLET_RIM || color == GULLET_MID || color == GULLET_DEEP;
    }
}
