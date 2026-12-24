package net.voxelindustry.voidheart.common.content.palatine.keeper;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;

/**
 * Where a Pallbearer has room: ground under each of its four feet and nothing standing where its body is carried. Pure and unit tested, asked of the plans
 * where one is posted and of the world where one walks.
 */
public final class PallbearerBody
{
    /** How far over or under the ground at its middle a foot may stand, and how far off its place. */
    public static final int    FOOT_SPAN  = 5;
    public static final double FOOT_STRAY = 3;

    /** The body as it is carried, from its rump to its mask, sampled every so many blocks along, aside and up. */
    private static final double REAR = -11, FRONT = 15, ALONG_STEP = 2;
    private static final double ASIDE = 2, UNDER = 4.5, OVER = 2;

    private PallbearerBody()
    {
    }

    /**
     * Where the middle of its mask hangs: {x, y, z}.
     *
     * @param height how high its back is carried over {@code y}
     * @param turned how far its neck is turned from the way its body faces, in degrees
     */
    public static double[] mask(double x, double y, double z, double yaw, double height, double turned)
    {
        var neck = PallbearerGait.place(x, z, yaw, NECK_ALONG, 0);
        var ahead = PallbearerGait.place(neck[0], neck[1], yaw + Math.clamp(turned, -NECK_TURN, NECK_TURN), MASK_AHEAD, 0);
        return new double[] { ahead[0], y + height - MASK_DROP, ahead[1] };
    }

    /** Whether it could stand with its middle over a place, the ground there at {@code y}, turned a way. */
    public static boolean fits(HallGround ground, double x, double y, double z, double yaw)
    {
        for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
        {
            var rest = PallbearerGait.rest(leg, x, z, yaw);
            if (ground.footing(rest[0], y, rest[1], FOOT_SPAN, FOOT_STRAY) == null)
                return false;
        }
        for (double along = REAR; along <= FRONT; along += ALONG_STEP)
        {
            for (double aside = -ASIDE; aside <= ASIDE; aside += ASIDE)
            {
                var at = PallbearerGait.place(x, z, yaw, along, aside);
                int blockX = (int) Math.floor(at[0]), blockZ = (int) Math.floor(at[1]);
                for (double up = STAND_HEIGHT - UNDER; up <= STAND_HEIGHT + OVER; up += 2)
                {
                    if (ground.solid(blockX, (int) Math.floor(y + up), blockZ))
                        return false;
                }
            }
        }
        return true;
    }
}
