package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How a noise runs through a warren's speaking horns: the nearest horn within {@link #HEARING} blocks takes it up, and the tubes carry it to every horn
 * within {@link #REACH} of that one, each sounding a little later the further it lies, as the noise runs down the tubes. Each horn that sounds calls the
 * creatures within {@link #CALL_RADIUS} of it to where the noise was made. A horn that sounded stays quiet a while, so a fight near one calls again every
 * few seconds rather than every blow. Pure, so it is unit tested.
 */
public final class HornNetwork
{
    /** How far from a horn a noise is heard. */
    public static final double HEARING = 6;
    /** How far through the tubes a noise carries from the horn that heard it. */
    public static final double REACH = 32;
    /** How far from a sounding horn creatures answer it. */
    public static final double CALL_RADIUS = 12;
    /** How long a horn keeps quiet once it has sounded. */
    public static final int QUIET_TICKS = 100;
    /** How long a called creature keeps making for the noise before giving up. */
    public static final int CALL_TICKS = 400;
    /** How long a horn's throat glows once it sounds. */
    public static final int SOUNDING_TICKS = 30;
    /** How fast a noise runs through the tubes, in blocks a tick. */
    static final double TUBE_SPEED = 4;

    private HornNetwork()
    {
    }

    /** The horn that takes up a noise made here: the nearest within hearing, or null. */
    public static BlockPos hearer(Collection<BlockPos> horns, Vec3 noise)
    {
        BlockPos nearest = null;
        double best = HEARING * HEARING;
        for (var horn : horns)
        {
            double distance = Vec3.atCenterOf(horn).distanceToSqr(noise);
            if (distance <= best)
            {
                best = distance;
                nearest = horn;
            }
        }
        return nearest;
    }

    /** The horns a noise taken up by the hearer carries to, the hearer among them, each with how many ticks it takes to get there. */
    public static Map<BlockPos, Integer> carried(BlockPos hearer, Collection<BlockPos> horns)
    {
        var carried = new LinkedHashMap<BlockPos, Integer>();
        for (var horn : horns)
        {
            double distance = Math.sqrt(horn.distSqr(hearer));
            if (distance <= REACH)
                carried.put(horn, delay(distance));
        }
        return carried;
    }

    static int delay(double distance)
    {
        return (int) Math.ceil(distance / TUBE_SPEED);
    }
}
