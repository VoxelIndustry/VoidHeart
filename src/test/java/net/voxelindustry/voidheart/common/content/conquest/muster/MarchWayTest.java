package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MarchWayTest
{
    /** Blocks filled in a floor of height 0, seen by a body so wide and tall. */
    private static final class Yard implements Ground
    {
        private final Set<List<Integer>> blocks = new HashSet<>();
        private final double width, height;

        private Yard(double width, double height)
        {
            this.width = width;
            this.height = height;
        }

        private Yard fill(int x0, int y0, int z0, int x1, int y1, int z1)
        {
            for (int x = x0; x <= x1; x++)
                for (int y = y0; y <= y1; y++)
                    for (int z = z0; z <= z1; z++)
                        blocks.add(List.of(x, y, z));
            return this;
        }

        private boolean fits(double x, double y, double z)
        {
            double half = width / 2 - 1e-6;
            for (int bx = (int) Math.floor(x - half); bx <= Math.floor(x + half); bx++)
                for (int bz = (int) Math.floor(z - half); bz <= Math.floor(z + half); bz++)
                    for (int by = (int) Math.floor(y + 1e-6); by <= Math.floor(y + height - 1e-6); by++)
                        if (by < 0 || blocks.contains(List.of(bx, by, bz)))
                            return false;
            return true;
        }

        @Override
        public double stand(double x, double z, double from)
        {
            for (int y = (int) Math.floor(from + CLIMB); y >= from - DROP; y--)
                if (fits(x, y, z) && !fits(x, y - 1, z))
                    return y;
            return Double.NaN;
        }
    }

    private static Yard men()
    {
        return new Yard(0.8, 1.95);
    }

    private static final Vec3 FROM = new Vec3(0.5, 0, 0.5), TO = new Vec3(20.5, 0, 0.5);

    private static double length(List<MarchWay.Point> way)
    {
        double length = 0;
        for (int i = 1; i < way.size(); i++)
            length += way.get(i).at().distanceTo(way.get(i - 1).at());
        return length;
    }

    @Test
    void overOpenGroundItRunsStraightTwoAbreast()
    {
        for (var to : List.of(TO, new Vec3(17.5, 0, 9.5), new Vec3(-3.5, 0, -20.5)))
        {
            var way = MarchWay.find(men(), 0.8, FROM, to);
            assertThat(way.whole()).isTrue();
            assertThat(way.points()).allMatch(MarchWay.Point::wide);
            assertThat(length(way.points())).isCloseTo(FROM.distanceTo(to), org.assertj.core.data.Offset.offset(1.0));
            assertThat(way.points().getLast().at().distanceTo(to)).isLessThan(0.6);
        }
    }

    @Test
    void itsPointsLieEvenlyAndNeverJump()
    {
        var yard = men().fill(8, 0, -6, 8, 3, 4).fill(14, 0, -2, 14, 3, 12);
        var way = MarchWay.find(yard, 0.8, FROM, TO).points();
        for (int i = 1; i < way.size(); i++)
            assertThat(way.get(i).at().distanceTo(way.get(i - 1).at())).isBetween(0.2, 0.75);
        assertThat(way).allMatch(point -> yard.stands(point.at().x, point.at().z, point.at().y));
    }

    @Test
    void itGoesRoundAWallAndThroughAGapInIt()
    {
        var round = MarchWay.find(men().fill(10, 0, -4, 10, 3, 4), 0.8, FROM, TO);
        assertThat(round.whole()).isTrue();
        assertThat(length(round.points())).isBetween(21.0, 26.0);
        var gap = MarchWay.find(men().fill(10, 0, -30, 10, 3, 2).fill(10, 0, 4, 10, 3, 30), 0.8, FROM, TO);
        assertThat(gap.whole()).isTrue();
        assertThat(gap.points().stream().filter(point -> !point.wide()).toList()).as("only the gap is walked one behind the other").isNotEmpty()
                .allMatch(point -> Math.abs(point.at().x - 10.5) < 2);
    }

    @Test
    void ofTwoWaysItTakesTheOneWithRoomForTwo()
    {
        var yard = men().fill(10, 0, -30, 10, 3, -1).fill(10, 0, 1, 10, 3, 1).fill(10, 0, 5, 10, 3, 30);
        assertThat(MarchWay.find(yard, 0.8, FROM, TO).points().stream().filter(point -> Math.abs(point.at().x - 10.5) < 0.6)).isNotEmpty().allMatch(point -> point.at().z > 2);
    }

    @Test
    void aWallAcrossStopsItAsNearAsItCanCome()
    {
        var way = MarchWay.find(men().fill(10, 0, -40, 10, 3, 40), 0.8, FROM, TO);
        assertThat(way.whole()).isFalse();
        assertThat(way.points().getLast().at().x).isBetween(8.0, 10.0);
    }

    @Test
    void whatIsTooLargeForAWayFindsNone()
    {
        var walls = List.of(new int[] { 10, 0, -40, 10, 3, 2 }, new int[] { 10, 0, 4, 10, 3, 40 });
        var large = new Yard(1.7, 1.6);
        walls.forEach(wall -> large.fill(wall[0], wall[1], wall[2], wall[3], wall[4], wall[5]));
        assertThat(MarchWay.find(large, 1.7, FROM, TO).whole()).isFalse();
        large.blocks.removeIf(block -> block.get(2) == 2);
        assertThat(MarchWay.find(large, 1.7, FROM, TO).whole()).isTrue();
    }

    @Test
    void itClimbsStairsAndNotWalls()
    {
        var stairs = men();
        for (int step = 0; step < 4; step++)
            stairs.fill(8 + step, 0, -40, 40, step, 40);
        var up = MarchWay.find(stairs, 0.8, FROM, TO.add(0, 4, 0));
        assertThat(up.whole()).isTrue();
        assertThat(up.points().getLast().at().y).isEqualTo(4);
        assertThat(MarchWay.find(men().fill(8, 0, -40, 40, 1, 40), 0.8, FROM, TO.add(0, 2, 0)).whole()).isFalse();
        assertThat(MarchWay.find(men().fill(8, 0, -40, 40, 1, 40), 0.8, TO.add(0, 2, 0), FROM).whole()).as("but it can drop two").isTrue();
    }

    // On it -----------------------------------------------------------------------------------------------------------

    @Test
    void aColumnClosesUpThroughAGapAndNobodyStandsInAnother()
    {
        var way = MarchWay.find(men().fill(10, 0, -30, 10, 3, 2).fill(10, 0, 4, 10, 3, 30), 0.8, FROM, TO).points();
        var trail = new Trail(way, 0);
        while (trail.left() > 0)
        {
            trail.step(Trail.PACE);
            for (int one = 0; one < 6; one++)
                for (int other = 0; other < one; other++)
                {
                    var a = MusterRanks.slot(one, 6, true);
                    var b = MusterRanks.slot(other, 6, true);
                    if (trail.head().distanceTo(FROM) > 10)
                        assertThat(trail.spot(a).at().distanceTo(trail.spot(b).at())).isGreaterThan(0.95);
                }
        }
        assertThat(trail.head().distanceTo(TO)).isLessThan(0.6);
    }

    @Test
    void aTrailLedAnotherWayGoesOnFromItsHead()
    {
        var trail = new Trail(MarchWay.find(men(), 0.8, FROM, TO).points(), 6.3);
        var head = trail.head();
        trail.lead(MarchWay.find(men(), 0.8, head, new Vec3(6.5, 0, 12.5)).points());
        assertThat(trail.head().distanceTo(head)).isLessThan(0.6);
        while (trail.left() > 0)
            trail.step(1);
        assertThat(trail.head().z).isGreaterThan(11);
        assertThat(trail.spot(new MusterRanks.Slot(0.5, 1)).yaw()).isCloseTo(0, org.assertj.core.data.Offset.offset(20F));
    }
}
