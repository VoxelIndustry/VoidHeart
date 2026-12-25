package net.voxelindustry.voidheart.common.content.abomination.wraith;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

class WraithRulesTest
{
    private static final double WIDTH  = 0.9;
    private static final double HEIGHT = 1.4;
    private static final Vec3   FEET   = new Vec3(0.5, 0, 0.5);
    private static final Vec3   EYES   = new Vec3(0.5, 1.2, 0.5);

    /** A floor at y 0 whose blocks are solid where {@code solid} says, none of them open to it where {@code barred} says. */
    private static WraithRules.Ground ground(Predicate<BlockPos> solid, Predicate<BlockPos> barred)
    {
        return ground(solid, barred, WIDTH, HEIGHT);
    }

    private static WraithRules.Ground ground(Predicate<BlockPos> solid, Predicate<BlockPos> barred, double width, double height)
    {
        return new WraithRules.Ground()
        {
            @Override
            public boolean open(BlockPos pos)
            {
                return !solid.test(pos);
            }

            @Override
            public boolean barred(BlockPos pos)
            {
                return barred.test(pos);
            }

            @Override
            public boolean fits(Vec3 feet)
            {
                double half = width / 2 - 1.0E-4;
                return BlockPos.betweenClosedStream(Mth.floor(feet.x - half), Mth.floor(feet.y + 1.0E-4), Mth.floor(feet.z - half), Mth.floor(feet.x + half),
                        Mth.floor(feet.y + height - 1.0E-4), Mth.floor(feet.z + half)).allMatch(this::open);
            }
        };
    }

    private static Predicate<BlockPos> wall(int from, int to)
    {
        return pos -> pos.getY() < 0 || pos.getX() >= from && pos.getX() <= to;
    }

    @Test
    void crossing_givenAWallBetween_thenOutOfItsFarFaceOntoTheFloor()
    {
        var way = WraithRules.crossing(FEET, EYES, new Vec3(12.5, 1.6, 0.5), WIDTH, HEIGHT, ground(wall(3, 5), pos -> false));

        assertThat(way).isNotNull();
        assertThat(way.face()).isEqualTo(Direction.EAST);
        assertThat(way.mark().x).isEqualTo(6);
        assertThat(way.exit()).isEqualTo(new Vec3(6.5, 0, 0.5));
        assertThat(way.inside().x).as("gathered behind the face").isLessThan(6 - WIDTH / 2);
    }

    @Test
    void crossing_givenNothingBetween_thenNone()
    {
        assertThat(WraithRules.crossing(FEET, EYES, new Vec3(12.5, 1.6, 0.5), WIDTH, HEIGHT, ground(pos -> pos.getY() < 0, pos -> false))).isNull();
    }

    @Test
    void crossing_givenAWallTooThickOrTooFarOrBarred_thenNone()
    {
        var far = new Vec3(30.5, 1.6, 0.5);
        assertThat(WraithRules.crossing(FEET, EYES, far, WIDTH, HEIGHT, ground(wall(3, 2 + 18), pos -> false))).as("too thick").isNull();
        assertThat(WraithRules.crossing(FEET, EYES, far, WIDTH, HEIGHT, ground(wall(10, 11), pos -> false))).as("too far off").isNull();
        assertThat(WraithRules.crossing(FEET, EYES, far, WIDTH, HEIGHT, ground(wall(3, 5), pos -> pos.getX() == 4))).as("barred within").isNull();
    }

    @Test
    void crossing_givenTwoWalls_thenOnlyTheFirst()
    {
        var way = WraithRules.crossing(FEET, EYES, new Vec3(14.5, 1.6, 0.5), WIDTH, HEIGHT, ground(wall(3, 3).or(wall(8, 8)), pos -> false));

        assertThat(way).isNotNull();
        assertThat(way.exit().x).isEqualTo(4.5);
    }

    @Test
    void crossing_givenAGapTooSmallToStandIn_thenItCountsAsWall()
    {
        // Two walls with a slot between them, open at eye level alone
        Predicate<BlockPos> solid = pos -> pos.getY() < 0 || pos.getX() == 3 || pos.getX() == 5 || pos.getX() == 4 && pos.getY() != 1;
        var way = WraithRules.crossing(FEET, EYES, new Vec3(12.5, 1.6, 0.5), WIDTH, HEIGHT, ground(solid, pos -> false));

        assertThat(way).isNotNull();
        assertThat(way.exit().x).isEqualTo(6.5);
    }

    @Test
    void crossing_givenNoFloorBeyond_thenNone()
    {
        Predicate<BlockPos> solid = pos -> pos.getY() < 0 && pos.getX() < 6 || pos.getX() >= 3 && pos.getX() <= 5;
        assertThat(WraithRules.crossing(FEET, EYES, new Vec3(12.5, 1.6, 0.5), WIDTH, HEIGHT, ground(solid, pos -> false))).isNull();
    }

    @Test
    void burst_givenAWallWithinReach_thenRightBeyondIt()
    {
        var out = WraithRules.burst(new Vec3(2.5, 0, 0.5), new Vec3(1, 0, 0), WIDTH, 3, false, ground(wall(3, 8), pos -> false, WIDTH, 3));

        assertThat(out).isNotNull();
        assertThat(out.x).isBetween(9 + WIDTH / 2, 9 + WIDTH / 2 + 0.26);
        assertThat(out.y).isZero();
    }

    @Test
    void crossing_givenABarredBlockOffTheLineOfSight_thenNoneThroughIt()
    {
        var far = new Vec3(12.5, 1.6, 0.5);
        assertThat(WraithRules.crossing(FEET, EYES, far, WIDTH, HEIGHT, ground(wall(3, 5), pos -> pos.getX() == 4 && pos.getY() == 0))).as("at its feet").isNull();
        assertThat(WraithRules.crossing(FEET, EYES, far, 1.9, HEIGHT, ground(wall(3, 5), pos -> pos.getX() == 4 && pos.getZ() == 1, 1.9, HEIGHT))).as("at its side").isNull();
        assertThat(WraithRules.crossing(FEET, EYES, far, WIDTH, HEIGHT, ground(wall(3, 5), pos -> pos.getY() < 0 || pos.getZ() == 1))).as("only touched").isNotNull();
    }

    @Test
    void burst_givenABarredBlockBesideItsMiddle_thenNone()
    {
        var feet = new Vec3(1.9, 0, 0.5);
        var east = new Vec3(1, 0, 0);
        assertThat(WraithRules.burst(feet, east, 1.9, HEIGHT, false, ground(wall(3, 5), pos -> false, 1.9, HEIGHT))).as("plain stone").isNotNull();
        assertThat(WraithRules.burst(feet, east, 1.9, HEIGHT, false, ground(wall(3, 5), pos -> pos.getX() == 4 && pos.getZ() == 1, 1.9, HEIGHT))).as("barred").isNull();
    }

    @Test
    void burst_givenAFloorABlockHigherBeyond_thenOntoIt()
    {
        Predicate<BlockPos> solid = pos -> pos.getY() < 0 || pos.getX() >= 3 && (pos.getX() <= 5 || pos.getY() < 1);
        var out = WraithRules.burst(new Vec3(2.5, 0, 0.5), new Vec3(1, 0, 0), WIDTH, HEIGHT, false, ground(solid, pos -> false));

        assertThat(out).isNotNull();
        assertThat(out.y).isEqualTo(1);
    }

    @Test
    void burst_givenNoWallTooThickOrBarred_thenNone()
    {
        var feet = new Vec3(2.5, 0, 0.5);
        var east = new Vec3(1, 0, 0);
        assertThat(WraithRules.burst(feet, east, WIDTH, HEIGHT, false, ground(pos -> pos.getY() < 0, pos -> false))).as("no wall").isNull();
        assertThat(WraithRules.burst(feet, east, WIDTH, HEIGHT, false, ground(wall(3, 16), pos -> false))).as("too thick").isNull();
        assertThat(WraithRules.burst(feet, east, WIDTH, HEIGHT, false, ground(wall(3, 5), pos -> pos.getX() == 5 && pos.getY() == 1))).as("barred").isNull();
    }

    @Test
    void burst_givenADropBeyond_thenOnlyForABodyThatFlies()
    {
        Predicate<BlockPos> solid = pos -> pos.getY() < 0 && pos.getX() < 6 || pos.getX() >= 3 && pos.getX() <= 5;
        var feet = new Vec3(2.5, 0, 0.5);
        var east = new Vec3(1, 0, 0);
        assertThat(WraithRules.burst(feet, east, WIDTH, HEIGHT, false, ground(solid, pos -> false))).isNull();
        assertThat(WraithRules.burst(feet, east, WIDTH, HEIGHT, true, ground(solid, pos -> false))).isNotNull();
    }
}
