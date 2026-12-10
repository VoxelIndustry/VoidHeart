package net.voxelindustry.voidheart.client.curse;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.client.screen.MawFlesh.*;
import static org.assertj.core.api.Assertions.assertThat;

class TabernacleShapeTest
{
    // A single chest's 27 slots, and a double chest's 54, in cells
    private static final int COLUMNS = 82;
    private static final int ROWS    = 28;

    @Test
    void everyCellIsColoured()
    {
        for (int rows : new int[] { ROWS, 55 })
            for (long seed = 0; seed < 20; seed++)
                for (int color : TabernacleShape.grid(COLUMNS, rows, seed))
                    assertThat(color >>> 24).isEqualTo(0xFF);
    }

    @Test
    void teethHangFromBothLips()
    {
        for (long seed = 0; seed < 20; seed++)
        {
            int[] cells = TabernacleShape.grid(COLUMNS, ROWS, seed);
            assertThat(bones(cells, 0, ROWS / 2)).as("upper teeth, seed " + seed).isGreaterThan(COLUMNS / 2);
            assertThat(bones(cells, ROWS / 2, ROWS)).as("lower teeth, seed " + seed).isGreaterThan(COLUMNS / 2);
        }
    }

    @Test
    void theMiddleOfTheGulletIsDarkAndTheEdgesFlesh()
    {
        int[] cells = TabernacleShape.grid(COLUMNS, ROWS, 7);
        int gullet = 0;
        int middle = ROWS / 2;
        for (int column = 0; column < COLUMNS; column++)
        {
            if (TabernacleShape.gullet(cells[middle * COLUMNS + column]) || cells[middle * COLUMNS + column] == FLESH_DARK)
                gullet++;
            assertThat(TabernacleShape.gullet(cells[column])).as("top row").isFalse();
            assertThat(TabernacleShape.gullet(cells[(ROWS - 1) * COLUMNS + column])).as("bottom row").isFalse();
        }
        assertThat(gullet).isGreaterThan(COLUMNS / 3);
    }

    @Test
    void everyToothIsOutlinedFromTheGullet()
    {
        int[] cells = TabernacleShape.grid(COLUMNS, ROWS, 3);
        for (int row = 0; row < ROWS; row++)
            for (int column = 1; column < COLUMNS - 1; column++)
            {
                int here = cells[row * COLUMNS + column];
                if (here != BONE && here != BONE_SHADE)
                    continue;
                assertThat(TabernacleShape.gullet(cells[row * COLUMNS + column - 1])).isFalse();
                assertThat(TabernacleShape.gullet(cells[row * COLUMNS + column + 1])).isFalse();
            }
    }

    private static int bones(int[] cells, int fromRow, int toRow)
    {
        int count = 0;
        for (int row = fromRow; row < toRow; row++)
            for (int column = 0; column < COLUMNS; column++)
            {
                int color = cells[row * COLUMNS + column];
                if (color == BONE || color == BONE_SHADE)
                    count++;
            }
        return count;
    }
}
