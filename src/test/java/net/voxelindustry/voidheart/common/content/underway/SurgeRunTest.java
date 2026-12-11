package net.voxelindustry.voidheart.common.content.underway;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SurgeRunTest
{
    private static final int HEIGHT = 3;
    private static final int REACH = 24;
    private static final int MAX_WIDTH = 8;

    /** A gallery four blocks across and five tall, its door in the near wall at out 0, running far both ways. */
    private static boolean gallery(int along, int out, int up)
    {
        if (up < 0 || up > 4)
            return false;
        if (out == 0)
            return (along == 0 || along == 1) && up <= 2;
        return out >= 1 && out <= 4;
    }

    @Test
    void crossesTheGalleryThenRunsItsReachAlongIt()
    {
        var run = SurgeRun.of(SurgeRunTest::gallery, HEIGHT, REACH, MAX_WIDTH);

        assertThat(run.width()).isEqualTo(4);
        assertThat(run.slices()).hasSize(1 + 4 + REACH);
        assertThat(run.blocked()).isFalse();
        assertThat(run.slices().getFirst().cells()).as("the doorway, two leaves three high").hasSize(2 * 3);
        assertThat(run.slices().get(1).sweeps()).isFalse();
        assertThat(run.slices().get(5).sweeps()).isTrue();
        assertThat(run.slices().get(5).cells()).as("a slice of the gallery, as tall as the wall of water").hasSize(4 * HEIGHT);
        assertThat(run.slices()).allSatisfy(slice -> assertThat(slice.cells()).allSatisfy(cell -> assertThat(cell[0]).isGreaterThanOrEqualTo(0)));
    }

    @Test
    void stopsAgainstTheGallerysEndWall()
    {
        SurgeRun.Open open = (along, out, up) -> along < 10 && gallery(along, out, up);
        var run = SurgeRun.of(open, HEIGHT, REACH, MAX_WIDTH);

        assertThat(run.blocked()).isTrue();
        assertThat(run.slices()).hasSize(1 + 4 + 8);
        assertThat(run.slices().getLast().cells()).allSatisfy(cell -> assertThat(cell[0]).isEqualTo(9));
    }

    @Test
    void passesADoorwayAcrossTheGallery()
    {
        // The far wall opens in front of the door into a bay beyond
        SurgeRun.Open open = (along, out, up) -> gallery(along, out, up) || out >= 5 && out <= 10 && (along == 0 || along == 1) && up >= 0 && up <= 2;
        var run = SurgeRun.of(open, HEIGHT, REACH, MAX_WIDTH);

        assertThat(run.width()).isEqualTo(4);
        assertThat(run.slices()).noneMatch(slice -> slice.cells().stream().anyMatch(cell -> cell[1] > 4));
    }

    @Test
    void flowsRoundAPillar()
    {
        SurgeRun.Open open = (along, out, up) -> gallery(along, out, up) && !(along == 6 && out >= 2 && out <= 3);
        var run = SurgeRun.of(open, HEIGHT, REACH, MAX_WIDTH);

        var pillar = run.slices().get(run.sliceAt(6, 1));
        assertThat(has(pillar.cells(), 6, 1, 0)).isTrue();
        assertThat(has(pillar.cells(), 6, 2, 0)).isFalse();
        assertThat(has(pillar.cells(), 6, 4, 0)).isTrue();
        assertThat(run.slices().get(run.sliceAt(7, 1)).cells()).hasSize(4 * HEIGHT);
    }

    @Test
    void namesTheSliceAPlaceLiesIn()
    {
        var run = SurgeRun.of(SurgeRunTest::gallery, HEIGHT, REACH, MAX_WIDTH);

        assertThat(run.sliceAt(0, 0)).as("the doorway").isEqualTo(0);
        assertThat(run.sliceAt(1, 3)).as("in front of the door").isEqualTo(3);
        assertThat(run.sliceAt(2, 1)).as("just past the door").isEqualTo(5);
        assertThat(run.sliceAt(-1, 2)).as("behind the way it sweeps").isEqualTo(-1);
        assertThat(run.sliceAt(3, 5)).as("past the far wall").isEqualTo(-1);
        assertThat(run.sliceAt(2 + REACH, 2)).as("past its reach").isEqualTo(-1);
    }

    @Test
    void aDoorOpeningOnAWallGoesNowhere()
    {
        SurgeRun.Open open = (along, out, up) -> out == 0 && (along == 0 || along == 1) && up >= 0 && up <= 2;
        var run = SurgeRun.of(open, HEIGHT, REACH, MAX_WIDTH);

        assertThat(run.width()).isZero();
        assertThat(run.slices()).hasSize(1);
        assertThat(run.blocked()).isTrue();
    }

    private static boolean has(List<int[]> cells, int along, int out, int up)
    {
        return cells.stream().anyMatch(cell -> cell[0] == along && cell[1] == out && cell[2] == up);
    }
}
