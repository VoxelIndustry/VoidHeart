package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance.*;

/**
 * How a Handmaiden's arms and mask lie, in blocks right, up and out of its stain ({@link HandmaidenSeat}): its shoulders, where each hand rests on the stone,
 * and where an elbow stands. An arm is ink and grows out of the stone as its hand goes, so one held near is short and never folds far out. Pure and unit
 * tested, so the arms drawn end in the hands that are struck.
 */
public final class HandmaidenArms
{
    // How much longer an arm is than the way it spans, which is what bends it
    private static final double SLACK = 0.6;
    private static final double SHORTEST = 0.2;
    /** Where its hands rest, the upper pair, the middle one and the lower one. */
    private static final double[][] RESTS = { { 6.2, 5.6 }, { 8.6, 1 }, { 5.4, -2.4 } };
    private static final double RESTING = 0.35;
    private static final double[] CLOSER = { 1, 0.8, 0.6, 0.45, 0.3 };
    // How far its shoulders are out of the stone hidden and bared
    private static final double HIDDEN = -0.7, BARED = 1.5;

    private HandmaidenArms()
    {
    }

    /** -1 for a hand on its left as it looks out of the stone, 1 on its right; as {@link HandmaidenSeat#right} counts. */
    public static int side(int hand)
    {
        return hand % 2 == 0 ? -1 : 1;
    }

    /** 0 for its upper pair to 2 for its lower. */
    public static int row(int hand)
    {
        return hand / 2;
    }

    public static Vec3 shoulder(int hand, double bared)
    {
        return new Vec3(side(hand) * (0.9 + 0.6 * bared), (1 - row(hand)) * 1.3 + 0.3 * bared, HIDDEN + (BARED - HIDDEN) * bared);
    }

    /** The middle of its mask: hung low before a wall, or stooped low over a floor. */
    public static Vec3 mask(boolean wall, double bared)
    {
        return wall ? new Vec3(0, -0.4 * bared, -2.5 + 6.7 * bared) : new Vec3(0, -3.6 * bared, -2.5 + 5 * bared);
    }

    /** Where a hand rests on the stone, drawn in toward the stain until there is stone under it. */
    public static Vec3 rest(HallGround ground, HandmaidenSeat seat, int hand)
    {
        var rest = RESTS[row(hand)];
        for (double closer : CLOSER)
        {
            double right = side(hand) * rest[0] * closer, up = rest[1] * closer;
            if (seat.faced(ground, right, up))
                return new Vec3(right, up, RESTING);
        }
        return new Vec3(side(hand) * 0.8, (1 - row(hand)) * 0.8, RESTING);
    }

    /** How long each of an arm's bones is to reach so far. */
    public static double bone(double far)
    {
        return Math.max(Math.max(SHORTEST, far / 2), Math.min(BONE, far * SLACK));
    }

    /** Where an elbow stands, off the middle of the way from shoulder to hand toward {@code pole}. */
    public static Vec3 elbow(Vec3 shoulder, Vec3 hand, Vec3 pole)
    {
        var way = hand.subtract(shoulder);
        double far = way.length();
        var middle = shoulder.add(way.scale(0.5));
        double bone = bone(far);
        double off = Math.sqrt(Math.max(0, bone * bone - far * far / 4));
        if (far < 1e-6)
            return middle.add(pole.normalize().scale(off));
        var along = way.scale(1 / far);
        var aside = pole.subtract(along.scale(pole.dot(along)));
        // A pole along the arm says nothing of which way it bends
        if (aside.lengthSqr() < 1e-6)
            aside = Math.abs(along.y) < 0.9 ? new Vec3(0, 1, 0).subtract(along.scale(along.y)) : new Vec3(1, 0, 0).subtract(along.scale(along.x));
        return middle.add(aside.normalize().scale(off));
    }

    /** Which way an elbow stands: off the stone, and out to its own side. */
    public static Vec3 pole(int hand, Vec3 at)
    {
        return new Vec3(side(hand) * 0.8, 0.5 * (1 - row(hand)) + 0.2, at.z > 2 ? 0.15 : 1.1);
    }

    /** Whether hands closing on a place close on somebody whose middle is there. */
    static boolean closes(Vec3 closed, Vec3 on)
    {
        return Math.hypot(on.x - closed.x, on.z - closed.z) <= CLOSE_WIDE && Math.abs(on.y - closed.y) <= CLOSE_HIGH;
    }

    /** Takes a hand toward a place, slowing as it comes to it. */
    public static Vec3 toward(Vec3 from, Vec3 to, double speed)
    {
        var way = to.subtract(from);
        double far = way.length();
        double go = Math.min(speed, Math.max(far * 0.35, 0.05));
        return far <= go ? to : from.add(way.scale(go / far));
    }
}
