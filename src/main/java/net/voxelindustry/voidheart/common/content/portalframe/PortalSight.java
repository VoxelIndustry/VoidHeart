package net.voxelindustry.voidheart.common.content.portalframe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * How one portal of a pair sees through to the other: the plane of its opening, measured as someone walking into it sees it, and the grid of blocks
 * in front of its partner that the view shows, measured as someone coming out of the partner sees them. A point a step to the right of the near
 * opening's middle is a step to the right of the far one's, so the far side lies behind the near surface as it will lie in front of the traveller.
 * <p>
 * Plane coordinates: {@code across} rightward from the opening's middle, {@code up} upward from it, in blocks. For a floor or a ceiling, up is south.
 * The grid holds {@link #DEPTH} layers of blocks, the first right in front of the far opening, and reaches {@link #MARGIN_ACROSS} and
 * {@link #MARGIN_UP} blocks past it on each side, so the view can look aslant. {@code portal_surface.fsh} reads it with the same constants.
 */
public final class PortalSight
{
    public static final int MARGIN_ACROSS = 5;
    public static final int MARGIN_UP     = 5;
    public static final int DEPTH         = 10;

    private PortalSight()
    {
    }

    /**
     * The opening's upward direction in its plane.
     */
    public static Direction up(Direction facing)
    {
        return facing.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.UP;
    }

    /**
     * Rightward for someone walking into a portal that faces this way, so looking against its facing.
     */
    public static Direction rightLookingIn(Direction facing)
    {
        var right = facing.getOpposite().getUnitVec3i().cross(up(facing).getUnitVec3i());
        return Direction.getNearest(right, Direction.EAST);
    }

    /**
     * Rightward for someone coming out of a portal that faces this way, so looking along its facing.
     */
    public static Direction rightComingOut(Direction facing)
    {
        return rightLookingIn(facing).getOpposite();
    }

    /**
     * The middle of the opening, halfway through the thickness of its interior.
     */
    public static Vec3 middle(PortalFormerState shape)
    {
        var interior = PortalFormer.excludeBorders(shape);
        var min = interior.getLeft();
        var max = interior.getRight();
        return new Vec3((min.getX() + max.getX() + 1) / 2D, (min.getY() + max.getY() + 1) / 2D, (min.getZ() + max.getZ() + 1) / 2D);
    }

    /**
     * How many blocks the opening spans rightward, as seen walking in or coming out alike.
     */
    public static int openWidth(PortalFormerState shape)
    {
        return extent(shape, rightLookingIn(shape.getFacing()).getAxis());
    }

    public static int openHeight(PortalFormerState shape)
    {
        return extent(shape, up(shape.getFacing()).getAxis());
    }

    private static int extent(PortalFormerState shape, Direction.Axis axis)
    {
        var interior = PortalFormer.excludeBorders(shape);
        return interior.getRight().get(axis) - interior.getLeft().get(axis) + 1;
    }

    public static int gridWidth(PortalFormerState far)
    {
        return openWidth(far) + 2 * MARGIN_ACROSS;
    }

    public static int gridHeight(PortalFormerState far)
    {
        return openHeight(far) + 2 * MARGIN_UP;
    }

    /**
     * The block a cell of the grid stands for, in front of the far portal.
     *
     * @param across from 0, the leftmost column as seen coming out
     * @param up     from 0, the lowest row
     * @param depth  from 0, the layer right in front of the opening
     */
    public static BlockPos cell(PortalFormerState far, int across, int up, int depth)
    {
        return cell(middle(far), far.getFacing(), gridWidth(far), gridHeight(far), across, up, depth);
    }

    /**
     * The block a cell of the grid stands for, in front of any far opening: a portal's, or a door's.
     *
     * @param middle     the middle of the far opening, halfway through its thickness
     * @param facing     the way someone comes out of it
     * @param gridWidth  the opening's width plus both margins
     * @param gridHeight the opening's height plus both margins
     */
    public static BlockPos cell(Vec3 middle, Direction facing, int gridWidth, int gridHeight, int across, int up, int depth)
    {
        double fromMiddleAcross = across + 0.5 - gridWidth / 2D;
        double fromMiddleUp = up + 0.5 - gridHeight / 2D;
        var right = rightComingOut(facing);
        var upward = up(facing);
        return BlockPos.containing(
                middle.x + right.getStepX() * fromMiddleAcross + upward.getStepX() * fromMiddleUp + facing.getStepX() * (depth + 1),
                middle.y + right.getStepY() * fromMiddleAcross + upward.getStepY() * fromMiddleUp + facing.getStepY() * (depth + 1),
                middle.z + right.getStepZ() * fromMiddleAcross + upward.getStepZ() * fromMiddleUp + facing.getStepZ() * (depth + 1));
    }

    /**
     * Where a point lies on the near opening's plane, rightward and upward from its middle as seen walking in.
     */
    public static double[] onPlane(PortalFormerState near, Vec3 point)
    {
        var facing = near.getFacing();
        var offset = point.subtract(middle(near));
        var right = rightLookingIn(facing);
        var upward = up(facing);
        return new double[] {
                offset.x * right.getStepX() + offset.y * right.getStepY() + offset.z * right.getStepZ(),
                offset.x * upward.getStepX() + offset.y * upward.getStepY() + offset.z * upward.getStepZ() };
    }
}
