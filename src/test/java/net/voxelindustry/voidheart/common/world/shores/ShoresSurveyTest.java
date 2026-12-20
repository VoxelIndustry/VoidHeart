package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresSurveyTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L, 77, 2026 };
    /** The most two marks stand apart where at most two between them found no room. */
    private static final double LONGEST_GAP = 3 * ShoresSurvey.STATION / (double) (ShoresSurvey.STAKES + 1) + 2 * ShoresSurvey.NUDGE + 2;

    @Test
    void theSurveyRunsFromTheLandingToTheCamp()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var survey = plan.survey();
            var marks = survey.marks();
            String as = "seed " + seed;
            assertThat(marks).as(as).isNotEmpty();
            var first = marks.getFirst();
            var last = marks.getLast();
            int[] start = survey.start();
            int[] end = survey.end();
            assertThat(first.cairn()).as(as).isTrue();
            assertThat(Math.hypot(first.x() - start[0], first.z() - start[1])).as(as).isLessThanOrEqualTo(ShoresSurvey.NUDGE * Math.sqrt(2));
            assertThat(last.cairn()).as(as).isTrue();
            assertThat(Math.hypot(last.x() - end[0], last.z() - end[1])).as(as).isLessThanOrEqualTo(ShoresSurvey.NUDGE * Math.sqrt(2));
            // The last cairn's rag streams in toward the cold fire
            assertThat(last.facing()).as(as).isEqualTo(Compass.WEST);
            var camp = plan.camp(ShoresLanding.SEALED);
            assertThat(camp.contains(last.x() - ShoresCamp.BLEND - ShoresSurvey.SHORT - ShoresSurvey.NUDGE, last.z())).as(as).isTrue();

            int cairns = 0;
            for (int index = 0; index < marks.size(); index++)
            {
                var mark = marks.get(index);
                if (mark.cairn())
                    cairns++;
                if (index > 0)
                {
                    var before = marks.get(index - 1);
                    assertThat(Math.hypot(mark.x() - before.x(), mark.z() - before.z())).as("%s: the way on from %d %d", as, before.x(), before.z())
                            .isLessThanOrEqualTo(LONGEST_GAP);
                }
            }
            assertThat(cairns).as(as).isGreaterThanOrEqualTo(survey.stations().size() * 3 / 4);
        }
    }

    @Test
    void everyMarkStandsOnBareGroundClearOfEverythingElse()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var survey = plan.survey();
            for (var mark : survey.marks())
            {
                String as = "seed " + seed + " mark at " + mark.x() + " " + mark.z();
                assertThat(VoidShores.dominionAt(mark.x())).as(as).isEqualTo(ShoresLanding.SEALED);
                for (var structure : plan.structures(ShoresLanding.SEALED))
                {
                    if (structure != survey)
                        assertThat(structure.builtSpan(mark.x(), mark.z())).as(as).isNull();
                }
                assertThat(ShoresTerrain.surface(plan, mark.x(), mark.z())).as(as).isEqualTo(mark.y() - 1);
                assertThat(ShoresTerrain.writtenTop(plan, mark.x(), mark.z())).as(as).isEqualTo(mark.y() + mark.height() - 1);
                assertThat(survey.pieceAt(mark.x(), mark.y(), mark.z())).as(as)
                        .isEqualTo(mark.cairn() ? ShoresSurvey.Piece.CAIRN : ShoresSurvey.Piece.STAKE);
                // No two marks stand side by side
                for (var other : survey.marks())
                {
                    if (other != mark)
                        assertThat(Math.max(Math.abs(other.x() - mark.x()), Math.abs(other.z() - mark.z()))).as(as).isGreaterThan(1);
                }
            }
        }
    }

    @Test
    void theSurveyIsLaidTheSameEveryTime()
    {
        var plan = ShoresPlan.of(42);
        var before = new java.util.ArrayList<>(plan.levelling(ShoresLanding.SEALED));
        before.add(plan.wrecks(ShoresLanding.SEALED));
        var clear = new ShoresClear(plan, near -> near == ShoresLanding.SEALED ? before : java.util.List.of());
        var again = ShoresSurvey.lay(clear, plan.camp(ShoresLanding.SEALED));
        assertThat(again.marks()).isEqualTo(plan.survey().marks());
    }
}
