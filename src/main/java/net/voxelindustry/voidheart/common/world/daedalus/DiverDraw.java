package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * The Diver's grab and what it does to breath. It hisses through its hose for {@link #TELL_TICKS}, then takes hold of a foe within {@link #REACH} for up to
 * {@link #HOLD_TICKS}, or until it is struck, drawing {@link #DRAW} air a tick from them, in water or out: two bubbles a second. Once their air is gone it
 * keeps drawing as water would, and they drown on dry floor as under the surface, until they are let go and their breath comes back. Respiration slows the
 * draw as it slows drowning. Near it, a swimmer loses air twice as fast. Pure, so it is unit tested.
 */
public final class DiverDraw
{
    public static final int    TELL_TICKS     = 20;
    public static final int    HOLD_TICKS     = 80;
    public static final int    RECOVER_TICKS  = 10;
    /** Ticks between the end of one grab and the start of the next. */
    public static final int    COOLDOWN_TICKS = 100;
    /** How near its foe's side must be to its middle, across the ground, to take hold: near enough that whoever it holds can strike it. */
    public static final double REACH          = 2.6;
    /** How far a held foe may come to be from it, by a push or a teleport, before it loses its hold. */
    public static final double LET_GO         = 4.5;
    /** Air drawn from a held creature a tick while it has any: a bubble is thirty, so two a second. */
    public static final double DRAW           = 3;
    /** Air drawn a tick once none is left, the pace of drowning. */
    public static final double DROWNING_DRAW  = 1;
    /** How far air runs below none before the drowning creature is hurt and set back to none, as underwater. */
    public static final int    DROWN_AT       = -20;
    public static final float  DROWN_DAMAGE   = 2;
    /** How near it a swimmer's air runs out twice as fast. */
    public static final double SWIM_REACH     = 8;
    /** How near the middle of a garrison room an intake must lie to count toward the Diver's post there. */
    public static final double POOL_REACH     = 24;

    /**
     * A held creature's breath after a tick of the draw.
     *
     * @param air     its air
     * @param owed    the part of a unit of air the draw has run up and not yet taken
     * @param drowned whether it is hurt this tick, its air having run out past {@link #DROWN_AT}
     */
    public record Breath(int air, double owed, boolean drowned)
    {
    }

    private DiverDraw()
    {
    }

    /**
     * One tick of the draw. While air is left it goes at {@link #DRAW}, never below none; then at the pace of drowning, until it runs out past
     * {@link #DROWN_AT} and the creature is hurt and set back to none.
     *
     * @param oxygenBonus its oxygen bonus, from Respiration, which slows the draw by as much as it slows drowning
     */
    public static Breath draw(int air, double owed, double oxygenBonus)
    {
        double pace = (air > 0 ? DRAW : DROWNING_DRAW) / (1 + Math.max(0, oxygenBonus));
        double due = owed + pace;
        int taken = (int) due;
        int left = air - taken;
        if (air > 0)
            left = Math.max(left, 0);
        if (left <= DROWN_AT)
            return new Breath(0, due - taken, true);
        return new Breath(left, due - taken, false);
    }

    /**
     * Whether a swimmer near it loses one more air this tick, at the same odds as the air water takes from it, so its air runs out twice as fast.
     *
     * @param roll a random number from 0 to 1
     */
    public static boolean drainsSwimmer(double oxygenBonus, double roll)
    {
        return roll < 1 / (1 + Math.max(0, oxygenBonus));
    }

    /**
     * Whether a foe this far off is near enough to take hold of.
     *
     * @param across    how far its middle is from the Diver's, across the ground
     * @param halfWidth half its width
     */
    public static boolean inReach(double across, double halfWidth)
    {
        return across - halfWidth <= REACH;
    }

    /**
     * Whether the hold lasts another tick.
     *
     * @param heldTicks how long it has held
     * @param distance  how far the held creature now is from it
     */
    public static boolean holds(int heldTicks, double distance)
    {
        return heldTicks < HOLD_TICKS && distance <= LET_GO;
    }
}
