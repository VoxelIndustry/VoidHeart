package net.voxelindustry.voidheart.common.content.portalframe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a formed frame works out from its bounds alone: which side of each frame block faces the interior, where the interior lies, and where whoever
 * comes through lands. Every facing, on a thin and a wide frame.
 */
class PortalFrameShapeTest
{
    private static final BlockPos ORIGIN = new BlockPos(10, -40, 30);

    @ParameterizedTest
    @EnumSource(Direction.class)
    void interiorSides_faceExactlyTheInterior(Direction facing)
    {
        for (int[] size : new int[][] { { 3, 3 }, { 4, 7 }, { 6, 4 } })
        {
            var state = frame(facing, size[0], size[1]);
            var inner = PortalFormer.excludeBorders(state);

            BlockPos.betweenClosedStream(state.getFrom(), state.getTo()).map(BlockPos::immutable).filter(pos -> !inside(pos, inner.getLeft(), inner.getRight())).forEach(pos ->
            {
                var expected = EnumSet.noneOf(Direction.class);
                if (!state.isCorner(pos))
                    for (var side : Direction.values())
                        if (inside(pos.relative(side), inner.getLeft(), inner.getRight()))
                            expected.add(side);

                assertThat(state.interiorSides(pos)).as("%s frame %sx%s at %s", facing, size[0], size[1], pos.toShortString()).isEqualTo(expected);
            });
        }
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void excludeBorders_keepsOnlyTheInteriorInThePlane(Direction facing)
    {
        var state = frame(facing, 4, 6);
        var inner = PortalFormer.excludeBorders(state);
        var across = facing.getAxis();

        assertThat(inner.getLeft().get(across)).isEqualTo(state.getFrom().get(across));
        assertThat(inner.getRight().get(across)).isEqualTo(state.getFrom().get(across));
        long count = BlockPos.betweenClosedStream(inner.getLeft(), inner.getRight()).count();
        assertThat(count).isEqualTo(2 * 4);
        for (var axis : Direction.Axis.values())
        {
            if (axis == across)
                continue;
            assertThat(inner.getLeft().get(axis)).isEqualTo(state.getFrom().get(axis) + 1);
            assertThat(inner.getRight().get(axis)).isEqualTo(state.getTo().get(axis) - 1);
        }
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = { "NORTH", "SOUTH", "EAST", "WEST" })
    void middle_ofAWall_standsInFrontOfItsLowestRow(Direction facing)
    {
        var state = frame(facing, 5, 4);
        var landing = state.middle(facing, false);
        var plane = state.getFrom().get(facing.getAxis());

        assertThat(landing.get(facing.getAxis())).as("one block out on the facing side").isEqualTo(plane + 0.5 + facing.getAxisDirection().getStep());
        assertThat(landing.y).as("feet level with the lowest interior row").isEqualTo(state.getFrom().getY() + 1);
        var width = facing.getClockWise().getAxis();
        assertThat(landing.get(width)).as("centred across").isEqualTo((state.getFrom().get(width) + state.getTo().get(width) + 1) / 2D);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = { "NORTH", "SOUTH", "EAST", "WEST", "UP", "DOWN" })
    void middle_centred_isTheCentreOfTheBlockInFront(Direction facing)
    {
        var state = frame(facing, 5, 5);
        var centre = state.middle(facing, true);
        var expected = Vec3.atCenterOf(BlockPos.containing(
                (state.getFrom().getX() + state.getTo().getX()) / 2D,
                (state.getFrom().getY() + state.getTo().getY()) / 2D,
                (state.getFrom().getZ() + state.getTo().getZ()) / 2D).relative(facing));

        assertThat(centre).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = { "UP", "DOWN" })
    void middle_ofAFloorOrCeiling_isCentredOverIt(Direction facing)
    {
        var state = frame(facing, 5, 3);
        var landing = state.middle(facing, false);

        assertThat(landing.x).isEqualTo(ORIGIN.getX() + 2.5);
        assertThat(landing.z).isEqualTo(ORIGIN.getZ() + 1.5);
        assertThat(landing.y).as(facing == Direction.UP ? "feet one block over the floor" : "head under the ceiling")
                .isEqualTo(ORIGIN.getY() + (facing == Direction.UP ? 1 : -2));
    }

    /**
     * A frame in the plane its facing looks out of, {@code width} along the first other axis and {@code height} along the second.
     */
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

    private static boolean inside(BlockPos pos, BlockPos min, BlockPos max)
    {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }
}
