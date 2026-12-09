package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How the Windward Monastery's Lammergeier flies, apart from the world so it can be tested. It circles over its terraces, lines up a dive on whoever stands
 * in the open, swoops, carries its catch up and lets it fall, and lands by the fallen to feed. A gust is its tailwind: it lines up upwind and dives with it,
 * faster. Whatever shelters from a gust shelters from it too: a roof overhead, or a wall on the side it comes from.
 */
public final class LammergeierFlight
{
    public enum Phase
    {
        /** Circling its terraces, looking down for prey in the open. */
        CIRCLE,
        /** Climbing to where its dive starts. */
        LINE_UP,
        /** Swooping on its prey. */
        DIVE,
        /** Carrying its catch up, or out over the void, to drop it. */
        CARRY,
        /** On the ground by what it dropped, feeding: slow, and open to blows. */
        FEED,
        /** Taking off and climbing back to its circle. */
        RISE
    }

    public static final int HEALTH = 90;
    /** Its talons as it seizes, and its beak as it feeds. */
    public static final float GRAB_DAMAGE = 4;
    public static final float PECK_DAMAGE = 4;
    public static final int PECK_INTERVAL = 25;

    /** How far round its home it circles, and how fast, in blocks a tick. */
    public static final double CIRCLE_RADIUS = 9;
    public static final double CIRCLE_SPEED = 0.32;
    /** How far it looks for prey from its circle, across and below. */
    public static final double SIGHT = 36;
    public static final double SIGHT_BELOW = 28;
    public static final int LOOK_INTERVAL = 10;
    /** How long it rests on its circle between one catch and the next dive, and after a dive that missed. */
    public static final int COOLDOWN_TICKS = 100;
    public static final int MISSED_COOLDOWN_TICKS = 60;

    /** Where its dive starts: this far back from its prey and this high over it. */
    public static final double LINE_UP_BACK = 9;
    public static final double LINE_UP_HEIGHT = 8;
    public static final double LINE_UP_SPEED = 0.45;
    /** How close it must come to where its dive starts. */
    public static final double LINED_UP = 1.5;
    /** It gives up a line-up or a dive that takes longer than this. */
    public static final int LINE_UP_TICKS = 80;
    public static final int DIVE_TICKS = 60;

    /** How fast it dives, and how much faster with a gust behind it. */
    public static final double DIVE_SPEED = 0.7;
    public static final double GUST_DIVE_FACTOR = 1.5;
    /** How close its talons must come to seize. */
    public static final double GRAB_REACH = 1.3;

    /** How high it carries its catch over where it seized it, at least and at most. */
    public static final int FEWEST_CLIMB = 8;
    public static final int MOST_CLIMB = 10;
    public static final double CARRY_SPEED = 0.22;
    /** It lets go once this close to where it meant to drop its catch, or once it has carried it this long. */
    public static final double CARRY_ARRIVED = 0.5;
    public static final int CARRY_TICKS = 140;
    /** How far it looks for open void to carry its catch out over, and how often it does when it finds some. */
    public static final int VOID_REACH = 14;
    public static final double VOID_CHANCE = 0.35;
    /** How deep a column must fall away open before it counts as the void. */
    public static final int VOID_DEPTH = 48;

    /** How long it feeds, how slowly it walks to its catch, and how far its catch may be before it stops looking for it. */
    public static final int FEED_TICKS = 140;
    public static final double WALK_SPEED = 0.06;
    public static final double FEED_REACH = 16;
    /** How long after its drop it waits for its catch to land before giving up on feeding. */
    public static final int LANDING_WAIT = 60;
    public static final double RISE_SPEED = 0.3;

    private LammergeierFlight()
    {
    }

    /**
     * Which way to fly to keep circling its home: along the circle, turning in or out to hold its radius and climbing or sinking to its height.
     */
    public static Vec3 circle(Vec3 self, Vec3 home, double radius)
    {
        var out = new Vec3(self.x - home.x, 0, self.z - home.z);
        if (out.lengthSqr() < 1.0E-4)
            out = new Vec3(1, 0, 0);
        double distance = out.length();
        out = out.scale(1 / distance);
        // Counter-clockwise seen from above, with a pull back onto the circle
        var along = new Vec3(-out.z, 0, out.x);
        double correct = Mth.clamp((radius - distance) / radius, -1, 1);
        double climb = Mth.clamp((home.y - self.y) * 0.1, -0.5, 0.5);
        return along.add(out.scale(correct)).add(0, climb, 0).normalize();
    }

    /**
     * Where its dive on its prey starts: upwind with a gust behind it, otherwise back along the way it already comes from, and high over its prey.
     *
     * @param wind the way a gust over its prey blows, or null
     */
    public static Vec3 diveStart(Vec3 prey, Vec3 self, Direction wind)
    {
        Vec3 back;
        if (wind != null)
            back = new Vec3(-wind.getStepX(), 0, -wind.getStepZ());
        else
        {
            back = new Vec3(self.x - prey.x, 0, self.z - prey.z);
            back = back.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : back.normalize();
        }
        return prey.add(back.scale(LINE_UP_BACK)).add(0, LINE_UP_HEIGHT, 0);
    }

    public static double diveSpeed(boolean gust)
    {
        return DIVE_SPEED * (gust ? GUST_DIVE_FACTOR : 1);
    }

    /**
     * The side its dive comes from, as the way it travels across: the way a gust from that side would blow, so the same shelter keeps it off.
     */
    public static Direction approach(Vec3 from, Vec3 to)
    {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        // Straight down, it comes from no side: only a roof keeps it off, and any wall counts as the side it comes from
        if (dx * dx + dz * dz < 1.0E-4)
            return Direction.NORTH;
        return Direction.getApproximateNearest(dx, 0, dz);
    }

    /**
     * Whether prey at this cell is in the open to a dive coming along {@code travel}: no roof over it and no wall on the side the dive comes from.
     */
    public static boolean exposed(GustWind.CellTest solid, int x, int y, int z, Direction travel)
    {
        return !GustWind.sheltered(solid, x, y, z, travel);
    }

    /** How high over where it seized its catch it carries it, from its own seed. */
    public static int climb(long seed)
    {
        return FEWEST_CLIMB + (int) Long.remainderUnsigned(seed, MOST_CLIMB - FEWEST_CLIMB + 1);
    }

    /**
     * Where it lets go of its catch: over the void if it chose to carry it there, otherwise straight up from where it seized it.
     *
     * @param overVoid a spot at the void's edge level, or null
     */
    public static Vec3 dropPoint(Vec3 seized, Vec3 overVoid, int climb)
    {
        var under = overVoid != null ? overVoid : seized;
        return new Vec3(under.x, seized.y + climb, under.z);
    }

    /** How hard a fall from this high hurts, as the game counts it, to say how a drop ends. */
    public static float fallDamage(double height)
    {
        return (float) Math.max(0, Math.ceil(height - 3));
    }
}
