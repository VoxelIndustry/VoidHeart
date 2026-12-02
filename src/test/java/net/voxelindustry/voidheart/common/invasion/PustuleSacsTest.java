package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PustuleSacsTest
{
    private static List<List<PustuleSacs.Sac>> everyLayout()
    {
        var layouts = new ArrayList<List<PustuleSacs.Sac>>();
        for (var bunch : PustuleSacs.BUNCHES)
        {
            layouts.addAll(bunch.stages());
            layouts.add(bunch.primed());
        }
        return layouts;
    }

    @Test
    void everyBunchGrowsThroughEveryStage()
    {
        assertThat(PustuleSacs.BUNCHES).hasSizeGreaterThanOrEqualTo(16);
        for (var bunch : PustuleSacs.BUNCHES)
        {
            assertThat(bunch.stages()).hasSize(PustuleSacs.STAGES);
            int last = 0;
            for (var stage : bunch.stages())
            {
                assertThat(stage).isNotEmpty();
                int biggest = stage.stream().mapToInt(PustuleSacs.Sac::size).max().orElseThrow();
                assertThat(biggest).as("Each stage swells past the last").isGreaterThan(last);
                last = biggest;
            }
            assertThat(bunch.primed().stream().mapToInt(PustuleSacs.Sac::size).max().orElseThrow()).isGreaterThanOrEqualTo(last);
            assertThat(bunch.palette()).isBetween(0, 1);
        }
    }

    @Test
    void sacsStayInsideTheirBlockAndNeverShareAFaceTheyShow()
    {
        for (var layout : everyLayout())
            for (int i = 0; i < layout.size(); i++)
            {
                var sac = layout.get(i);
                assertThat(PustuleSacs.fits(sac)).as("%s leaves its block", sac).isTrue();
                assertThat(PustuleSacs.clear(sac, layout.subList(0, i))).as("%s shares a face it shows in %s", sac, layout).isTrue();
            }
    }

    @Test
    void ripeBunchesDifferFromOneAnother()
    {
        var shapes = new HashSet<List<PustuleSacs.Sac>>();
        for (var bunch : PustuleSacs.BUNCHES)
            shapes.add(bunch.stages().getLast());
        assertThat(shapes).hasSize(PustuleSacs.BUNCHES.size());
        var mixes = new HashSet<List<Integer>>();
        for (var bunch : PustuleSacs.BUNCHES)
            mixes.add(bunch.stages().getLast().stream().map(PustuleSacs.Sac::size).sorted().toList());
        assertThat(mixes).as("Bunches swell from different mixes of sizes").hasSizeGreaterThanOrEqualTo(6);
    }

    @Test
    void everySacHasItsFaceDrawnApartOnTheSheet()
    {
        var placed = new ArrayList<int[]>();
        for (int drawing = 0; drawing < 2; drawing++)
            for (int size = PustuleSacs.MIN; size <= PustuleSacs.MAX; size++)
            {
                var at = PustuleSacs.face(size, drawing);
                assertThat(at[0] + size).isLessThanOrEqualTo(PustuleSacs.SHEET);
                assertThat(at[1] + size).isLessThanOrEqualTo(PustuleSacs.SHEET);
                for (var other : placed)
                    assertThat(at[0] < other[0] + other[2] && other[0] < at[0] + size && at[1] < other[1] + other[2] && other[1] < at[1] + size)
                            .as("Face %d of drawing %d overlaps another on the sheet", size, drawing).isFalse();
                placed.add(new int[] { at[0], at[1], size });
            }
        for (var layout : everyLayout())
            for (var sac : layout)
                assertThat(sac.size()).isBetween(PustuleSacs.MIN, PustuleSacs.MAX);
    }
}
