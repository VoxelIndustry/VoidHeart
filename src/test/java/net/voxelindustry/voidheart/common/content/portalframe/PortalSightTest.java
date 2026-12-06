package net.voxelindustry.voidheart.common.content.portalframe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class PortalSightTest
{
    private static final BlockPos ORIGIN = new BlockPos(-7, 64, 12);

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = { "NORTH", "SOUTH", "EAST", "WEST" })
    void right_ofAWall_isClockwiseComingOut(Direction facing)
    {
        assertThat(PortalSight.rightComingOut(facing)).isEqualTo(facing.getClockWise());
        assertThat(PortalSight.rightLookingIn(facing)).isEqualTo(facing.getCounterClockWise());
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void basis_isPerpendicular(Direction facing)
    {
        var right = PortalSight.rightLookingIn(facing);
        var up = PortalSight.up(facing);
        assertThat(right.getAxis() != facing.getAxis() && right.getAxis() != up.getAxis() && up.getAxis() != facing.getAxis()).isTrue();
    }

    @Test
    void throughAFloor_rightStaysRightUnderTheCeiling()
    {
        assertThat(PortalSight.rightComingOut(Direction.DOWN)).isEqualTo(PortalSight.rightLookingIn(Direction.UP));
        assertThat(PortalSight.rightComingOut(Direction.UP)).isEqualTo(PortalSight.rightLookingIn(Direction.DOWN));
        assertThat(PortalSight.up(Direction.UP)).isEqualTo(PortalSight.up(Direction.DOWN));
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void gridMiddle_firstLayer_holdsTheLanding(Direction facing)
    {
        var shape = frame(facing, 5, 7);
        int width = PortalSight.gridWidth(shape), height = PortalSight.gridHeight(shape);
        assertThat(width).isEqualTo(3 + 2 * PortalSight.MARGIN_ACROSS);
        assertThat(height).isEqualTo(5 + 2 * PortalSight.MARGIN_UP);

        var landing = BlockPos.containing(shape.middle(facing, true));
        assertThat(PortalSight.cell(shape, width / 2, height / 2, 0)).isEqualTo(landing);
        assertThat(PortalSight.cell(shape, width / 2, height / 2, 3)).isEqualTo(landing.relative(facing, 3));
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void grid_runsRightAndUp_asSeenComingOut(Direction facing)
    {
        var shape = frame(facing, 5, 5);
        var base = PortalSight.cell(shape, 4, 4, 0);
        assertThat(PortalSight.cell(shape, 5, 4, 0)).isEqualTo(base.relative(PortalSight.rightComingOut(facing)));
        assertThat(PortalSight.cell(shape, 4, 5, 0)).isEqualTo(base.relative(PortalSight.up(facing)));
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void onPlane_measuresFromTheMiddle_asSeenWalkingIn(Direction facing)
    {
        var shape = frame(facing, 6, 5);
        var middle = PortalSight.middle(shape);
        var right = PortalSight.rightLookingIn(facing);
        var up = PortalSight.up(facing);
        var point = middle.add(Vec3.atLowerCornerOf(right.getUnitVec3i()).scale(1.5)).add(Vec3.atLowerCornerOf(up.getUnitVec3i()).scale(-0.5));
        var plane = PortalSight.onPlane(shape, point);
        assertThat(plane[0]).isEqualTo(1.5);
        assertThat(plane[1]).isEqualTo(-0.5);
        assertThat(PortalSight.openWidth(shape) * PortalSight.openHeight(shape)).isEqualTo(4 * 3);
    }

    private static PortalFormerState frame(Direction facing, int width, int height)
    {
        var to = switch (facing.getAxis())
        {
            case Z -> ORIGIN.offset(width - 1, height - 1, 0);
            case X -> ORIGIN.offset(0, height - 1, width - 1);
            case Y -> ORIGIN.offset(width - 1, 0, height - 1);
        };
        return new PortalFormerState(ORIGIN, to, facing);
    }
}
