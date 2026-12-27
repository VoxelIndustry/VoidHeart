package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * How a scorpion sets its eight feet down, on a floor or a wall alike: each stands where it was planted while the body goes on over it, and they step in
 * two sets of four, one never lifting before the other stands. Where there is nothing to stand on a foot hangs under its place. Pure and unit tested; what
 * there is to stand on is asked of whoever walks it.
 */
public final class ScorpionGait
{
    public static final int LEGS = 8;

    /** How far a foot lags before its set steps, and how far one must to bother stepping along with it. */
    private static final double LAG = 0.8, RUN_LAG = 0.35, SET_LAG = 0.25;
    /** Past this a foot is put at its place at once, the scorpion having been moved rather than walked. */
    private static final double LOST = 5;
    private static final double LIFT = 0.55;
    private static final int    SLOWEST_SWING = 6, QUICKEST_SWING = 3;
    private static final double QUICK_SPEED = 0.45;
    /** How far under its place a foot hangs, and how quickly it is drawn there. */
    private static final double HANG = 0.35, DRAW = 0.4;

    /** Where it stands and lies: the middle of its feet, and its own ways ahead, up and to the right, all unit vectors. */
    public record Stance(Vec3 at, Vec3 ahead, Vec3 up, Vec3 right)
    {
        public Vec3 place(double along, double aside, double over)
        {
            return at.add(ahead.scale(along)).add(right.scale(aside)).add(up.scale(over));
        }
    }

    /** Where a foot may stand near a place, or null where there is nothing. */
    @FunctionalInterface
    public interface Footing
    {
        @Nullable Vec3 near(int leg, Vec3 place, Stance stance);
    }

    private static final class Foot
    {
        private Vec3    at = Vec3.ZERO, before = Vec3.ZERO, from = Vec3.ZERO, to = Vec3.ZERO;
        private int     swing, swingTicks;
        private boolean hangs, landed;
    }

    private final Foot[] feet = new Foot[LEGS];
    private boolean standing;

    public ScorpionGait()
    {
        for (int leg = 0; leg < LEGS; leg++)
            feet[leg] = new Foot();
    }

    /** Which row a leg is in, 0 at the front. */
    public static int row(int leg)
    {
        return leg / 2;
    }

    /** +1 for a leg on its right, -1 for one on its left. */
    public static int side(int leg)
    {
        return leg % 2 == 0 ? -1 : 1;
    }

    /** Which set of four a leg steps with, every other leg down each side and across. */
    public static int set(int leg)
    {
        return (row(leg) + leg % 2) % 2;
    }

    public static Vec3 rest(int leg, Stance stance)
    {
        return stance.place(FOOT_ALONG[row(leg)], side(leg) * FOOT_ASIDE, 0);
    }

    public void tick(Stance stance, Vec3 moved, Footing footing)
    {
        for (int leg = 0; leg < LEGS; leg++)
        {
            var foot = feet[leg];
            foot.before = foot.at;
            foot.landed = false;
            if (!standing || foot.at.distanceTo(rest(leg, stance)) > LOST)
                plant(leg, stance, footing);
            else
                swing(foot, stance);
        }
        standing = true;

        for (int leg = 0; leg < LEGS; leg++)
            if (feet[leg].hangs)
                hang(leg, stance, footing);

        double speed = moved.length();
        int worst = -1;
        // At a run a set sets off sooner, its feet still falling behind while the other comes down
        double most = Math.max(RUN_LAG, LAG - speed);
        for (int leg = 0; leg < LEGS; leg++)
        {
            double lag = lag(leg, stance);
            if (bears(leg) && lag > most && stands(1 - set(leg)))
            {
                most = lag;
                worst = leg;
            }
        }
        if (worst < 0)
            return;
        int ticks = (int) Math.round(SLOWEST_SWING + (QUICKEST_SWING - SLOWEST_SWING) * Math.min(1, speed / QUICK_SPEED));
        var lead = speed < 1e-3 ? Vec3.ZERO : moved.scale(ticks + LAG / speed);
        for (int leg = 0; leg < LEGS; leg++)
        {
            if (set(leg) != set(worst) || !bears(leg) || lag(leg, stance) < SET_LAG)
                continue;
            var foot = feet[leg];
            var place = rest(leg, stance);
            var ground = footing.near(leg, place.add(lead), stance);
            if (ground == null)
                ground = footing.near(leg, place, stance);
            foot.hangs = ground == null;
            if (ground == null)
                continue;
            foot.from = foot.at;
            foot.to = ground;
            foot.swing = 0;
            foot.swingTicks = ticks;
        }
    }

    private void plant(int leg, Stance stance, Footing footing)
    {
        var foot = feet[leg];
        var place = rest(leg, stance);
        var ground = footing.near(leg, place, stance);
        foot.hangs = ground == null;
        foot.at = ground == null ? hung(leg, stance) : ground;
        foot.before = foot.at;
        foot.swingTicks = 0;
    }

    private static void swing(Foot foot, Stance stance)
    {
        if (foot.swingTicks <= 0)
            return;
        double t = (double) ++foot.swing / foot.swingTicks;
        if (t >= 1)
        {
            foot.at = foot.to;
            foot.swingTicks = 0;
            foot.landed = true;
            return;
        }
        foot.at = foot.from.lerp(foot.to, t * t * (3 - 2 * t)).add(stance.up.scale(LIFT * 4 * t * (1 - t)));
    }

    private void hang(int leg, Stance stance, Footing footing)
    {
        var foot = feet[leg];
        foot.swingTicks = 0;
        var ground = footing.near(leg, rest(leg, stance), stance);
        if (ground == null)
        {
            foot.at = foot.at.lerp(hung(leg, stance), DRAW);
            return;
        }
        foot.hangs = false;
        foot.from = foot.at;
        foot.to = ground;
        foot.swing = 0;
        foot.swingTicks = QUICKEST_SWING;
    }

    private static Vec3 hung(int leg, Stance stance)
    {
        return rest(leg, stance).add(stance.up.scale(-HANG));
    }

    private double lag(int leg, Stance stance)
    {
        var off = feet[leg].at.subtract(rest(leg, stance));
        return off.subtract(stance.up.scale(off.dot(stance.up))).length();
    }

    /** Whether a foot stands on something. */
    public boolean bears(int leg)
    {
        return feet[leg].swingTicks <= 0 && !feet[leg].hangs;
    }

    /** Whether no foot of a set is on its way to its next place. */
    private boolean stands(int set)
    {
        for (int leg = 0; leg < LEGS; leg++)
            if (set(leg) == set && feet[leg].swingTicks > 0)
                return false;
        return true;
    }

    public boolean landed(int leg)
    {
        return feet[leg].landed;
    }

    public Vec3 foot(int leg, float partialTicks)
    {
        return feet[leg].before.lerp(feet[leg].at, partialTicks);
    }
}
