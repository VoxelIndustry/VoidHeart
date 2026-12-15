package net.voxelindustry.voidheart.common.energy.fissure;

/**
 * Numbers for W9 Void Fissure, from the W9 rows of docs/plans/energy-numbers.md (N0). Rows N0 marks as guesses are still meant to be tuned from play.
 */
public final class VoidFissureBalance
{
    public static final int MAX_WIDTH = 5;

    /**
     * VE/t offered at widths 1 to 5. Sim: width 5 can't run an advanced base.
     */
    static final long[] OUTPUT = { 16, 32, 48, 64, 88 };

    /**
     * Seep radius in blocks at widths 1 to 5. Guess.
     */
    static final float[] SEEP_RADIUS = { 6, 10, 16, 24, 32 };

    /**
     * What is left of the seep inside a Scoured bundle's field: its strength, the chance a creature comes through there, and the taint it puts on a line
     * passing there. Guess.
     */
    static final float SCOURED_SEEP = 0.5F;

    /**
     * Blocks a minute the seep spreads until it reaches its width's radius. Guess.
     */
    public static final float SEEP_GROWTH_PER_MINUTE = 1;

    /**
     * Ripe cells of Seep-fed glebe inside the seep that halve its spread, a third as many again slowing it to a third and so on; it never stops, since
     * only Contravoid closes a fissure. Guess.
     */
    public static final int GLEBE_HALVING_CELLS = 16;

    /**
     * Ticks between counts of the Seep-fed glebe drawing on a spreading seep. Guess.
     */
    public static final int GLEBE_COUNT_TICKS = 200;

    /**
     * Inside the seep, every rise of corruption is multiplied by 1 + this × strength. Guess.
     */
    public static final float CORRUPTION_BOOST = 1.5F;

    /**
     * Points a minute the seep raises corruption on its own at strength 1, before modifiers. The seep's own multiplier then applies, so a player at the
     * heart of a seep gains 1 point a minute, and wards slow it. Guess, from the user's ruling for a slow rise.
     */
    public static final float SEEP_RISE_PER_MINUTE = 1 / (1 + CORRUPTION_BOOST);

    /**
     * How far from a ley line a fissure still taints the line's node. Sim: half of all bases are within 47 blocks of a line.
     */
    public static final int LINE_REACH = 48;

    /**
     * Taint a minute per width on a fissure sitting on the line, falling linearly to 0 at {@link #LINE_REACH}. Guess.
     */
    public static final float TAINT_PER_WIDTH = 0.15F;

    /**
     * While the network draws on it, one creature tries to come through every this many seconds divided by the width. Raised from 90 after play, so they come half as often.
     */
    public static final float SPAWN_SECONDS = 180;

    /**
     * While nothing draws on it, or for a wound, which offers nothing, creatures try this many times less often.
     */
    public static final float IDLE_SPAWN_SLOWDOWN = 10;

    /**
     * A creature come through outside the void wastes away of Void Sickness, taking a share of its full health every this many ticks so that it is gone
     * after about this many seconds unhealed. Guess.
     */
    public static final int SICKNESS_INTERVAL = 40;
    public static final int SICKNESS_SECONDS  = 120;

    /**
     * At most this many creatures per width alive inside the seep. Guess.
     */
    public static final int ALIVE_PER_WIDTH = 2;

    /**
     * Contravoid a second per width that an open fissure leaks into the Contravoid collectors around it. A wound leaks none. At this rate a fissure's
     * leak pays its own closing in a little over an hour at any width, so closing still takes a choice to spend it. Guess.
     */
    public static final float CONTRAVOID_PER_WIDTH = 0.5F;

    /**
     * How far from the crack a Contravoid collector catches the leak, as far as a spike reaches its collectors.
     */
    public static final int CONTRAVOID_RANGE = 8;

    /**
     * Contravoid to close a fissure, per width. A wound of size 4 costs 8,000. Guess.
     */
    public static final int CLOSE_COST_PER_WIDTH = 2000;

    /**
     * The size of the wound a failed reactor leaves, and of one opened by command with no size: it seeps like a width 4 fissure. Guess.
     */
    public static final float WOUND_SIZE = 4;

    /**
     * Azurium bundle sizes (1 small, 2 medium, 3 large) that widen a fissure to widths 2 to 5. Guess, from the user's ruling: small, medium, then large
     * for the later widths.
     */
    static final int[] WIDEN_BUNDLE = { 1, 1, 2, 3 };

    /**
     * Ticks a widening takes to tear open, and a closing to draw shut, from energy-looks.md.
     */
    public static final int TEAR_TICKS  = 20;
    public static final int CLOSE_TICKS = 40;

    private VoidFissureBalance()
    {
    }
}
