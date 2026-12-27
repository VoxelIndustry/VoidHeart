package net.voxelindustry.voidheart.common.content.scorpion;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ScorpionFoldTest
{
    private static int ticks(float from, boolean folding)
    {
        int ticks = 0;
        for (float fold = from; folding ? fold < 1 : fold > 0; fold = ScorpionFold.step(fold, folding))
            ticks++;
        return ticks;
    }

    @Test
    void itTakesItsTimeEitherWay()
    {
        assertThat(ticks(0, true)).isBetween(FOLD_TICKS, FOLD_TICKS + 1);
        assertThat(ticks(1, false)).isBetween(UNFOLD_TICKS, UNFOLD_TICKS + 1);
    }

    @Test
    void itsLimbsAreInBeforeItIsSmall()
    {
        assertThat(ScorpionFold.tuck(0)).isZero();
        assertThat(ScorpionFold.size(0)).isEqualTo(1);
        assertThat(ScorpionFold.tuck(1)).isEqualTo(1);
        assertThat(ScorpionFold.size(1)).isCloseTo(ScorpionFold.LEAST, within(1e-5F));
        float size = 1, tuck = 0;
        for (float fold = 0; fold <= 1; fold += 0.01F)
        {
            assertThat(ScorpionFold.size(fold)).isLessThanOrEqualTo(size);
            assertThat(ScorpionFold.tuck(fold)).isGreaterThanOrEqualTo(tuck);
            size = ScorpionFold.size(fold);
            tuck = ScorpionFold.tuck(fold);
            if (size < 0.8F)
                assertThat(tuck).isEqualTo(1);
        }
    }

    @Test
    void aStoreTakesNoMoreThanItHasRoomFor()
    {
        var charge = new ScorpionCharge(CAPACITY - 100);
        assertThat(charge.fill(40)).isEqualTo(40);
        assertThat(charge.fill(CELL_INTAKE)).isEqualTo(60);
        assertThat(charge.fill(CELL_INTAKE)).isZero();
        assertThat(charge.get()).isEqualTo(CAPACITY);
    }

    /** Turned any way, the plate shows each tile of its picture once, its front row on the side it faces. */
    @Test
    void aTurnedDockShowsItsWholePicture()
    {
        int[][] fronts = { { 1, 0 }, { 2, 1 }, { 1, 2 }, { 0, 1 } };
        for (int quarters = 0; quarters < 4; quarters++)
        {
            var tiles = new HashSet<Integer>();
            for (int x = 0; x < 3; x++)
                for (int z = 0; z < 3; z++)
                    tiles.add(ScorpionDatagen.tile(x, z, quarters));
            assertThat(tiles).hasSize(9);
            assertThat(ScorpionDatagen.tile(1, 1, quarters)).isEqualTo(4);
            assertThat(ScorpionDatagen.tile(fronts[quarters][0], fronts[quarters][1], quarters)).as("front, turned " + quarters).isEqualTo(1);
        }
        // Its northwest tile comes to the northeast on a quarter turn clockwise
        assertThat(ScorpionDatagen.tile(2, 0, 1)).isEqualTo(0);
    }
}
