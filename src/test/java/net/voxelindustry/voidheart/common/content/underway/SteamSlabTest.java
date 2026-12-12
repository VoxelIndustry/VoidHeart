package net.voxelindustry.voidheart.common.content.underway;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SteamSlabTest
{
    /** A gallery seen from its main: eight blocks across to the far wall, five tall under the main and one more under the middle of the vault. */
    private static boolean gallery(int along, int out, int up)
    {
        if (out >= 8)
            return false;
        return up <= 0 && up >= -4 || up == 1 && out >= 1 && out <= 6;
    }

    @Test
    void fillsTheGalleryAcrossFromTheBurstThreeBlocksDeep()
    {
        var cells = SteamSlab.fill(SteamSlabTest::gallery, 3, 12, 6, 1);

        assertThat(cells.getFirst()).containsExactly(0, 0, 0);
        assertThat(cells).hasSize(3 * (8 * 5 + 6));
        assertThat(cells).allSatisfy(cell -> assertThat(Math.abs(cell[0])).isLessThanOrEqualTo(1));
        assertThat(has(cells, 0, 7, -4)).as("the far corner of the floor").isTrue();
        assertThat(has(cells, -1, 3, 1)).as("the top of the vault").isTrue();
        assertThat(has(cells, 0, 8, 0)).as("the far wall").isFalse();
    }

    @Test
    void spreadsThroughADoorwayOnlyAsFarAsItsReach()
    {
        // A doorway two high in the far wall, before the burst, into a room as wide as the slab
        SteamSlab.Open open = (along, out, up) -> gallery(along, out, up) || out == 8 && along == 0 && up <= -3 && up >= -4 || out > 8 && up <= 0 && up >= -4;
        var cells = SteamSlab.fill(open, 3, 10, 6, 1);

        assertThat(has(cells, 0, 8, -4)).as("the doorway").isTrue();
        assertThat(has(cells, 1, 9, 0)).as("the room beyond").isTrue();
        assertThat(cells).noneMatch(cell -> cell[1] > 10);
        assertThat(cells).noneMatch(cell -> cell[1] == 8 && cell[0] != 0);
    }

    @Test
    void aMainWithNothingOpenAroundItKeepsItsSteam()
    {
        assertThat(SteamSlab.fill((along, out, up) -> false, 3, 12, 6, 1)).hasSize(1);
    }

    private static boolean has(List<int[]> cells, int along, int out, int up)
    {
        return cells.stream().anyMatch(cell -> cell[0] == along && cell[1] == out && cell[2] == up);
    }
}
