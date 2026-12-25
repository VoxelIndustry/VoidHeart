package net.voxelindustry.voidheart.common.content.abomination.wraith;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * How a Wraith body slips out of the way of blows and goes through walls: the times and reaches, and the way through a wall worked out over a
 * {@link Ground}. Pure, so it can be tested without a level.
 */
public final class WraithRules
{
    // Slipping --------------------------------------------------------------------------------------------------------

    /** Ticks a body stays out of phase as a blow goes through it, and nothing else reaches it. */
    public static final int    SLIP_TICKS     = 10;
    /** Ticks from there until another blow can go through it. */
    public static final int    SLIP_COOLDOWN  = 100;
    /** How far around it a missile is looked for, and how many ticks ahead of it, so it goes through rather than glances off. */
    public static final double MISSILE_WATCH  = 6;
    public static final double MISSILE_AHEAD  = 2;

    // Crossing by a stain ---------------------------------------------------------------------------------------------

    /** Ticks its mark spreads on the far face before it steps out, and how long that step takes: a wraith's own. */
    public static final int    STAIN_TICKS    = 60;
    public static final int    EMERGE_TICKS   = 12;
    public static final int    CROSS_COOLDOWN = 120;
    /** Ticks it loses sight of its foe for before it goes through what stands between. */
    public static final int    UNSEEN_TICKS   = 30;
    /** Ticks between looks for a way through a wall. */
    public static final int    LOOK_INTERVAL  = 10;
    /** How far off a wall may stand, and how thick it may be. */
    public static final double CROSS_REACH    = 8;
    public static final double CROSS_DEPTH    = 16;

    // Bursts through a wall under a player ----------------------------------------------------------------------------

    /** Ticks its rider presses it against a wall at a sprint before it goes in. */
    public static final int    PRESS_TICKS    = 8;
    public static final double PRESS_AHEAD    = 0.35;
    public static final double BURST_SPEED    = 0.5;
    public static final double BURST_DEPTH    = 10;
    public static final int    BURST_COOLDOWN = 200;
    /** Ticks after a wall it could not go through before it is tried again. */
    public static final int    REFUSED_TICKS  = 40;

    /** How far below where it comes out there must be ground for a body that cannot fly. */
    public static final int    DROP           = 6;
    static final        double STEP           = 0.25;
    /** What it only touches is not in its way. */
    private static final double EDGE          = 1.0E-4;

    /** The blocks around a body, as its way through a wall needs them. */
    public interface Ground
    {
        /** Whether nothing solid stands in this block. */
        boolean open(BlockPos pos);

        /** Whether nothing goes through this block, however it goes. */
        boolean barred(BlockPos pos);

        /** Whether the body, and whoever rides it, has room with its feet here. */
        boolean fits(Vec3 feet);
    }

    /**
     * A way through one wall by a stain.
     *
     * @param mark   the middle of the stain on the far face
     * @param face   the way that face looks
     * @param inside where the body gathers behind the face while the stain spreads
     * @param exit   where it stands once out
     */
    public record Crossing(Vec3 mark, Direction face, Vec3 inside, Vec3 exit)
    {
    }

    private WraithRules()
    {
    }

    /**
     * The way through the first wall between a body's eyes and where it wants to be, or null when there is none it may take. A gap in the wall too small
     * to stand in counts as wall.
     *
     * @param feet   where the body stands
     * @param width  how wide the body is
     * @param height how tall
     */
    public static @Nullable Crossing crossing(Vec3 feet, Vec3 eyes, Vec3 toward, double width, double height, Ground ground)
    {
        var way = toward.subtract(eyes);
        double length = way.length();
        if (length < 1)
            return null;
        var step = way.scale(STEP / length);
        BlockPos last = null;
        double entered = -1;
        var at = eyes;
        for (double travelled = 0; travelled <= length; travelled += STEP, at = at.add(step))
        {
            var pos = BlockPos.containing(at);
            if (pos.equals(last))
                continue;
            if (ground.barred(pos))
                return null;
            boolean open = ground.open(pos);
            if (entered < 0)
            {
                if (!open)
                {
                    if (travelled > CROSS_REACH)
                        return null;
                    entered = travelled;
                }
            }
            else if (travelled - entered > CROSS_DEPTH)
                return null;
            else if (open && last != null && !ground.open(last))
            {
                var out = comeOut(feet, last, face(last, pos, way), width, height, ground);
                if (out != null)
                    return out;
            }
            last = pos;
        }
        return null;
    }

    /** The face the way leaves a block by, the one it looks along the most when it leaves over an edge. */
    private static Direction face(BlockPos from, BlockPos to, Vec3 way)
    {
        Direction best = null;
        double most = -1;
        for (var axis : Direction.Axis.values())
        {
            int moved = to.get(axis) - from.get(axis);
            double along = Math.abs(way.get(axis));
            if (moved != 0 && along > most)
            {
                most = along;
                best = Direction.fromAxisAndDirection(axis, moved > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
            }
        }
        return best == null ? Direction.UP : best;
    }

    private static @Nullable Crossing comeOut(Vec3 from, BlockPos block, Direction face, double width, double height, Ground ground)
    {
        int farthest = face.getAxis().isVertical() ? 0 : Mth.ceil(width / 2);
        for (int out = 1; out <= 1 + farthest; out++)
        {
            var free = block.relative(face, out);
            // What stands in the way of a wide body right before the face is wall too, but never one it may not go through
            if (ground.barred(free))
                return null;
            for (int down = 0; down <= DROP; down++)
            {
                var feet = free.below(down);
                // It steps out of a wall, never down through a floor under it
                if (down > 0 && !ground.open(feet))
                    break;
                var exit = Vec3.atBottomCenterOf(feet);
                if (!ground.fits(exit) || !stands(feet, ground))
                    continue;
                var inside = inside(block, face, exit, width, height);
                if (barred(from, inside, width, height, ground) || barred(inside, exit, width, height, ground))
                    continue;
                return new Crossing(mark(block, face, exit, height, ground), face, inside, exit);
            }
        }
        return null;
    }

    /** Whether any part of the body, going straight from one place to another, meets a block nothing goes through. */
    static boolean barred(Vec3 from, Vec3 to, double width, double height, Ground ground)
    {
        int steps = Math.max(1, Mth.ceil(from.distanceTo(to) / STEP));
        for (int i = 0; i <= steps; i++)
            if (barred(from.lerp(to, i / (double) steps), width, height, ground))
                return true;
        return false;
    }

    private static boolean barred(Vec3 feet, double width, double height, Ground ground)
    {
        double half = width / 2 - EDGE;
        for (var pos : BlockPos.betweenClosed(Mth.floor(feet.x - half), Mth.floor(feet.y + EDGE), Mth.floor(feet.z - half), Mth.floor(feet.x + half),
                Mth.floor(feet.y + height - EDGE), Mth.floor(feet.z + half)))
            if (ground.barred(pos))
                return true;
        return false;
    }

    private static boolean stands(BlockPos feet, Ground ground)
    {
        return !ground.open(feet.below());
    }

    /** The middle of the stain: level with the body that will step out of it where the wall reaches that low, or else on the block it comes through. */
    private static Vec3 mark(BlockPos block, Direction face, Vec3 exit, double height, Ground ground)
    {
        var middle = block;
        if (face.getAxis().isHorizontal())
        {
            var level = new BlockPos(block.getX(), Mth.floor(exit.y + height / 2), block.getZ());
            if (!ground.open(level) && ground.open(level.relative(face)))
                middle = level;
        }
        return Vec3.atCenterOf(middle).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
    }

    private static Vec3 inside(BlockPos block, Direction face, Vec3 exit, double width, double height)
    {
        var plane = Vec3.atCenterOf(block).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        double behind = width / 2 + 0.1;
        return switch (face)
        {
            case UP -> new Vec3(exit.x, plane.y - height, exit.z);
            case DOWN -> new Vec3(exit.x, plane.y, exit.z);
            case EAST, WEST -> new Vec3(plane.x - face.getStepX() * behind, exit.y, exit.z);
            case NORTH, SOUTH -> new Vec3(exit.x, exit.y, plane.z - face.getStepZ() * behind);
        };
    }

    /**
     * Where a body driven straight into a wall comes out of it, a block higher if the floor beyond is, or null when the wall is too thick, may not be gone
     * through, or leaves nowhere to stand.
     *
     * @param heading where it is driven, along the ground
     * @param flies   whether it needs no ground beyond
     */
    public static @Nullable Vec3 burst(Vec3 feet, Vec3 heading, double width, double height, boolean flies, Ground ground)
    {
        var way = new Vec3(heading.x, 0, heading.z).normalize();
        if (way.lengthSqr() < 0.5)
            return null;
        boolean walled = false;
        for (double travelled = STEP; travelled <= BURST_DEPTH + width; travelled += STEP)
        {
            var at = feet.add(way.scale(travelled));
            if (barred(at, width, height, ground))
                return null;
            if (!walled)
            {
                // Pressed against it, so it begins at once or there is no wall
                if (!ground.fits(at))
                    walled = true;
                else if (travelled > 1)
                    return null;
                continue;
            }
            for (int up = 0; up <= 1; up++)
            {
                var exit = at.add(0, up, 0);
                if (ground.fits(exit) && (flies || landing(exit, ground)) && !barred(feet, exit, width, height, ground))
                    return exit;
            }
        }
        return null;
    }

    private static boolean landing(Vec3 feet, Ground ground)
    {
        var below = BlockPos.containing(feet.x, feet.y - 0.01, feet.z);
        for (int down = 0; down <= DROP; down++)
            if (!ground.open(below.below(down)))
                return true;
        return false;
    }
}
