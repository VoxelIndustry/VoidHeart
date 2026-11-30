package net.voxelindustry.voidheart.common.content.recollection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

/**
 * Where a recorded building stands when projected. A recording keeps its blocks as they lay in the world, along with the way its recorder faced; laid out
 * again, it is turned so that what lay ahead of the recorder lies ahead of the projector, and stands in front of it: its near row one block ahead, centred
 * across, its floor level with the projector's.
 * <p>
 * Across and ahead are measured in the recording's own frame: across runs to the recorder's right, ahead away from them. A box is its size along the
 * world's x and z when recorded and the way its recorder faced.
 */
public final class BuildFrame
{
    public record Box(int sizeX, int sizeZ, Direction recorded)
    {
        public static Box of(BuildRecording recording)
        {
            return new Box(recording.sizeX(), recording.sizeZ(), recording.facing());
        }
    }

    private BuildFrame()
    {
    }

    /** How wide the building is across its recorder's view. */
    public static int width(Box box)
    {
        return box.recorded().getAxis() == Direction.Axis.Z ? box.sizeX() : box.sizeZ();
    }

    /** How deep it runs away from its recorder. */
    public static int depth(Box box)
    {
        return box.recorded().getAxis() == Direction.Axis.Z ? box.sizeZ() : box.sizeX();
    }

    /** Across and ahead of a cell at dx, dz of the recorded box, counted from the box's left edge and near edge as its recorder saw them. */
    public static int[] local(Box box, int dx, int dz)
    {
        var ahead = box.recorded();
        var right = ahead.getClockWise();
        int across = dx * right.getStepX() + dz * right.getStepZ();
        int along = dx * ahead.getStepX() + dz * ahead.getStepZ();
        int maxX = box.sizeX() - 1, maxZ = box.sizeZ() - 1;
        int acrossMin = Math.min(0, maxX * right.getStepX()) + Math.min(0, maxZ * right.getStepZ());
        int alongMin = Math.min(0, maxX * ahead.getStepX()) + Math.min(0, maxZ * ahead.getStepZ());
        return new int[] { across - acrossMin, along - alongMin };
    }

    /** Where a cell of the recording stands in front of a projector at pos, facing that way. */
    public static BlockPos worldOf(Box box, BlockPos projector, Direction facing, int dx, int dy, int dz)
    {
        var local = local(box, dx, dz);
        int across = local[0] - (width(box) - 1) / 2;
        var right = facing.getClockWise();
        return projector.offset(facing.getStepX() * (1 + local[1]) + right.getStepX() * across, dy,
                facing.getStepZ() * (1 + local[1]) + right.getStepZ() * across);
    }

    public static BlockPos worldOf(BuildRecording recording, BlockPos projector, Direction facing, int dx, int dy, int dz)
    {
        return worldOf(Box.of(recording), projector, facing, dx, dy, dz);
    }

    /** How far a projector facing that way turns the recording's blocks. */
    public static Rotation rotation(Box box, Direction facing)
    {
        return Rotation.values()[Math.floorMod(facing.get2DDataValue() - box.recorded().get2DDataValue(), 4)];
    }

    public static Rotation rotation(BuildRecording recording, Direction facing)
    {
        return rotation(Box.of(recording), facing);
    }
}
