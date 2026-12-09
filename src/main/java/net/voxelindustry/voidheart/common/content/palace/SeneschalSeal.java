package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Seneschal's hold on a palace's gated rooms, pure so it is unit tested: which room a creature stands in, the route it walks through them, and how long
 * a seal holds. Seeing a player in the gated room it stands in, it strikes the floor and every gate of the room drops and stays down until it dies or
 * {@link #SEAL_TICKS} pass; then it can't seal again for {@link #COOLDOWN_TICKS}.
 */
public final class SeneschalSeal
{
    /** How long the gates stay down unless it dies first. */
    public static final int SEAL_TICKS = 900;
    /** After the gates rise, before it may seal a room again, so a player who runs has a window. */
    public static final int COOLDOWN_TICKS = 600;
    /** Its halberd's butt raised and brought down on the floor; the gates start down on the blow. */
    public static final int SLAM_TICKS = 16;
    public static final int SLAM_STRIKE = 10;
    /** How often it renews its hold on the gates, well inside a housing's own wait, so they rise soon after it stops. */
    public static final int HOLD_EVERY = 10;
    /** A floor this far under a room's base is still its floor, where the void sagged it. */
    public static final int FLOOR_REACH = 2;
    /** The most rooms on one route, nearest first. */
    public static final int MOST_ON_ROUTE = 4;

    private SeneschalSeal()
    {
    }

    /**
     * A gated room, its walls' bounds in the world, the housings over its doorways and the trap tiles under its coffers.
     */
    public record Room(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, List<BlockPos> housings, List<BlockPos> coffers)
    {
        /** Whether a point stands within its walls, on its floor or over it. */
        public boolean contains(double x, double y, double z)
        {
            int bx = Mth.floor(x);
            int by = Mth.floor(y);
            int bz = Mth.floor(z);
            return bx > minX && bx < maxX && bz > minZ && bz < maxZ && by >= minY - FLOOR_REACH && by <= maxY;
        }

        public double middleX()
        {
            return (minX + maxX + 1) / 2.0;
        }

        public double middleZ()
        {
            return (minZ + maxZ + 1) / 2.0;
        }
    }

    public static @Nullable Room roomAt(List<Room> rooms, double x, double y, double z)
    {
        for (var room : rooms)
        {
            if (room.contains(x, y, z))
                return room;
        }
        return null;
    }

    public static boolean canSeal(long now, long sealedUntil, long cooldownUntil)
    {
        return now >= sealedUntil && now >= cooldownUntil;
    }

    /**
     * Its route from where it was set down: the room it stands in first, then each nearest room not yet on it, up to {@link #MOST_ON_ROUTE}.
     */
    public static List<Room> route(List<Room> rooms, double homeX, double homeY, double homeZ)
    {
        var left = new ArrayList<>(rooms);
        var route = new ArrayList<Room>();
        double x = homeX, z = homeZ;
        var home = roomAt(rooms, homeX, homeY, homeZ);
        if (home != null)
        {
            route.add(home);
            left.remove(home);
            x = home.middleX();
            z = home.middleZ();
        }
        while (!left.isEmpty() && route.size() < MOST_ON_ROUTE)
        {
            Room nearest = null;
            double best = Double.MAX_VALUE;
            for (var room : left)
            {
                double dx = room.middleX() - x;
                double dz = room.middleZ() - z;
                double distance = dx * dx + dz * dz;
                if (distance < best)
                {
                    best = distance;
                    nearest = room;
                }
            }
            route.add(nearest);
            left.remove(nearest);
            x = nearest.middleX();
            z = nearest.middleZ();
        }
        return route;
    }
}
