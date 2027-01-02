package net.voxelindustry.voidheart.client.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.Scene.Leg;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.conquest.muster.Departure;
import net.voxelindustry.voidheart.common.content.conquest.muster.MarchWay;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterRanks;
import net.voxelindustry.voidheart.common.content.conquest.muster.Trail;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StagedMarchTest
{
    private static final SceneTimeline TIMELINE = new SceneTimeline(new int[] { 300, 300, 600 });
    private static final BlockPos      PERCH    = new BlockPos(6, 0, 0);
    private static final int           SIZE     = 8;
    private static final Vec3          STARTS   = new Vec3(6.5, 0, 0.5), TURNS = new Vec3(-7.5, 0, 0.5), ENDS = new Vec3(-7.5, 0, 15.5);
    private static final double        HALTS    = SoldierScenes.HALTS;
    private static final Moment        DEPARTS  = new Moment(0, 6), RESUMES = new Moment(1, 80);
    private static final StagedMarch   MARCH    = new StagedMarch(PERCH, Direction.WEST, SIZE, List.of(STARTS, TURNS, ENDS), HALTS, DEPARTS, RESUMES);

    /** Where somebody is at a tick, each leg walked in a straight line at an even pace. */
    private static Vec3 at(Vec3 start, List<Leg> legs, int tick)
    {
        var at = start;
        for (var leg : legs)
        {
            int sets = leg.at().resolve(TIMELINE);
            if (tick < sets)
                return at;
            if (tick < sets + leg.walk())
                return at.lerp(leg.to(), (tick - sets) / (double) leg.walk());
            at = leg.to();
        }
        return at;
    }

    @Test
    void everybodyKeepsToTheRoadsPaceAndNeverLeaps()
    {
        int last = TIMELINE.at(2, 500);
        for (int place = 0; place < SIZE; place++)
        {
            var start = MusterRanks.at(PERCH, Direction.WEST, place);
            var legs = MARCH.soldier(place);
            for (int tick = 1; tick < last; tick++)
                assertThat(at(start, legs, tick).distanceTo(at(start, legs, tick - 1))).as("how far soldier %s goes at %s", place, tick).isLessThan(Trail.PACE * 2);
        }
    }

    @Test
    void nobodySetsOutBeforeTheRanksHaveTurned()
    {
        int sets = DEPARTS.resolve(TIMELINE) + Departure.MARCH;
        for (int place = 0; place < SIZE; place++)
            assertThat(MARCH.soldier(place).getFirst().at().resolve(TIMELINE)).isGreaterThanOrEqualTo(sets);
    }

    @Test
    void whatBarsTheRoadHoldsTheHeadUntilItIsGone()
    {
        int resumes = RESUMES.resolve(TIMELINE);
        var legs = MARCH.head();
        var held = at(MARCH.perched(), legs, resumes - 1);

        assertThat(held.distanceTo(MARCH.along(HALTS, 0))).isCloseTo(held.y, within(1.0E-6));
        assertThat(at(MARCH.perched(), legs, resumes - 30)).isEqualTo(held);
        assertThat(at(MARCH.perched(), legs, resumes + 20).distanceTo(held)).isGreaterThan(1);
    }

    @Test
    void heldUpTheyStandInTwoFilesBehindTheHeadAndComeToTheEndSo()
    {
        for (int tick : new int[] { RESUMES.resolve(TIMELINE) - 1, TIMELINE.at(2, 500) })
        {
            var places = new HashSet<Vec3>();
            for (int place = 0; place < SIZE; place++)
                places.add(at(MusterRanks.at(PERCH, Direction.WEST, place), MARCH.soldier(place), tick));
            assertThat(places).hasSize(SIZE);
            for (var one : places)
                for (var other : places)
                    if (one != other)
                        assertThat(one.distanceTo(other)).isGreaterThan(1);
        }
    }

    @Test
    void aFileGoesRoundACornerOutsideTheRoadsMiddle()
    {
        double corner = STARTS.distanceTo(TURNS);

        assertThat(MARCH.along(corner, 0).distanceTo(TURNS)).isCloseTo(0, within(1.0E-6));
        assertThat(MARCH.along(3, MarchWay.FILE).distanceTo(MARCH.along(3, 0))).isCloseTo(MarchWay.FILE, within(1.0E-6));
        assertThat(MARCH.along(corner, MarchWay.FILE).distanceTo(TURNS)).isCloseTo(MarchWay.FILE * Math.sqrt(2), within(1.0E-6));
        assertThat(MARCH.along(corner + 15, 0).distanceTo(ENDS)).isCloseTo(0, within(1.0E-6));
    }
}
