package net.voxelindustry.voidheart.common.content.door;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSight;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class DoorCrossingTest
{
    private static final Direction[] HORIZONTAL = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = { "NORTH", "SOUTH", "EAST", "WEST" })
    void walkingAlongTheDoor_comesOutAlongItsPartner(Direction from)
    {
        for (var to : HORIZONTAL)
        {
            assertThat(DoorCrossing.exit(from, from, to)).isEqualTo(to);
            assertThat(DoorCrossing.exit(from.getOpposite(), from, to)).isEqualTo(to.getOpposite());
        }
    }

    @Test
    void theTurnBetweenTheDoors_isKept()
    {
        // A north door leading to an east one turns everyone a quarter clockwise
        assertThat(DoorCrossing.exit(Direction.WEST, Direction.NORTH, Direction.EAST)).isEqualTo(Direction.NORTH);
        assertThat(DoorCrossing.exit(Direction.EAST, Direction.NORTH, Direction.EAST)).isEqualTo(Direction.SOUTH);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = { "NORTH", "SOUTH", "EAST", "WEST" })
    void eachSide_seesTheFarSideItComesOutOn(Direction near)
    {
        for (var far : HORIZONTAL)
        {
            // Standing on the side the door faces, one walks against its facing
            assertThat(DoorCrossing.seenFrom(near, near, far)).isEqualTo(far.getOpposite());
            assertThat(DoorCrossing.seenFrom(near.getOpposite(), near, far)).isEqualTo(far);
        }
    }

    @Test
    void aDoorsGrid_firstLayerMiddle_isTheBlockOneStepOut()
    {
        var lower = new net.minecraft.core.BlockPos(10, 64, -3);
        var middle = DoorSights.middle(lower);
        assertThat(middle).isEqualTo(new Vec3(10.5, 65, -2.5));
        for (var out : HORIZONTAL)
        {
            int across = DoorSights.GRID_WIDTH / 2;
            // Rows from the foot of the grid: the margin, then the door's two
            int up = PortalSight.MARGIN_UP;
            assertThat(PortalSight.cell(middle, out, DoorSights.GRID_WIDTH, DoorSights.GRID_HEIGHT, across, up, 0)).isEqualTo(lower.relative(out));
            assertThat(PortalSight.cell(middle, out, DoorSights.GRID_WIDTH, DoorSights.GRID_HEIGHT, across, up + 1, 2)).isEqualTo(lower.above().relative(out, 3));
        }
    }
}
