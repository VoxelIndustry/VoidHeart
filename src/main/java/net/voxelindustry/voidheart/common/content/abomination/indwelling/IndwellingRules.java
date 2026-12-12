package net.voxelindustry.voidheart.common.content.abomination.indwelling;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player indwelling a creature may do through it, slot by slot on their hotbar, and how far from their own body the hold lasts. Pure.
 */
public final class IndwellingRules
{
    /** How far the creature may carry its player's sight from their body before the hold snaps. */
    public static final double REACH          = 48;
    /** The hotbar slot that always takes its player back to their body. */
    public static final int    RETURN_SLOT    = 8;
    public static final int    BITE_INTERVAL  = 20;
    public static final int    GATHER_INTERVAL = 10;
    /** How far around itself a labourer gathers loose things. */
    public static final double GATHER_REACH   = 3;
    /** Ticks a ram driven by its player runs before it gives out. */
    public static final int    RAM_RUN        = 14;
    /** How much faster its player drives it while sprinting. */
    public static final double SPRINT_SPEED   = 1.3;

    public enum Action
    {
        /** A blow with its jaw or claws at what it faces; the attack key bites too. */
        BITE,
        /** Horns: lowers its head and runs on where it faces, throwing the first foe it meets. */
        RAM,
        /** A gland: spits a gob of acid where it looks. */
        SPIT,
        /** A labourer: takes up the loose things around it, which it hauls to its depot once let go. */
        GATHER,
        /** Lets go of the creature, back into its player's own body. */
        RETURN
    }

    private IndwellingRules()
    {
    }

    /** The actions on the hotbar's first slots, in order; {@link Action#RETURN} stands apart in {@link #RETURN_SLOT}. */
    public static List<Action> bar(boolean horns, boolean spit, boolean labourer)
    {
        var bar = new ArrayList<Action>();
        bar.add(Action.BITE);
        if (horns)
            bar.add(Action.RAM);
        if (spit)
            bar.add(Action.SPIT);
        if (labourer)
            bar.add(Action.GATHER);
        return List.copyOf(bar);
    }

    /** The action in a hotbar slot, or null for an empty one. */
    public static @Nullable Action at(List<Action> bar, int slot)
    {
        if (slot == RETURN_SLOT)
            return Action.RETURN;
        return slot >= 0 && slot < bar.size() ? bar.get(slot) : null;
    }

    /** Whether the hold lasts: the creature in its player's level and within {@link #REACH} of their body. */
    public static boolean holds(boolean sameLevel, double distance)
    {
        return sameLevel && distance <= REACH;
    }
}
