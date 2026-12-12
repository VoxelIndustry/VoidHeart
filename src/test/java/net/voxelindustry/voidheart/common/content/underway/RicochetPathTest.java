package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RicochetPathTest
{
    private static final double RANGE = 40;

    /**
     * A room 21 long, 3 high and 11 deep, with a stone pillar standing out of its near wall halfway along, six blocks deep. Its far wall is iron where
     * {@code far} says so, everything else round it stone.
     */
    private static RicochetPath.Grid room(java.util.function.IntPredicate far)
    {
        return (x, y, z) ->
        {
            boolean inside = x >= 0 && x <= 20 && y >= 0 && y <= 2 && z >= 0 && z <= 10;
            if (inside)
                return x == 10 && z <= 6 ? RicochetPath.Kind.STONE : RicochetPath.Kind.OPEN;
            if (z == 11 && x >= 0 && x <= 20 && y >= 0 && y <= 2 && far.test(x))
                return RicochetPath.Kind.IRON;
            return RicochetPath.Kind.STONE;
        };
    }

    private static final Vec3 GUNNER = new Vec3(2.5, 1.5, 2.5);

    @Test
    void shootsStraightWhenNothingStandsBetween()
    {
        var path = RicochetPath.find(room(x -> true), GUNNER, new Vec3(8.5, 1.5, 5.5), 2, RANGE);

        assertThat(path).isNotNull();
        assertThat(path.glances()).isEmpty();
    }

    @Test
    void banksOffIronRoundCover()
    {
        // Straight across, the pillar is in the way; the far wall throws the round round it
        var target = new Vec3(18.5, 1.5, 2.5);
        var path = RicochetPath.find(room(x -> true), GUNNER, target, 2, RANGE);

        assertThat(path).isNotNull();
        assertThat(path.glances()).hasSize(1);
        var glance = path.glances().getFirst();
        assertThat(glance.axis()).isEqualTo(2);
        assertThat(glance.sign()).isEqualTo(-1);
        assertThat(glance.z()).isEqualTo(11);
        assertThat(glance.at().z).isEqualTo(11);
        // Angle in, angle out
        var in = glance.at().subtract(GUNNER).normalize();
        var out = target.subtract(glance.at()).normalize();
        assertThat(out.x).isCloseTo(in.x, within(1.0E-9));
        assertThat(out.z).isCloseTo(-in.z, within(1.0E-9));
    }

    @Test
    void stoneSwallowsWhatIronWouldThrow()
    {
        assertThat(RicochetPath.find(room(x -> false), GUNNER, new Vec3(18.5, 1.5, 2.5), 2, RANGE)).isNull();
    }

    @Test
    void aGlanceMustLandOnTheIronItself()
    {
        // Only a rib, one block wide, crosses the stone of the far wall: the round must strike it
        var rib = room(x -> x == 10);

        var onRib = RicochetPath.find(rib, GUNNER, new Vec3(18.5, 1.5, 2.5), 1, RANGE);
        assertThat(onRib).isNotNull();
        assertThat(onRib.glances().getFirst().x()).isEqualTo(10);
        // Mirrored, this one strikes the stone beside it
        assertThat(RicochetPath.find(rib, GUNNER, new Vec3(16.5, 1.5, 2.5), 1, RANGE)).isNull();
    }

    @Test
    void keepsClearOfTheEdgeOfARib()
    {
        // This one would strike the very edge of the rib, where the round could slip past onto the stone
        var rib = room(x -> x == 10);
        double edge = 10 + RicochetPath.EDGE / 2;
        // The bend lies halfway along, so the target sits as far past it as the gunner before it
        var target = new Vec3(2 * edge - GUNNER.x, 1.5, 2.5);

        assertThat(RicochetPath.find(rib, GUNNER, target, 1, RANGE)).isNull();
    }

    @Test
    void reachesNoFurtherThanItsRange()
    {
        assertThat(RicochetPath.find(room(x -> true), GUNNER, new Vec3(18.5, 1.5, 2.5), 2, 20)).isNull();
    }

    // A zigzag tunnel through stone, bending off an iron wall across x = 10 and another across z = 10: the way a round glancing twice would take, and
    // not wide enough for any other
    private static final Vec3 ZIG_FROM = new Vec3(2.5, 1.5, 2.5);
    private static final Vec3 ZIG_FIRST = new Vec3(10, 1.5, 6.25);
    private static final Vec3 ZIG_SECOND = new Vec3(2.5, 1.5, 10);
    private static final Vec3 ZIG_TO = new Vec3(1.5, 1.5, 9.5);
    private static final double ZIG_WIDTH = 0.75;

    private static RicochetPath.Kind zigzag(int x, int y, int z)
    {
        if (y < 0 || y > 2)
            return RicochetPath.Kind.STONE;
        if (x == 10 && z <= 10 || z == 10 && x <= 10)
            return RicochetPath.Kind.IRON;
        var middle = new Vec3(x + 0.5, 1.5, z + 0.5);
        boolean near = RicochetChecks.distanceToSegment(middle, ZIG_FROM, ZIG_FIRST) <= ZIG_WIDTH || RicochetChecks.distanceToSegment(middle, ZIG_FIRST, ZIG_SECOND) <= ZIG_WIDTH
                || RicochetChecks.distanceToSegment(middle, ZIG_SECOND, ZIG_TO) <= ZIG_WIDTH;
        return near && x < 10 && z < 10 ? RicochetPath.Kind.OPEN : RicochetPath.Kind.STONE;
    }

    @Test
    void glancesTwiceWhereOnceWillNotDo()
    {
        assertThat(RicochetPath.find(RicochetPathTest::zigzag, ZIG_FROM, ZIG_TO, 1, RANGE)).isNull();
        var path = RicochetPath.find(RicochetPathTest::zigzag, ZIG_FROM, ZIG_TO, 2, RANGE);
        assertThat(path).isNotNull();
        assertThat(path.glances()).hasSize(2);
        RicochetChecks.checkPath(RicochetPathTest::zigzag, path, "the zigzag");
    }

    @Test
    void aRoundFliesTheWayFound()
    {
        var path = RicochetPath.find(RicochetPathTest::zigzag, ZIG_FROM, ZIG_TO, 2, RANGE);
        assertThat(path).isNotNull();

        var flight = RicochetPath.fly(RicochetPathTest::zigzag, ZIG_FROM, path.heading(), 2, RANGE);

        assertThat(flight.glances()).hasSize(path.glances().size());
        for (int i = 0; i < path.glances().size(); i++)
            assertThat(flight.glances().get(i).at().distanceTo(path.glances().get(i).at())).as("glance %d", i).isLessThan(1.0E-6);
        // The target lies on its last leg, and the round flies on past it into the stone beyond
        var last = flight.glances().getLast().at();
        var end = flight.end();
        assertThat(RicochetChecks.distanceToSegment(ZIG_TO, last, end)).isLessThan(1.0E-6);
        assertThat(flight.struck()).isNotNull();
        assertThat(flight.struckKind()).isEqualTo(RicochetPath.Kind.STONE);
    }

    @Test
    void stoneStopsARound()
    {
        var flight = RicochetPath.fly(room(x -> true), GUNNER, new Vec3(1, 0, 0), 2, RANGE);

        assertThat(flight.glances()).isEmpty();
        assertThat(flight.struck()).containsExactly(10, 1, 2);
        assertThat(flight.struckKind()).isEqualTo(RicochetPath.Kind.STONE);
        assertThat(flight.end().x).isEqualTo(10);
    }

    @Test
    void ironThrowsARoundTwiceAtMost()
    {
        // An iron box: the round glances twice, then stops against the third face it meets
        RicochetPath.Grid box = (x, y, z) -> x >= 0 && x <= 9 && y >= 0 && y <= 9 && z >= 0 && z <= 9 ? RicochetPath.Kind.OPEN : RicochetPath.Kind.IRON;

        var flight = RicochetPath.fly(box, new Vec3(5, 5, 5), new Vec3(1, 0.3, 0.2), 2, 200);

        assertThat(flight.glances()).hasSize(2);
        assertThat(flight.struckKind()).isEqualTo(RicochetPath.Kind.IRON);
        assertThat(flight.points()).hasSize(4);
    }

    @Test
    void aRoundFliesItsRangeInTheOpen()
    {
        RicochetPath.Grid open = (x, y, z) -> RicochetPath.Kind.OPEN;

        var flight = RicochetPath.fly(open, Vec3.ZERO, new Vec3(0, 0, 2), 2, 12);

        assertThat(flight.struck()).isNull();
        assertThat(flight.end().z).isCloseTo(12, within(1.0E-9));
    }
}
