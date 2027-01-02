package net.voxelindustry.voidheart.client.body.farhand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class HandSeatTest
{
    private static final BlockPos TARGET = new BlockPos(3, 64, -7);
    private static final Vec3     EYE    = new Vec3(3.5, 65.6, 4);

    /** Whole blocks and nothing else. */
    private static final class Blocks implements HandSeat.Land
    {
        private final Set<BlockPos> full = new HashSet<>();

        private Blocks(BlockPos... full)
        {
            this.full.addAll(Set.of(full));
        }

        @Override
        public boolean holds(BlockPos at, Direction face)
        {
            return full.contains(at);
        }

        @Override
        public boolean open(BlockPos at)
        {
            return !full.contains(at);
        }
    }

    private static Blocks ground()
    {
        var land = new Blocks(TARGET);
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++)
                land.full.add(TARGET.offset(x, -1, z));
        return land;
    }

    @Test
    void comesUpOutOfTheGroundBeforeABlockOnTheSideOfTheHand()
    {
        var right = HandSeat.beside(ground(), TARGET, Direction.SOUTH, EYE, true);
        var left = HandSeat.beside(ground(), TARGET, Direction.SOUTH, EYE, false);
        assertThat(right.out()).isEqualTo(Direction.UP);
        assertThat(right.hung()).isFalse();
        assertThat(right.at().y).isEqualTo(64);
        assertThat(right.cell()).isEqualTo(TARGET.south());
        // Looking north, the right is east
        assertThat(right.at().x).isGreaterThan(TARGET.getX() + 0.5);
        assertThat(left.at().x).isLessThan(TARGET.getX() + 0.5);
    }

    @Test
    void comesOutOfTheWallBesideABlockWithNoGroundBeforeIt()
    {
        var land = new Blocks(TARGET, TARGET.south().east());
        var seat = HandSeat.beside(land, TARGET, Direction.SOUTH, EYE, true);
        assertThat(seat.out()).isEqualTo(Direction.WEST);
        assertThat(seat.cell()).isEqualTo(TARGET.south());
    }

    @Test
    void comesOutOfTheFloorBesideABlockOfIt()
    {
        var seat = HandSeat.beside(ground(), TARGET.below().east(2), Direction.UP, EYE, true);
        assertThat(seat.out()).isEqualTo(Direction.UP);
        assertThat(seat.hung()).isFalse();
        assertThat(seat.cell()).isNotEqualTo(TARGET.below().east(2).above());
    }

    @Test
    void hangsInTheAirBesideABlockAlone()
    {
        for (var face : Direction.values())
        {
            var seat = HandSeat.beside(new Blocks(TARGET), TARGET, face, EYE, true);
            assertThat(seat.hung()).as("%s", face).isTrue();
            assertThat(seat.stands(new Blocks(TARGET))).as("%s", face).isTrue();
        }
    }

    @Test
    void itsHandAlwaysComesToTheBlock()
    {
        var random = new Random(5);
        for (int i = 0; i < 4000; i++)
        {
            var land = new Blocks(TARGET);
            for (var near : BlockPos.betweenClosed(TARGET.offset(-2, -2, -2), TARGET.offset(2, 2, 2)))
                if (random.nextInt(5) == 0)
                    land.full.add(near.immutable());
            var face = Direction.getRandom(net.minecraft.util.RandomSource.create(i));
            land.full.remove(TARGET.relative(face));
            var seat = HandSeat.beside(land, TARGET, face, EYE, random.nextBoolean());
            var touch = seat.touch(TARGET, face).subtract(seat.at());
            assertThat(touch.length()).as("%s on %s", seat, face).isBetween(0.25, 1.3);
            assertThat(touch.dot(seat.out().getUnitVec3())).as("%s on %s comes out of its stain", seat, face).isGreaterThan(0);

            var pose = HandPose.touching(seat.out(), touch.toVector3f());
            assertThat(pose.tip().distance(touch.toVector3f())).as("%s on %s ends at what it touches", seat, face).isLessThan(0.2F);
        }
    }

    @Test
    void goesOnToWhatIsNearWithoutGoingBackIn()
    {
        var land = ground();
        var seat = HandSeat.beside(land, TARGET, Direction.SOUTH, EYE, true);
        land.full.add(TARGET.above());
        land.full.add(TARGET.east());
        assertThat(seat.reaches(land, TARGET, Direction.SOUTH)).isTrue();
        assertThat(seat.reaches(land, TARGET.east(), Direction.SOUTH)).isTrue();
        assertThat(seat.reaches(land, TARGET.west(4), Direction.SOUTH)).isFalse();
        // Set down where the hand itself is
        assertThat(seat.reaches(land, TARGET.south(), Direction.SOUTH)).isFalse();
        land.full.add(TARGET.south());
        assertThat(seat.stands(land)).isFalse();
    }
}
