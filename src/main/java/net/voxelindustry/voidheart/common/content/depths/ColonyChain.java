package net.voxelindustry.voidheart.common.content.depths;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The rules of the Still Depths' Colony, a chain of glowing bells adrift over the trench floor, each trailing a curtain of stinging threads. Pure, so
 * they can be tested without a world.
 * <p>
 * It never chases. Its head drifts toward the last noise it heard, or failing that the brightest light it found, and the rest follow it link by link.
 * Cutting a bell from the middle parts the chain in two colonies that drift apart; cutting one from an end shortens it; and a bell left alone dies.
 */
public final class ColonyChain
{
    /** How long a colony grows: longer in harder dungeons. */
    public static final int FEWEST_BELLS = 6;
    public static final int MOST_BELLS = 10;
    public static final float BELL_HEALTH = 14;

    /** How far apart two linked bells hang, centre to centre. */
    public static final double SPACING = 1.2;
    /** How high the foot of a bell hangs over the floor, and how far its threads reach toward it, stopping short of the floor. */
    public static final double HOVER = 4.0;
    public static final double THREAD_LENGTH = 3.6;
    public static final double THREAD_FLOOR_GAP = 0.3;
    /** Half the width of the curtain of threads under a bell. */
    public static final double THREAD_HALF_WIDTH = 0.45;

    /** What touching its threads does: a sting, then poison and slowness. */
    public static final float STING_DAMAGE = 2;
    public static final int POISON_TICKS = 80;
    public static final int SLOW_TICKS = 60;
    public static final int SLOW_AMPLIFIER = 1;
    public static final int STING_INTERVAL = 5;

    /** How fast its head drifts toward a lure, how fast two parted halves drift apart, and for how long. */
    public static final double DRIFT_SPEED = 0.045;
    public static final double WANDER_SPEED = 0.02;
    public static final double PART_SPEED = 0.07;
    public static final int PART_TICKS = 60;
    /** Close enough to a lure to stop drifting and hang over it. */
    public static final double ARRIVED = 1.0;

    /** How far it hears noise, and how long a noise keeps drawing it. */
    public static final int HEARING = 16;
    public static final int NOISE_MEMORY = 100;
    /** How far round it looks for light, how bright a block must be to draw it, how often it looks, and how long a light keeps drawing it. */
    public static final int LIGHT_REACH = 12;
    public static final int LIGHT_LEAST = 11;
    public static final int LIGHT_SAMPLES = 24;
    public static final int LIGHT_INTERVAL = 20;
    public static final int LIGHT_MEMORY = 200;

    /** How long a bell left alone sinks and dims before it dies. */
    public static final int LONE_TICKS = 20;
    /** A follower further than this from the bell before it, for this long, is caught on something and pulled back to it. */
    public static final double SNAG_DISTANCE = SPACING * 4;
    public static final int SNAG_TICKS = 40;

    private ColonyChain()
    {
    }

    /** How many bells a colony grows in a dungeon of this difficulty, varied by a hash of where it lies. */
    public static int length(int difficulty, long hash)
    {
        int spread = (int) Math.floorMod(hash, 3L) - 1;
        return Mth.clamp(FEWEST_BELLS - 1 + difficulty + spread, FEWEST_BELLS, MOST_BELLS);
    }

    /**
     * What is left of a chain once the bell at {@code index} is cut out: the part before it and the part after it, either missing when empty. A part of
     * one bell is still returned; it is {@link #lone} and dies.
     */
    public static <T> List<List<T>> sever(List<T> chain, int index)
    {
        var parts = new ArrayList<List<T>>();
        if (index > 0)
            parts.add(List.copyOf(chain.subList(0, index)));
        if (index < chain.size() - 1)
            parts.add(List.copyOf(chain.subList(index + 1, chain.size())));
        return parts;
    }

    /** Whether a chain this long is a lone bell, or nothing, and dies. */
    public static boolean lone(int length)
    {
        return length <= 1;
    }

    /** How far a bell's threads reach down, with this much open air under its foot. */
    public static double threadLength(double clearBelow)
    {
        return Mth.clamp(clearBelow - THREAD_FLOOR_GAP, 0, THREAD_LENGTH);
    }

    /** The curtain of threads hanging under a bell whose foot is at this point, for this length. */
    public static AABB threads(Vec3 foot, double length)
    {
        return new AABB(foot.x - THREAD_HALF_WIDTH, foot.y - length, foot.z - THREAD_HALF_WIDTH, foot.x + THREAD_HALF_WIDTH, foot.y, foot.z + THREAD_HALF_WIDTH);
    }

    /** Where a bell should hang behind the one before it: one spacing from it, on its own side. */
    public static Vec3 follow(Vec3 self, Vec3 leader, double spacing)
    {
        var back = self.subtract(leader);
        if (back.lengthSqr() < 1.0E-6)
            return leader.add(spacing, 0, 0);
        return leader.add(back.normalize().scale(spacing));
    }

    /**
     * Where its head drifts: toward a noise heard within its memory over any light, and toward a light seen within its memory over nothing.
     *
     * @return the lure, or null to wander
     */
    public static Vec3 lure(Vec3 noise, long noiseAge, Vec3 light, long lightAge)
    {
        if (noise != null && noiseAge >= 0 && noiseAge < NOISE_MEMORY)
            return noise;
        if (light != null && lightAge >= 0 && lightAge < LIGHT_MEMORY)
            return light;
        return null;
    }

    /** Which way and how fast its head drifts toward a lure, across the floor only: it keeps its own height over the trench. */
    public static Vec3 drift(Vec3 head, Vec3 lure)
    {
        var across = new Vec3(lure.x - head.x, 0, lure.z - head.z);
        if (across.lengthSqr() <= ARRIVED * ARRIVED)
            return Vec3.ZERO;
        return across.normalize().scale(DRIFT_SPEED);
    }
}
