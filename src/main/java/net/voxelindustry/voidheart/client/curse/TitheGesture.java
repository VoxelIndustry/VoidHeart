package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.Mth;

/**
 * The tithe's arm creeping over the ground toward someone's feet: it lengthens slowly, follows them as they move and pulls back when they are gone.
 * Lengths in blocks on the ground, from the point under the shoulder to the wrist.
 */
public final class TitheGesture
{
    public static final double EXTEND_PER_TICK  = 0.09;
    public static final double RETRACT_PER_TICK = 0.22;
    // The hand is about a block long, so its claws end at the edge of whoever it reaches for
    public static final double STOP_SHORT       = 1.3;
    public static final double TURN_SHARE       = 0.12;
    public static final double REPLACES_ARM_AT  = 0.6;
    public static final double TOUCH_SLACK      = EXTEND_PER_TICK * 2;

    private static final double UPPER_WIDTH   = 0.4;
    private static final double ELBOW_RADIUS  = 0.23;
    private static final double FORE_WIDTH    = 0.36;
    private static final double WRIST_WIDTH   = 0.26;
    private static final double BEND_SHORT    = Math.toRadians(50);
    private static final double BEND_LONG     = Math.toRadians(14);
    private static final double STRAIGHT_AT   = 6;
    private static final double ELBOW_TREMBLE = 0.04;
    private static final double TREMBLE_SPEED = 0.7;

    private static final double PALM_LENGTH   = 0.36;
    private static final double PALM_BACK     = 0.3;
    private static final double PALM_FRONT    = 0.46;
    private static final int    FINGERS       = 4;
    private static final double FINGER_GAP    = 0.13;
    private static final double FINGER_FIRST  = 0.3;
    private static final double FINGER_SECOND = 0.26;
    private static final double FINGER_WIDTH  = 0.12;
    private static final double CLAW_LENGTH   = 0.2;
    private static final double CLAW_WIDTH    = 0.05;
    private static final double CLAW_HOOK     = 0.8;
    private static final double THUMB_ALONG   = 0.1;
    private static final double THUMB_FIRST   = 0.24;
    private static final double THUMB_SECOND  = 0.18;
    private static final double THUMB_CLOSED  = Math.toRadians(30);
    private static final double THUMB_OPEN    = Math.toRadians(70);
    private static final double SPREAD_CLOSED = Math.toRadians(8);
    private static final double SPREAD_OPEN   = Math.toRadians(24);
    private static final double CURL_CLOSED   = Math.toRadians(40);
    private static final double CURL_OPEN     = Math.toRadians(6);
    private static final double GRASP_SPEED   = 0.09;

    private double length;
    private boolean touching;
    private double headingX = 1;
    private double headingZ;

    public double length()
    {
        return length;
    }

    public boolean replacesArm()
    {
        return length >= REPLACES_ARM_AT;
    }

    public void reset()
    {
        length = 0;
    }

    public void tick(boolean reaching, double fromX, double fromZ, double toX, double toZ)
    {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        double wanted = reaching ? Math.max(0, distance - STOP_SHORT) : 0;

        if (reaching && distance > 1.0E-3)
        {
            if (length < 1.0E-3)
            {
                headingX = dx / distance;
                headingZ = dz / distance;
            }
            else
            {
                double x = Mth.lerp(TURN_SHARE, headingX, dx / distance);
                double z = Mth.lerp(TURN_SHARE, headingZ, dz / distance);
                double norm = Math.sqrt(x * x + z * z);
                if (norm > 1.0E-4)
                {
                    headingX = x / norm;
                    headingZ = z / norm;
                }
            }
        }

        if (wanted > length)
            length = Math.min(wanted, length + EXTEND_PER_TICK);
        else
            length = Math.max(wanted, length - RETRACT_PER_TICK);
        touching = reaching && wanted > 0 && Math.abs(wanted - length) <= TOUCH_SLACK;
    }

    /**
     * Whether the hand lies on whoever it reaches for, its claws at their feet.
     */
    public boolean touching()
    {
        return touching;
    }

    /**
     * Draws the arm from the given shoulder point as a limb: upper arm and forearm bent at an elbow that juts to {@code elbowSide} and straightens as it
     * reaches further, then a hand whose jointed, clawed fingers clutch and spread as time goes.
     */
    public void draw(TitheCanvas canvas, double fromX, double fromZ, int elbowSide, float time, long seed)
    {
        if (length < 1.0E-3)
            return;
        double phase = (seed & 0xFFFF) / (double) 0xFFFF * Math.PI * 2;
        double sideX = -headingZ * elbowSide;
        double sideZ = headingX * elbowSide;

        double half = length / 2;
        double bend = Mth.lerp(Mth.clamp(length / STRAIGHT_AT, 0, 1), BEND_SHORT, BEND_LONG);
        double jut = half * Math.tan(bend) + ELBOW_TREMBLE * Math.sin(time * TREMBLE_SPEED + phase);
        double elbowX = fromX + headingX * half + sideX * jut;
        double elbowZ = fromZ + headingZ * half + sideZ * jut;
        double wristX = fromX + headingX * length;
        double wristZ = fromZ + headingZ * length;

        canvas.fillStroke(fromX, fromZ, elbowX, elbowZ, UPPER_WIDTH, UPPER_WIDTH);
        canvas.fillDisc(elbowX, elbowZ, ELBOW_RADIUS);
        canvas.fillStroke(elbowX, elbowZ, wristX, wristZ, FORE_WIDTH, WRIST_WIDTH);

        double foreX = wristX - elbowX;
        double foreZ = wristZ - elbowZ;
        double fore = Math.sqrt(foreX * foreX + foreZ * foreZ);
        hand(canvas, wristX, wristZ, fore > 1.0E-4 ? foreX / fore : headingX, fore > 1.0E-4 ? foreZ / fore : headingZ, -elbowSide, grasp(time, phase));
    }

    public static double grasp(float time, double phase)
    {
        return 0.5 + 0.5 * Math.sin(time * GRASP_SPEED + phase);
    }

    private static void hand(TitheCanvas canvas, double wristX, double wristZ, double dirX, double dirZ, int thumbSide, double open)
    {
        double acrossX = -dirZ;
        double acrossZ = dirX;
        double frontX = wristX + dirX * PALM_LENGTH;
        double frontZ = wristZ + dirZ * PALM_LENGTH;
        canvas.fillPolygon(
                new double[] {wristX + acrossX * PALM_BACK / 2, frontX + acrossX * PALM_FRONT / 2, frontX - acrossX * PALM_FRONT / 2, wristX - acrossX * PALM_BACK / 2},
                new double[] {wristZ + acrossZ * PALM_BACK / 2, frontZ + acrossZ * PALM_FRONT / 2, frontZ - acrossZ * PALM_FRONT / 2, wristZ - acrossZ * PALM_BACK / 2},
                4);

        double spread = Mth.lerp(open, SPREAD_CLOSED, SPREAD_OPEN);
        double curl = Mth.lerp(open, CURL_CLOSED, CURL_OPEN);
        double heading = Math.atan2(dirZ, dirX);
        for (int finger = 0; finger < FINGERS; finger++)
        {
            double offset = finger - (FINGERS - 1) / 2.0;
            double baseX = frontX + acrossX * offset * FINGER_GAP;
            double baseZ = frontZ + acrossZ * offset * FINGER_GAP;
            finger(canvas, baseX, baseZ, heading + offset * spread, -Math.signum(offset) * curl, FINGER_FIRST, FINGER_SECOND);
        }

        double thumbX = wristX + dirX * THUMB_ALONG + acrossX * thumbSide * PALM_BACK / 2;
        double thumbZ = wristZ + dirZ * THUMB_ALONG + acrossZ * thumbSide * PALM_BACK / 2;
        finger(canvas, thumbX, thumbZ, heading + thumbSide * Mth.lerp(open, THUMB_CLOSED, THUMB_OPEN), -thumbSide * curl, THUMB_FIRST, THUMB_SECOND);
    }

    /**
     * Two joints and a hooked claw, each bent further by {@code curl} toward the middle of the hand.
     */
    private static void finger(TitheCanvas canvas, double x, double z, double angle, double curl, double first, double second)
    {
        double knuckleX = x + Math.cos(angle) * first;
        double knuckleZ = z + Math.sin(angle) * first;
        canvas.fillStroke(x, z, knuckleX, knuckleZ, FINGER_WIDTH, FINGER_WIDTH);

        double bent = angle + curl;
        double jointX = knuckleX + Math.cos(bent) * second;
        double jointZ = knuckleZ + Math.sin(bent) * second;
        canvas.fillStroke(knuckleX, knuckleZ, jointX, jointZ, FINGER_WIDTH, FINGER_WIDTH * 0.85);

        double hooked = bent + curl * CLAW_HOOK;
        canvas.fillStroke(jointX, jointZ, jointX + Math.cos(hooked) * CLAW_LENGTH, jointZ + Math.sin(hooked) * CLAW_LENGTH, FINGER_WIDTH * 0.8, CLAW_WIDTH);
    }

    public double palmX(double fromX)
    {
        return fromX + headingX * (length + PALM_LENGTH / 2);
    }

    public double palmZ(double fromZ)
    {
        return fromZ + headingZ * (length + PALM_LENGTH / 2);
    }

    /**
     * The side the elbow should jut to, away from the given point, such as the middle of the body the arm leaves.
     */
    public int sideAwayFrom(double fromX, double fromZ, double awayX, double awayZ)
    {
        return (fromX - awayX) * -headingZ + (fromZ - awayZ) * headingX >= 0 ? 1 : -1;
    }
}
