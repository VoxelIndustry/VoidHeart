package net.voxelindustry.voidheart.common.content.carving;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a carving lies: the faces of a block-aligned panel on a wall, {@code facing} the way those faces look out. The first fragment's block is the middle of the
 * panel's bottom row, and the panel rises from there.
 */
public record CarvingFrame(BlockPos anchor, Direction facing, int blocksWide, int blocksTall)
{
    public static CarvingFrame of(CarvingKind kind, BlockPos anchor, Direction facing)
    {
        return new CarvingFrame(anchor, facing, kind.blocksWide(), kind.blocksTall());
    }

    /** Right as someone facing the wall sees it. */
    public Direction right()
    {
        return facing.getCounterClockWise();
    }

    private int middle()
    {
        return (blocksWide - 1) / 2;
    }

    /**
     * @param column from the left, as the wall is seen
     * @param row    from the top
     */
    public BlockPos block(int column, int row)
    {
        return anchor.relative(right(), column - middle()).above(blocksTall - 1 - row);
    }

    public List<BlockPos> blocks()
    {
        var blocks = new ArrayList<BlockPos>(blocksWide * blocksTall);
        for (int row = 0; row < blocksTall; row++)
            for (int column = 0; column < blocksWide; column++)
                blocks.add(block(column, row));
        return blocks;
    }

    /** @return the block's {column, row}, or null when it is not one of the panel's */
    public int @Nullable [] cellOf(BlockPos pos)
    {
        int dx = pos.getX() - anchor.getX();
        int dz = pos.getZ() - anchor.getZ();
        if (dx * facing.getStepX() + dz * facing.getStepZ() != 0)
            return null;
        var right = right();
        int column = dx * right.getStepX() + dz * right.getStepZ() + middle();
        int row = blocksTall - 1 - (pos.getY() - anchor.getY());
        if (column < 0 || column >= blocksWide || row < 0 || row >= blocksTall)
            return null;
        return new int[] { column, row };
    }

    /**
     * The pixel of the panel a point on one of its faces falls on.
     *
     * @return {u, v}, or null when the face is not one of the panel's
     */
    public int @Nullable [] pixelOf(BlockPos pos, Direction face, Vec3 hit)
    {
        if (face != facing)
            return null;
        var cell = cellOf(pos);
        if (cell == null)
            return null;
        var right = right();
        double along = right.getAxis() == Direction.Axis.X ? hit.x - pos.getX() : hit.z - pos.getZ();
        if (right.getAxisDirection() == Direction.AxisDirection.NEGATIVE)
            along = 1 - along;
        double down = 1 - (hit.y - pos.getY());
        int u = cell[0] * CarvingPattern.PIXELS + clampPixel(along);
        int v = cell[1] * CarvingPattern.PIXELS + clampPixel(down);
        return new int[] { u, v };
    }

    private static int clampPixel(double fraction)
    {
        return Math.clamp((int) Math.floor(fraction * CarvingPattern.PIXELS), 0, CarvingPattern.PIXELS - 1);
    }

    /** The point on the panel's faces at pixel coordinates {@code u, v}, which may be fractional, lifted {@code lift} blocks off the wall. */
    public Vec3 at(double u, double v, double lift)
    {
        var right = right();
        var topLeft = Vec3.atCenterOf(block(0, 0))
                .add(facing.getStepX() * (0.5 + lift), 0.5, facing.getStepZ() * (0.5 + lift))
                .subtract(right.getStepX() * 0.5, 0, right.getStepZ() * 0.5);
        double across = u / CarvingPattern.PIXELS;
        double drop = v / CarvingPattern.PIXELS;
        return topLeft.add(right.getStepX() * across, -drop, right.getStepZ() * across);
    }

    public Vec3 centre()
    {
        return at(blocksWide * CarvingPattern.PIXELS / 2.0, blocksTall * CarvingPattern.PIXELS / 2.0, 0);
    }

    /** Whether the two panels would share a face. */
    public boolean overlaps(CarvingFrame other)
    {
        if (other.facing != facing)
            return false;
        for (var pos : other.blocks())
            if (cellOf(pos) != null)
                return true;
        return false;
    }
}
