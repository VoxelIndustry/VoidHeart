package net.voxelindustry.voidheart.common.invasion.keep.apostle;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class HallUnmakingTest
{
    private static final long[] SEEDS = { 1, 2, 3, 4, 77, -9_000_000_000L, 123_456_789 };

    @Test
    void theHallStandsWholeUnturnedOnEveryTurn()
    {
        for (long seed : SEEDS)
            assertThat(HallUnmaking.of(KeepPlan.of(seed)).whole(0)).as("seed %d", seed).isTrue();
    }

    @Test
    void everyUnitMayTurnAlone()
    {
        for (long seed : SEEDS)
        {
            var hall = HallUnmaking.of(KeepPlan.of(seed));
            assertThat(hall.units()).hasSize(11);
            for (var unit : hall.units())
                assertThat(hall.stranded(1 << unit.index())).as("seed %d, %s %d", seed, unit.kind(), unit.index()).isNull();
        }
    }

    @Test
    void unitsNeverShareAPlace()
    {
        var hall = HallUnmaking.of(KeepPlan.of(5));
        var seen = new IntOpenHashSet();
        for (var unit : hall.units())
        {
            for (int place : unit.places())
                assertThat(seen.add(place)).as("place %d of %s %d", place, unit.kind(), unit.index()).isTrue();
        }
    }

    @Test
    void eachBodyTurnsAboutItsPivotOntoWhereItLands()
    {
        for (long seed : SEEDS)
        {
            var hall = HallUnmaking.of(KeepPlan.of(seed));
            for (var unit : hall.units())
            {
                int[] before = unit.body(false);
                int[] after = unit.body(true);
                assertThat(before).as("%s %d", unit.kind(), unit.index()).isNotEmpty().hasSameSizeAs(after);
                var landed = new IntOpenHashSet();
                for (int at : after)
                    landed.add(unit.places()[at]);
                for (int at : before)
                {
                    int place = unit.places()[at];
                    double[] moved = rotate(KeepPlan.x(place) + 0.5, KeepPlan.y(place) + 0.5, KeepPlan.z(place) + 0.5, unit);
                    int to = KeepPlan.pack((int) Math.floor(moved[0]), (int) Math.floor(moved[1]), (int) Math.floor(moved[2]));
                    assertThat(landed.contains(to)).as("seed %d, %s %d: %d %d %d turns to %.2f %.2f %.2f", seed, unit.kind(), unit.index(),
                            KeepPlan.x(place), KeepPlan.y(place), KeepPlan.z(place), moved[0], moved[1], moved[2]).isTrue();
                }
            }
        }
    }

    @Test
    void floorsDropIntoTheHallBelowAndFlightsKeepTheirTreads()
    {
        var hall = HallUnmaking.of(KeepPlan.of(11));
        for (var unit : hall.units())
        {
            for (int at : unit.body(true))
            {
                int y = KeepPlan.y(unit.places()[at]);
                var block = KeepBlock.of(unit.to()[at]);
                switch (unit.kind())
                {
                    case FLOOR -> assertThat(y).isBetween(HallUnmaking.BELOW_FEET + 1, HallUnmaking.FEET - 2);
                    case SCREEN -> assertThat(y).isBetween(HallUnmaking.FEET, HallUnmaking.FEET + HallUnmaking.SCREEN_HEIGHT - 1);
                    case FLIGHT -> assertThat(block).isIn(KeepBlock.STAIRS, KeepBlock.FLOOR, KeepBlock.RAIL);
                }
            }
            if (unit.kind() == HallUnmaking.Kind.FLIGHT)
            {
                // Turned over, its treads climb the other way
                assertThat(treadFacings(unit, true)).isEqualTo(treadFacings(unit, false).stream().map(facing -> (facing + 2) % 4)
                        .collect(java.util.stream.Collectors.toSet()));
            }
        }
    }

    @Test
    void picksNeverLeaveAnyoneStranded()
    {
        var random = new Random(4);
        for (long seed : SEEDS)
        {
            var hall = HallUnmaking.of(KeepPlan.of(seed));
            int busy = 0;
            for (int round = 0; round < 60; round++)
            {
                if (random.nextInt(3) == 0 && busy != 0)
                {
                    // Something folds back, only if what stays turned leaves the hall whole
                    int rest = busy;
                    for (int skip = random.nextInt(Integer.bitCount(busy)); skip > 0; skip--)
                        rest &= rest - 1;
                    int unit = Integer.numberOfTrailingZeros(rest);
                    if (hall.whole(busy & ~(1 << unit)))
                        busy &= ~(1 << unit);
                    continue;
                }
                int pick = hall.pick(busy, 0, random.nextLong());
                if (pick >= 0)
                    busy |= 1 << pick;
                assertThat(hall.whole(busy)).as("seed %d, turned %s", seed, Integer.toBinaryString(busy)).isTrue();
            }
        }
    }

    @Test
    void spotsStandClearOfEveryUnit()
    {
        var hall = HallUnmaking.of(KeepPlan.of(6));
        var touched = new IntOpenHashSet();
        for (var unit : hall.units())
        {
            for (int place : unit.places())
                touched.add(place);
        }
        for (int[] spot : hall.spots())
        {
            for (int y = spot[1] - 1; y <= spot[1] + 2; y++)
                assertThat(touched.contains(KeepPlan.pack(spot[0], y, spot[2]))).as("spot %d %d %d", spot[0], y, spot[2]).isFalse();
        }
    }

    /** Rodrigues' turn of a point about the unit's pivot and axis. */
    private static double[] rotate(double x, double y, double z, HallUnmaking.Unit unit)
    {
        double angle = Math.toRadians(unit.degrees());
        double kx = unit.axis()[0], ky = unit.axis()[1], kz = unit.axis()[2];
        double vx = x - unit.pivot()[0], vy = y - unit.pivot()[1], vz = z - unit.pivot()[2];
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double dot = kx * vx + ky * vy + kz * vz;
        double cx = ky * vz - kz * vy, cy = kz * vx - kx * vz, cz = kx * vy - ky * vx;
        return new double[] {
                vx * cos + cx * sin + kx * dot * (1 - cos) + unit.pivot()[0],
                vy * cos + cy * sin + ky * dot * (1 - cos) + unit.pivot()[1],
                vz * cos + cz * sin + kz * dot * (1 - cos) + unit.pivot()[2] };
    }

    private static java.util.Set<Integer> treadFacings(HallUnmaking.Unit unit, boolean turned)
    {
        int[] codes = turned ? unit.to() : unit.from();
        var facings = new java.util.HashSet<Integer>();
        for (int at : unit.body(turned))
        {
            if (KeepBlock.of(codes[at]) == KeepBlock.STAIRS)
                facings.add(KeepBlock.facing(codes[at]));
        }
        assertThat(facings).as("a flight has treads").isNotEmpty();
        return facings;
    }
}
