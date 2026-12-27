package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * How a scorpion's body lies, turned smoothly from the floor onto a wall and back: which way it points and where the middle of its feet is, seen from the
 * middle of its box's bottom. Its box never turns, only this does. Both sides keep one, since its riders sit by it. Pure and unit tested.
 */
public final class ScorpionFrame
{
    private static final float  TURN = 0.3F;
    private static final double MOVE = 0.35;
    /** How much of a step up or down is still to be taken up each tick, so stairs don't jolt whoever rides. */
    private static final double STEP_KEPT = 0.6;
    private static final double STEP_LEAST = 0.3, STEP_MOST = 1.6;
    private static final double SWING_OUT = 0.15;
    /** How far it goes over a wall in a tick for it to turn that way. */
    private static final double HEADING_FROM = 0.02;

    private final Quaternionf lies = new Quaternionf(), lay = new Quaternionf();
    private Vec3    offset = Vec3.ZERO, offsetBefore = Vec3.ZERO;
    private Vec3    heading = new Vec3(0, 1, 0);
    private double  step;
    private double  kneel, kneelBefore;
    private double  out, outBefore;
    private boolean set;

    /**
     * @param wall    which way the wall it clings to lies, or null on the floor
     * @param moved   how far it went this tick
     * @param grounded whether it stood on the floor both before and after
     * @param lowered how low it holds itself, 0 to 1, kneeling at the last
     */
    public void tick(float yaw, @Nullable Direction wall, Vec3 moved, boolean grounded, double lowered)
    {
        lay.set(lies);
        offsetBefore = offset;
        kneelBefore = kneel;
        kneel += Mth.clamp(lowered - kneel, -0.12, 0.12);

        outBefore = out;
        out += Mth.clamp((wall == null ? 0 : 1) - out, -SWING_OUT, SWING_OUT);

        step = grounded && Math.abs(moved.y) >= STEP_LEAST && Math.abs(moved.y) <= STEP_MOST ? step - moved.y : step;
        step *= STEP_KEPT;

        var wanted = new Quaternionf();
        var place = Vec3.ZERO;
        if (wall == null)
        {
            wanted.rotationY(-yaw * Mth.DEG_TO_RAD);
            heading = new Vec3(0, 1, 0);
        }
        else
        {
            var into = wall.getUnitVec3();
            var over = moved.subtract(into.scale(moved.dot(into)));
            // Backing down it keeps its head up
            if (over.length() > HEADING_FROM && over.normalize().y > -0.8)
                heading = heading.lerp(over.normalize(), 0.25).normalize();
            // Round an inner corner it may still head straight out of the new wall
            var along = heading.subtract(into.scale(heading.dot(into)));
            heading = along.length() > HEADING_FROM ? along.normalize() : new Vec3(0, 1, 0);
            wanted.set(turned(heading, into.scale(-1)));
            place = into.scale(WIDTH / 2).add(0, HEIGHT / 2, 0);
        }
        if (!set)
        {
            lies.set(wanted);
            lay.set(wanted);
            offset = offsetBefore = place;
            set = true;
            return;
        }
        // On the floor it already turns no faster than its yaw does
        if (wall == null && angle(lies, wanted) < 0.35F)
            lies.set(wanted);
        else
            lies.slerp(wanted, TURN);
        offset = offset.lerp(place, MOVE);
    }

    private static float angle(Quaternionf one, Quaternionf other)
    {
        return 2 * (float) Math.acos(Math.min(1, Math.abs(one.dot(other))));
    }

    /** The turn that points a body's front one way and its back's upside another, square to it. */
    static Quaternionf turned(Vec3 ahead, Vec3 up)
    {
        var left = up.cross(ahead);
        return new Matrix3f(left.toVector3f(), up.toVector3f(), ahead.toVector3f()).getNormalizedRotation(new Quaternionf());
    }

    /** How it lies, from pointing south on level ground. */
    public Quaternionf turn(float partialTicks)
    {
        return lay.slerp(lies, partialTicks, new Quaternionf());
    }

    /** Where the middle of its feet is drawn from its position, a step it is still taking up and its kneeling included. */
    public Vec3 offset(float partialTicks)
    {
        var up = new Vector3f(0, 1, 0).rotate(turn(partialTicks));
        double down = Mth.lerp(partialTicks, kneelBefore, kneel) * KNEEL;
        return offsetBefore.lerp(offset, partialTicks).add(-up.x * down, step - up.y * down, -up.z * down);
    }

    public ScorpionGait.Stance stance(Vec3 position)
    {
        var ahead = new Vec3(new Vector3f(0, 0, 1).rotate(lies));
        var up = new Vec3(new Vector3f(0, 1, 0).rotate(lies));
        return new ScorpionGait.Stance(position.add(offset), ahead, up, ahead.cross(up));
    }

    /** How far its seats have swung out from its back for its riders to see past it on a wall, in blocks. */
    public float seatsOut(float partialTicks)
    {
        return (float) (Mth.lerp(partialTicks, outBefore, out) * SEATS_OUT);
    }

    /** A rider's place from its position, given along the body and up from its feet. */
    public Vec3 seat(double along, double over)
    {
        return place(new Vec3(0, over + out * SEATS_OUT, along), 1);
    }

    /** Where a part of its body is from its position, given from the middle of its feet: +x to its left, +y up and +z ahead. */
    public Vec3 place(Vec3 own, float partialTicks)
    {
        return offset(partialTicks).add(way(own, partialTicks));
    }

    public Vec3 way(Vec3 own, float partialTicks)
    {
        return new Vec3(own.toVector3f().rotate(turn(partialTicks)));
    }

    /** A way in the world as its body has it. */
    public Vec3 own(Vec3 way)
    {
        return new Vec3(way.toVector3f().rotate(new Quaternionf(lies).conjugate()));
    }
}
