package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * What a watching monolith sees, apart from walls in the way, which the world answers: a player within {@link #RANGE} blocks in front of its eye. And
 * how a player's mark comes and goes: noticed at first sight, marked after {@link #MARK_TICKS} of it, and let go once out of sight for
 * {@link #FADE_TICKS}.
 */
public final class MonolithGaze
{
    public static final double RANGE = 24;
    /** The least cosine between the eye's facing and the way to a player it sees: a wide cone, nearly the whole half in front of it. */
    public static final double CONE = 0.15;
    public static final int MARK_TICKS = 20;
    public static final int FADE_TICKS = 60;

    public enum Event
    {
        NONE,
        NOTICED,
        MARKED,
        LET_GO
    }

    private MonolithGaze()
    {
    }

    /**
     * Whether a player's eyes at {@code target} lie in front of an eye at {@code eye} facing {@code facing} and within range.
     */
    public static boolean inView(Vec3 eye, Direction facing, Vec3 target)
    {
        var toward = target.subtract(eye);
        double distance = toward.length();
        if (distance > RANGE || distance < 1.0E-3)
            return false;
        double along = toward.x * facing.getStepX() + toward.y * facing.getStepY() + toward.z * facing.getStepZ();
        return along / distance >= CONE;
    }

    /**
     * One player's standing before one monolith.
     */
    public static final class Watch
    {
        private int seen;
        private int unseen;
        private boolean marked;

        /**
         * Moves the watch on by {@code ticks}, the player in sight or not.
         */
        public Event update(boolean inSight, int ticks)
        {
            if (inSight)
            {
                unseen = 0;
                boolean first = seen == 0;
                seen += ticks;
                if (!marked && seen >= MARK_TICKS)
                {
                    marked = true;
                    return Event.MARKED;
                }
                return first ? Event.NOTICED : Event.NONE;
            }
            if (seen == 0)
                return Event.NONE;
            unseen += ticks;
            if (unseen < FADE_TICKS)
                return Event.NONE;
            boolean wasMarked = marked;
            seen = 0;
            unseen = 0;
            marked = false;
            return wasMarked ? Event.LET_GO : Event.NONE;
        }

        public boolean marked()
        {
            return marked;
        }

        /** Whether this watch is over and can be forgotten. */
        public boolean idle()
        {
            return seen == 0;
        }
    }
}
