package net.voxelindustry.voidheart.common.content.abysswell;

import com.mojang.serialization.Codec;

import java.util.Arrays;
import java.util.Locale;

/**
 * How far a well has got: still, searching, finding, falling in on itself, open and shutting. Pure, so it is unit tested; {@link WellHeartTile} feeds it.
 * <p>
 * A search goes on only in ticks it is fed. Unfed it stands still, and past {@link WellBalance#STILL_TICKS} comes undone, its astras going out from the
 * last, until it is fed again or nothing is left of it. An open portal stands until it goes unfed {@link WellBalance#STARVED_TICKS} or is shut by hand.
 */
public final class WellSearch
{
    public enum Phase
    {
        STILL,
        SEARCHING,
        /** The maze fades, lines join the astras, and the constellation is held. */
        FOUND,
        /** The mirror cracks along the constellation and falls into a point. */
        COLLAPSING,
        /** Nothing but black, until there is somewhere to open onto. */
        DARK,
        /** The portal stands, opening for its first ticks. */
        OPEN,
        CLOSING;

        public static final Codec<Phase> CODEC = Codec.STRING.xmap(Phase::byName, phase -> phase.name().toLowerCase(Locale.ROOT));

        private static Phase byName(String name)
        {
            return Arrays.stream(values()).filter(phase -> phase.name().equalsIgnoreCase(name)).findFirst().orElse(STILL);
        }

        public static Phase byOrdinal(int ordinal)
        {
            var values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : STILL;
        }
    }

    private Phase phase = Phase.STILL;
    /** Ticks since the phase began. */
    private int   age;
    /** Ticks of search done. */
    private int   done;
    /** Ticks it has gone unfed. */
    private int   unfed;

    public WellSearch()
    {
    }

    public WellSearch(Phase phase, int age, int done, int unfed)
    {
        this.phase = phase;
        this.age = Math.max(0, age);
        this.done = Math.clamp(done, 0, WellBalance.SEARCH_TICKS);
        this.unfed = Math.max(0, unfed);
    }

    public Phase phase()
    {
        return phase;
    }

    public int age()
    {
        return age;
    }

    public int done()
    {
        return done;
    }

    public int unfed()
    {
        return unfed;
    }

    /** The share of the search done, from 0 to 1. */
    public float share()
    {
        return done / (float) WellBalance.SEARCH_TICKS;
    }

    /** Whether it takes a tick of search's feeding now. */
    public boolean seeks()
    {
        return phase == Phase.SEARCHING;
    }

    /** Whether it takes a tick of standing portal's feeding now. */
    public boolean holds()
    {
        return phase == Phase.OPEN;
    }

    /** Whether one can walk through it. */
    public boolean passable()
    {
        return phase == Phase.OPEN && age >= WellBalance.OPENING_TICKS;
    }

    /** Whether a starved search is coming undone. */
    public boolean undoing()
    {
        return phase == Phase.SEARCHING && unfed > WellBalance.STILL_TICKS;
    }

    /** Sets out on a search. @return whether it was still, and so did */
    public boolean start()
    {
        if (phase != Phase.STILL)
            return false;
        become(Phase.SEARCHING);
        done = 0;
        return true;
    }

    /** Gives up a search, or shuts a portal. @return whether there was either */
    public boolean stop()
    {
        switch (phase)
        {
            case SEARCHING -> become(Phase.STILL);
            case OPEN -> become(Phase.CLOSING);
            default ->
            {
                return false;
            }
        }
        return true;
    }

    /** The well comes apart: nothing is left of what it was doing. */
    public void clear()
    {
        become(Phase.STILL);
        done = 0;
    }

    /** Moves a search on to a share of itself, for review. */
    public void skipTo(float share)
    {
        if (phase != Phase.SEARCHING)
            become(Phase.SEARCHING);
        unfed = 0;
        done = Math.clamp(Math.round(share * WellBalance.SEARCH_TICKS), 0, WellBalance.SEARCH_TICKS - 1);
    }

    /**
     * A tick passes.
     *
     * @param fed   whether it was given what it takes this tick
     * @param ready whether there is somewhere to open onto
     * @return whether its phase changed
     */
    public boolean tick(boolean fed, boolean ready)
    {
        var was = phase;
        age++;
        switch (phase)
        {
            case SEARCHING ->
            {
                if (fed)
                {
                    unfed = 0;
                    if (++done >= WellBalance.SEARCH_TICKS)
                        become(Phase.FOUND);
                }
                else if (++unfed > WellBalance.STILL_TICKS)
                {
                    done -= WellBalance.UNDOING;
                    if (done <= 0)
                        clear();
                }
            }
            case FOUND ->
            {
                if (age >= WellBalance.FADE_TICKS + WellBalance.HELD_TICKS)
                    become(Phase.COLLAPSING);
            }
            case COLLAPSING ->
            {
                if (age >= WellBalance.COLLAPSE_TICKS)
                    become(Phase.DARK);
            }
            case DARK ->
            {
                if (age >= WellBalance.DARK_TICKS && ready)
                    become(Phase.OPEN);
            }
            case OPEN ->
            {
                unfed = fed ? 0 : unfed + 1;
                if (unfed > WellBalance.STARVED_TICKS)
                    become(Phase.CLOSING);
            }
            case CLOSING ->
            {
                if (age >= WellBalance.CLOSING_TICKS)
                    clear();
            }
            case STILL ->
            {
            }
        }
        return phase != was;
    }

    private void become(Phase phase)
    {
        this.phase = phase;
        age = 0;
        unfed = 0;
    }
}
