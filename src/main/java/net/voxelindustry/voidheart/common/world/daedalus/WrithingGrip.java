package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * How the Writhing's walls take hold of whatever leans on them. A creature against the living stone ripples it from {@value #RIPPLE_AFTER} ticks
 * of contact, and at {@value #SWALLOW_AFTER} the wall folds over it, halfway in. A swallowed player is hurt every {@value #HURT_EVERY} ticks until
 * {@value #STRIKES} blows on the wall tear them free; a mob is held {@value #MOB_HOLD} ticks and spat out unhurt. Whatever is spat out slips the
 * walls for {@value #SPAT_TICKS} ticks. Brushing past never counts: {@value #GRACE} ticks off the wall forget the contact.
 * <p>
 * Pure, so the rules are unit tested; {@code content/daedalus/WrithingWalls} runs them on the creatures of a Writhing district.
 */
public final class WrithingGrip
{
    public static final int    RIPPLE_AFTER   = 10;
    public static final int    SWALLOW_AFTER  = 40;
    public static final int    GRACE          = 4;
    /** Ticks the fold takes to close once the wall swallows, drawn by the client. */
    public static final int    FOLD_TICKS     = 8;
    /** Ticks a fold takes to sink back into the wall once it lets go or the ripple dies down. */
    public static final int    SETTLE_TICKS   = 12;
    public static final int    HURT_EVERY     = 20;
    public static final float  HURT           = 3;
    public static final int    STRIKES        = 4;
    /** A blow sooner than this after the last one is lost, so spamming the button is no faster than striking. */
    public static final int    STRIKE_SPACING = 4;
    public static final int    MOB_HOLD       = 80;
    public static final int    SPAT_TICKS     = 60;
    /** How far past its side a creature counts as against a wall. */
    public static final double REACH          = 0.05;
    /** How far a swallowed creature may come off the face, by teleport or a push nothing held back, before the wall loses it. */
    public static final double LOOSE          = 0.5;
    /** How far in from the corners of its side the edge probes stand, so a wall it only grazes at a corner counts. */
    private static final double INSET         = 0.05;

    public enum Stage
    {
        FREE, RIPPLING, SETTLING, SWALLOWED, SPAT
    }

    /** What the wall did this tick, for the server to show and act on. */
    public enum Event
    {
        NONE, RIPPLE, SETTLE, SWALLOW, HURT, SPIT, FORGET
    }

    public enum Blow
    {
        /** Not held, or too soon after the last blow. */
        LOST,
        LOOSENED,
        TORN_FREE
    }

    private WrithingGrip()
    {
    }

    /**
     * One creature's time against the walls, kept by the server and never saved: a creature that leaves the level or the world is let go.
     */
    public static final class Hold
    {
        private Stage stage = Stage.FREE;
        private int   contact;
        private int   away;
        private int   ticks;
        private int   strikes;
        private int   sinceBlow = STRIKE_SPACING;
        private int   reached;

        public Stage stage()
        {
            return stage;
        }

        /** Ticks against the wall so far, short gaps included. */
        public int contact()
        {
            return contact;
        }

        public int strikes()
        {
            return strikes;
        }

        /** How long the contact had lasted when it last broke off, which sets how high the ripple stood as it settles. */
        public int reached()
        {
            return reached;
        }

        /** Nothing left to remember: free and not against a wall. */
        public boolean isIdle()
        {
            return stage == Stage.FREE && contact == 0;
        }

        public Event step(boolean touching, boolean player)
        {
            ticks++;
            sinceBlow++;
            switch (stage)
            {
                case SWALLOWED ->
                {
                    if (!player && ticks >= MOB_HOLD)
                        return spit();
                    return player && ticks % HURT_EVERY == 0 ? Event.HURT : Event.NONE;
                }
                case SPAT ->
                {
                    if (ticks < SPAT_TICKS)
                        return Event.NONE;
                    enter(Stage.FREE);
                    return Event.FORGET;
                }
                default ->
                {
                    return count(touching);
                }
            }
        }

        private Event count(boolean touching)
        {
            if (touching)
            {
                contact++;
                away = 0;
            }
            else if (contact > 0 && ++away > GRACE)
            {
                reached = contact;
                contact = 0;
                away = 0;
                if (stage == Stage.RIPPLING)
                {
                    enter(Stage.SETTLING);
                    return Event.SETTLE;
                }
            }

            if (contact >= SWALLOW_AFTER)
                return swallow();
            if (contact >= RIPPLE_AFTER && stage != Stage.RIPPLING)
            {
                enter(Stage.RIPPLING);
                return Event.RIPPLE;
            }
            if (stage == Stage.SETTLING && ticks >= SETTLE_TICKS)
            {
                enter(Stage.FREE);
                return Event.FORGET;
            }
            return Event.NONE;
        }

        /** Folds the wall over the creature now, whatever its contact, for review and for the count reaching its end. */
        public Event swallow()
        {
            enter(Stage.SWALLOWED);
            contact = 0;
            away = 0;
            strikes = 0;
            sinceBlow = STRIKE_SPACING;
            return Event.SWALLOW;
        }

        /** Lets go of a swallowed creature, which then slips the walls a while. */
        public Event spit()
        {
            enter(Stage.SPAT);
            contact = 0;
            away = 0;
            strikes = 0;
            return Event.SPIT;
        }

        /** A swallowed player's blow on the wall holding them. */
        public Blow strike()
        {
            if (stage != Stage.SWALLOWED || sinceBlow < STRIKE_SPACING)
                return Blow.LOST;
            sinceBlow = 0;
            if (++strikes < STRIKES)
                return Blow.LOOSENED;
            spit();
            return Blow.TORN_FREE;
        }

        private void enter(Stage next)
        {
            stage = next;
            ticks = 0;
        }
    }

    /** Whether the block at a position is living Writhing stone. */
    @FunctionalInterface
    public interface Living
    {
        boolean at(int x, int y, int z);
    }

    /**
     * A wall a creature is against: the block it touches, and the step from the creature into it, along one horizontal axis.
     */
    public record Contact(int x, int y, int z, int stepX, int stepZ)
    {
        /** Where the wall's face lies along the step's axis. */
        public double face()
        {
            if (stepX != 0)
                return stepX > 0 ? x : x + 1;
            return stepZ > 0 ? z : z + 1;
        }

        /** How far the side of a box facing the wall stands off its face. */
        public double gap(double minX, double minZ, double maxX, double maxZ)
        {
            if (stepX > 0)
                return face() - maxX;
            if (stepX < 0)
                return minX - face();
            if (stepZ > 0)
                return face() - maxZ;
            return minZ - face();
        }

        /**
         * Whether a box still lies before this block's face, within {@link #LOOSE} of it across the face and up it. A creature moved along the
         * wall, as a teleport moves it, has left the fold even though it stands no further out.
         */
        public boolean before(double minX, double minY, double minZ, double maxX, double maxY, double maxZ)
        {
            if (maxY <= y - LOOSE || minY >= y + 1 + LOOSE)
                return false;
            if (stepX != 0)
                return maxZ > z - LOOSE && minZ < z + 1 + LOOSE;
            return maxX > x - LOOSE && minX < x + 1 + LOOSE;
        }
    }

    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * The living wall a box is against, probed just past each of its sides at the eyes and the middle, across the middle and near both edges.
     * The side touching it the most wins, and the first in that order breaks a tie.
     *
     * @return the wall, or null when no side is against living stone
     */
    public static Contact contact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double eyeY, Living living)
    {
        double[] heights = {eyeY, (minY + maxY) / 2};
        Contact best = null;
        int bestHits = 0;
        for (var step : STEPS)
        {
            int stepX = step[0];
            int stepZ = step[1];
            double probe = stepX > 0 ? maxX + REACH : stepX < 0 ? minX - REACH : stepZ > 0 ? maxZ + REACH : minZ - REACH;
            double low = stepX != 0 ? minZ : minX;
            double high = stepX != 0 ? maxZ : maxX;
            double[] across = {(low + high) / 2, low + INSET, high - INSET};

            int hits = 0;
            Contact first = null;
            for (double height : heights)
            {
                int y = floor(height);
                for (double along : across)
                {
                    int x = stepX != 0 ? floor(probe) : floor(along);
                    int z = stepX != 0 ? floor(along) : floor(probe);
                    if (!living.at(x, y, z))
                        continue;
                    hits++;
                    if (first == null)
                        first = new Contact(x, y, z, stepX, stepZ);
                }
            }
            if (hits > bestHits)
            {
                best = first;
                bestHits = hits;
            }
        }
        return best;
    }

    private static int floor(double value)
    {
        int floor = (int) value;
        return value < floor ? floor - 1 : floor;
    }
}
