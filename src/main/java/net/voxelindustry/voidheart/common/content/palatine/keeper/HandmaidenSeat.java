package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Collection;

/**
 * A place in the stone a Handmaiden comes out of: the block its stain is centred on, the face of it, and which way is up for it there, straight up on a
 * wall and away from whoever it came for on a floor. Its arms, its body and the hands drawn are all worked out from it in blocks right, up and out. Pure and
 * unit tested.
 */
public record HandmaidenSeat(BlockPos block, Direction face, Direction up)
{
    /** How high over the floor it would sit in a wall, so its mask hangs in reach. */
    public static final int HIGH = 3;
    // What is looked at round a stain for whether it has room: so far to its sides, down and up, and out
    private static final int   ASIDE = 4, DOWN = -2, UP = 4, STEP = 2;
    private static final int[] OUT = { 1, 3 };
    /** How little room it makes do with to show more than its hands. */
    public static final double ROOM = 0.45;
    private static final double FLOOR_WORSE = 4, FAR_WORSE = 0.3;
    private static final int[]  HEIGHTS = { HIGH, HIGH - 1, HIGH + 1, 1 };
    private static final int[]  SIDES = { 0, 4, -4 };
    private static final int    FLOOR_OFF = 5, FLOOR_DROP = 6;

    public static HandmaidenSeat inWall(BlockPos block, Direction face)
    {
        return new HandmaidenSeat(block, face, Direction.UP);
    }

    public boolean isWall()
    {
        return face.getAxis().isHorizontal();
    }

    /** The middle of the stain, on the face. */
    public Vec3 middle()
    {
        return Vec3.atCenterOf(block).add(out().scale(0.5));
    }

    public Vec3 out()
    {
        return face.getUnitVec3();
    }

    public Vec3 upward()
    {
        return up.getUnitVec3();
    }

    public Vec3 right()
    {
        return upward().cross(out());
    }

    /** A place so many blocks right, up and out of the stain's middle. */
    public Vec3 place(double right, double up, double out)
    {
        return middle().add(way(right, up, out));
    }

    public Vec3 place(Vec3 local)
    {
        return place(local.x, local.y, local.z);
    }

    public Vec3 way(double right, double up, double out)
    {
        return right().scale(right).add(upward().scale(up)).add(out().scale(out));
    }

    /** How far right, up and out of the stain's middle a place lies. */
    public Vec3 local(Vec3 place)
    {
        var off = place.subtract(middle());
        return new Vec3(off.dot(right()), off.dot(upward()), off.dot(out()));
    }

    /** Whether stone stands behind a place on its face and none before it. */
    public boolean faced(HallGround ground, double right, double up)
    {
        return solid(ground, right, up, -0.5) && !solid(ground, right, up, 0.5);
    }

    private boolean solid(HallGround ground, double right, double up, double out)
    {
        var at = place(right, up, out);
        return ground.solid((int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z));
    }

    /** How much room it has: how much of the face round it is whole, with nothing standing before it, 0 to 1. */
    public double room(HallGround ground)
    {
        int whole = 0, all = 0;
        for (int right = -ASIDE; right <= ASIDE; right += STEP)
        {
            for (int up = DOWN; up <= UP; up += STEP)
            {
                all++;
                boolean clear = solid(ground, right, up, -0.5);
                for (int out : OUT)
                    clear &= !solid(ground, right, up, out - 0.5);
                if (clear)
                    whole++;
            }
        }
        return (double) whole / all;
    }

    /** The best place to come out near somebody: a wall no further than {@code most} with room round it, or failing one a floor beside them. */
    public static @Nullable HandmaidenSeat near(HallGround ground, Vec3 feet, double most)
    {
        int x = (int) Math.floor(feet.x), y = (int) Math.floor(feet.y + 0.1), z = (int) Math.floor(feet.z);
        HandmaidenSeat best = null;
        double bestWorth = Double.NEGATIVE_INFINITY;
        for (var way : Direction.Plane.HORIZONTAL)
        {
            var aside = way.getClockWise();
            for (int side : SIDES)
            {
                if (side != 0 && !clear(ground, x, y + 1, z, aside, side))
                    continue;
                for (int height : HEIGHTS)
                {
                    var block = wall(ground, x + aside.getStepX() * side, y + height, z + aside.getStepZ() * side, way, most);
                    if (block == null)
                        continue;
                    var seat = inWall(block, way.getOpposite());
                    double worth = seat.room(ground) * 10 - seat.middle().distanceTo(feet) * FAR_WORSE - Math.abs(height - HIGH) - Math.abs(side) * 0.1;
                    if (worth > bestWorth)
                    {
                        bestWorth = worth;
                        best = seat;
                    }
                }
            }
            var floor = floor(ground, x + way.getStepX() * FLOOR_OFF, y, z + way.getStepZ() * FLOOR_OFF);
            if (floor == null)
                continue;
            var seat = new HandmaidenSeat(floor, Direction.UP, way);
            double worth = seat.room(ground) * 10 - FLOOR_WORSE - seat.middle().distanceTo(feet) * FAR_WORSE;
            if (worth > bestWorth)
            {
                bestWorth = worth;
                best = seat;
            }
        }
        return best;
    }

    private static boolean clear(HallGround ground, int x, int y, int z, Direction way, int far)
    {
        for (int step = 1; step <= Math.abs(far); step++)
        {
            int off = far < 0 ? -step : step;
            if (ground.solid(x + way.getStepX() * off, y, z + way.getStepZ() * off))
                return false;
        }
        return true;
    }

    private static @Nullable BlockPos wall(HallGround ground, int x, int y, int z, Direction way, double most)
    {
        if (ground.solid(x, y, z))
            return null;
        for (int far = 1; far <= most; far++)
        {
            int atX = x + way.getStepX() * far, atZ = z + way.getStepZ() * far;
            if (ground.solid(atX, y, atZ))
                return new BlockPos(atX, y, atZ);
        }
        return null;
    }

    private static @Nullable BlockPos floor(HallGround ground, int x, int y, int z)
    {
        if (ground.solid(x, y, z))
            return null;
        for (int down = 1; down <= FLOOR_DROP; down++)
        {
            if (ground.solid(x, y - down, z))
                return new BlockPos(x, y - down, z);
        }
        return null;
    }

    /**
     * Where to sit to mend a hole: beside its mouth in the same face, far enough that the stain is clear of it and near enough that both hands of a pair
     * reach past it, or null where the stone round it has no such place.
     *
     * @param holes every block missing round there, the first the one to mend
     */
    public static @Nullable HandmaidenSeat beside(HallGround ground, Collection<BlockPos> holes, Vec3 foe)
    {
        HandmaidenSeat best = null;
        double bestWorth = Double.NEGATIVE_INFINITY;
        int looked = 0;
        for (var hole : holes)
        {
            if (looked >= LOOKS)
                break;
            for (var face : Direction.values())
            {
                if (face == Direction.DOWN)
                    continue;
                var mouth = hole.relative(face);
                // Its mouth, where the hall begins, not deeper into the hole
                if (holes.contains(mouth) || ground.solid(mouth.getX(), mouth.getY(), mouth.getZ()))
                    continue;
                looked++;
                var up = face == Direction.UP ? Direction.getApproximateNearest(hole.getX() + 0.5 - foe.x, 0, hole.getZ() + 0.5 - foe.z) : Direction.UP;
                if (face == Direction.UP && !up.getAxis().isHorizontal())
                    up = Direction.NORTH;
                var frame = new HandmaidenSeat(hole, face, up);
                for (int right : BESIDE)
                {
                    for (int rise = -5; rise <= 5; rise++)
                    {
                        var at = BlockPos.containing(frame.place(right, rise, -0.5));
                        var seat = new HandmaidenSeat(at, face, up);
                        if (!seat.faced(ground, 0, 0))
                            continue;
                        double room = seat.room(ground);
                        if (room < ROOM)
                            continue;
                        double worth = room * 10 - Math.abs(rise) * 0.4 - Math.abs(Math.abs(right) - 5) * 0.4 + (seat.inReach(ground) ? 4 : 0);
                        if (worth > bestWorth)
                        {
                            bestWorth = worth;
                            best = seat;
                        }
                    }
                }
            }
        }
        return best;
    }

    private static final int   LOOKS = 6;
    private static final int[] BESIDE = { 4, -4, 5, -5, 7, -7 };

    /** Whether somebody could stand under its mask and strike it. */
    boolean inReach(HallGround ground)
    {
        if (!isWall())
            return true;
        for (int down = 2; down <= HIGH + 1; down++)
        {
            if (solid(ground, 0, -down, 3.5))
                return down >= HIGH - 1;
        }
        return false;
    }
}
