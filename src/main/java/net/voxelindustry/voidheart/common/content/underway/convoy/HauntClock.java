package net.voxelindustry.voidheart.common.content.underway.convoy;

import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.ASSEMBLING;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.COMING_APART;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.DARKENING;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_AT;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.HELD_BACK;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.LEAVE_GRACE;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.MEMORY;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.REENTRY_START;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.WHISTLE_CLOSE;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.WHISTLE_FAR;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.WHISTLE_NEAR;

/**
 * One haunt's clock, ticked once a game tick: how long players have been in it, the whistles that warn of the convoy, its forming, its hunt and its
 * leaving. It knows nothing of the world: the caller says each tick whether a player is inside and whether a place is free to form in, and acts on
 * what it answers.
 */
public final class HauntClock
{
    public enum Phase
    {
        /** No convoy: the clock counts while players are inside. */
        QUIET,
        DARKENING,
        ASSEMBLING,
        HUNTING,
        COMING_APART;

        /** @return whether the convoy stands in the haunt, whole or in parts */
        public boolean isPresent()
        {
            return this != QUIET;
        }
    }

    public enum Event
    {
        NONE,
        WHISTLE_FAR,
        WHISTLE_NEAR,
        WHISTLE_CLOSE,
        /** Darkness falls over the haunt where the convoy will form. */
        DARKEN,
        /** Its parts start tearing out of the walls. */
        ASSEMBLE,
        HUNT,
        COME_APART,
        /** It is gone into the walls. */
        GONE
    }

    private static final long NEVER = Long.MIN_VALUE / 2;

    private Phase phase = Phase.QUIET;
    private int elapsed;
    private int phaseTicks;
    private int emptyTicks;
    private boolean occupied;
    private boolean banished;
    /** Set when the count was set by hand while nobody was inside, so entering doesn't set it back. */
    private boolean skipped;
    private long emptiedAt = NEVER;
    private int elapsedWhenEmptied;
    private long leftAt = NEVER;

    /**
     * Moves the clock one tick on.
     *
     * @param inside  whether a player counted by the haunt stands in it
     * @param canForm whether a place in the haunt is free for the convoy to form
     * @param now     the game time, to remember when the haunt emptied and its convoy left
     */
    public Event tick(boolean inside, boolean canForm, long now)
    {
        boolean entered = inside && !occupied;
        if (!inside && occupied)
        {
            emptiedAt = now;
            elapsedWhenEmptied = elapsed;
        }
        occupied = inside;

        return switch (phase)
        {
            case QUIET -> quiet(entered, canForm, now);
            case DARKENING -> advance(DARKENING, Phase.ASSEMBLING, Event.ASSEMBLE);
            case ASSEMBLING -> advance(ASSEMBLING, Phase.HUNTING, Event.HUNT);
            case HUNTING -> hunting();
            case COMING_APART -> comingApart(now);
        };
    }

    /** Breaks the convoy apart at once, as a Contravoid field rising round it does, and sets the clock back to nothing. */
    public Event banish()
    {
        if (phase == Phase.QUIET)
        {
            elapsed = 0;
            skipped = false;
            emptiedAt = NEVER;
            leftAt = NEVER;
            return Event.NONE;
        }
        if (phase == Phase.COMING_APART)
        {
            banished = true;
            return Event.NONE;
        }
        phase = Phase.COMING_APART;
        phaseTicks = 0;
        banished = true;
        return Event.COME_APART;
    }

    public Phase phase()
    {
        return phase;
    }

    /** @return the ticks counted toward forming, meaningful while {@link Phase#QUIET} */
    public int elapsed()
    {
        return elapsed;
    }

    /** @return the ticks spent in the present phase */
    public int phaseTicks()
    {
        return phaseTicks;
    }

    /** Sets the count toward forming, for review. */
    public void skipTo(int ticks)
    {
        elapsed = ticks;
        skipped = true;
    }

    private Event quiet(boolean entered, boolean canForm, long now)
    {
        if (!occupied)
            return Event.NONE;
        if (entered && !skipped)
            elapsed = resumeAt(now);
        skipped = false;

        int before = elapsed++;
        if (elapsed >= FORM_AT)
        {
            if (!canForm)
            {
                elapsed = FORM_AT - HELD_BACK;
                return Event.NONE;
            }
            phase = Phase.DARKENING;
            phaseTicks = 0;
            emptyTicks = 0;
            return Event.DARKEN;
        }
        if (passes(before, WHISTLE_CLOSE))
            return Event.WHISTLE_CLOSE;
        if (passes(before, WHISTLE_NEAR))
            return Event.WHISTLE_NEAR;
        return passes(before, WHISTLE_FAR) ? Event.WHISTLE_FAR : Event.NONE;
    }

    private boolean passes(int before, int mark)
    {
        return before < mark && elapsed >= mark;
    }

    private int resumeAt(long now)
    {
        int start = now - leftAt < MEMORY ? REENTRY_START : 0;
        if (now - emptiedAt < MEMORY)
            start = Math.max(start, elapsedWhenEmptied);
        return Math.min(start, FORM_AT - 1);
    }

    private Event advance(int length, Phase next, Event event)
    {
        if (leaving())
            return Event.COME_APART;
        if (++phaseTicks < length)
            return Event.NONE;
        phase = next;
        phaseTicks = 0;
        return event;
    }

    private Event hunting()
    {
        phaseTicks++;
        return leaving() ? Event.COME_APART : Event.NONE;
    }

    /** @return whether nobody has been inside long enough that the convoy starts to come apart, which it then does */
    private boolean leaving()
    {
        emptyTicks = occupied ? 0 : emptyTicks + 1;
        if (emptyTicks < LEAVE_GRACE)
            return false;
        phase = Phase.COMING_APART;
        phaseTicks = 0;
        return true;
    }

    private Event comingApart(long now)
    {
        if (++phaseTicks < COMING_APART)
            return Event.NONE;
        phase = Phase.QUIET;
        phaseTicks = 0;
        emptyTicks = 0;
        leftAt = banished ? NEVER : now;
        // Players still in, or back already, count on from where a convoy that just left puts them
        elapsed = !banished && occupied ? REENTRY_START : 0;
        emptiedAt = NEVER;
        banished = false;
        return Event.GONE;
    }
}
