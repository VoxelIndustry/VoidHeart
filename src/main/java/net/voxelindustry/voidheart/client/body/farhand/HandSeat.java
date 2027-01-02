package net.voxelindustry.voidheart.client.body.farhand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Where a far hand comes out to reach a block, ground before it first, then a neighbour, then a wall, and with nothing there at all the air. */
public record HandSeat(Vec3 at, Direction out, boolean hung)
{
    /** How far to the side of a block's middle a hand comes up before it, so that it doesn't hide the face it works. */
    private static final double ASIDE = 0.2;
    /** How far from a wall a hand on the ground before it comes up, over the middle of that ground. */
    private static final double BACK = 0.05;
    /** How far from a neighbour's middle toward the block a hand comes out of it. */
    private static final double TOWARD = 0.12;
    /** How high over its stain a hand aims, and how far inside the edges of the face it touches it keeps. */
    private static final double AIM_UP = 0.55, INSET = 0.2;
    private static final double TOUCH_GAP = 0.03;
    /** How near and how far from its stain a hand may still touch something without moving. */
    private static final double NEAREST = 0.4, FARTHEST = 1.15;

    public interface Land
    {
        boolean holds(BlockPos at, Direction face);

        boolean open(BlockPos at);
    }

    public static HandSeat beside(Land land, BlockPos target, Direction face, Vec3 eye, boolean right)
    {
        var before = target.relative(face);
        var sides = sides(target, face, eye, right);
        boolean upright = face.getAxis().isHorizontal();
        if (upright && land.open(before) && land.holds(before.below(), Direction.UP))
            return grounded(before, face, sides.getFirst(), false);
        var level = level(land, target, face, sides);
        var wall = land.open(before) ? wall(land, before, face, sides) : null;
        var found = upright && wall != null || level == null ? wall : level;
        if (found != null)
            return found;
        return upright ? grounded(before, face, sides.getFirst(), true) : level(target, face, sides.getFirst(), true);
    }

    private static @Nullable HandSeat wall(Land land, BlockPos before, Direction face, List<Direction> sides)
    {
        for (var side : sides)
            if (land.holds(before.relative(side), side.getOpposite()))
                return new HandSeat(Vec3.atCenterOf(before).relative(side, 0.5).relative(face, BACK), side.getOpposite(), false);
        return null;
    }

    private static @Nullable HandSeat level(Land land, BlockPos target, Direction face, List<Direction> sides)
    {
        for (var side : sides)
            if (land.holds(target.relative(side), face) && land.open(target.relative(side).relative(face)))
                return level(target, face, side, false);
        return null;
    }

    private static HandSeat grounded(BlockPos before, Direction face, Direction side, boolean hung)
    {
        return new HandSeat(Vec3.atBottomCenterOf(before).relative(face, BACK).relative(side, ASIDE), Direction.UP, hung);
    }

    private static HandSeat level(BlockPos target, Direction face, Direction side, boolean hung)
    {
        return new HandSeat(Vec3.atCenterOf(target).relative(face, 0.5).relative(side, 1 - TOWARD), face, hung);
    }

    private static List<Direction> sides(BlockPos target, Direction face, Vec3 eye, boolean right)
    {
        var look = Vec3.atCenterOf(target).subtract(eye);
        var ahead = face.getAxis().isHorizontal() ? face.getOpposite() : Direction.getApproximateNearest(look.x, 0, look.z);
        if (ahead.getAxis().isVertical())
            ahead = Direction.NORTH;
        var hand = right ? ahead.getClockWise() : ahead.getCounterClockWise();
        var sides = new ArrayList<Direction>(List.of(hand, hand.getOpposite()));
        if (face.getAxis().isHorizontal())
            sides.addAll(List.of(Direction.DOWN, Direction.UP));
        else
            sides.addAll(List.of(ahead.getOpposite(), ahead));
        return sides;
    }

    public Vec3 touch(BlockPos target, Direction face)
    {
        var aim = at.relative(out, AIM_UP);
        var on = new Vec3(Mth.clamp(aim.x, target.getX() + INSET, target.getX() + 1 - INSET), Mth.clamp(aim.y, target.getY() + INSET, target.getY() + 1 - INSET),
                Mth.clamp(aim.z, target.getZ() + INSET, target.getZ() + 1 - INSET));
        double plane = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 + TOUCH_GAP : -TOUCH_GAP;
        return on.with(face.getAxis(), face.getAxis().choose(target.getX(), target.getY(), target.getZ()) + plane);
    }

    /** Whether a hand already out here can put itself to another block without going back in first. */
    public boolean reaches(Land land, BlockPos target, Direction face)
    {
        if (!stands(land) || cell().equals(target))
            return false;
        var touch = touch(target, face);
        double far = touch.distanceTo(at);
        return far >= NEAREST && far <= FARTHEST && touch.subtract(at).dot(out.getUnitVec3()) > 0;
    }

    /** Whether there is still room here, and still something under the stain if there was. */
    public boolean stands(Land land)
    {
        var cell = cell();
        return land.open(cell) && (hung || land.holds(cell.relative(out.getOpposite()), out));
    }

    public BlockPos cell()
    {
        return BlockPos.containing(at.relative(out, 0.01));
    }
}
