package net.voxelindustry.voidheart.common.energy.distil;

/**
 * Numbers owned by the Distilling Pit, from docs/plans/distilling-pit.md. Rows the user ruled are marked so, the rest are guesses to tune from play.
 * {@code DistillingLoopTest} fails if any of them lets made essence pay back more void energy than it cost.
 */
public final class DistillBalance
{
    /**
     * Void energy each band adds per unit of its rung, at the Steady pace with no catalyst. Each is at least twice what its rung returns on its own,
     * since every shallower rung can be gathered for nearly nothing.
     */
    public static final double STILLNESS_ENERGY  = 2;
    public static final double FIERY_ENERGY      = 4;
    public static final double SUFFERING_ENERGY  = 10;
    public static final double OFFERING_ENERGY   = 8;
    public static final double VOID_ENERGY       = 8;
    public static final double CONTRAVOID_ENERGY = 512;

    /**
     * Units of the rung above a band takes for each unit it makes: one, except Contravoid's three Void.
     */
    public static final int INPUT            = 1;
    public static final int CONTRAVOID_INPUT = 3;

    /**
     * Ruled: void energy a tick each coil adds to its band's cap at the Steady pace, doubled in the Contravoid band, so a full pit needs overlapping
     * pylons even at Steady.
     */
    public static final double COIL_ENERGY            = 16;
    public static final double CONTRAVOID_COIL_ENERGY = 32;

    /**
     * Ruled: coils counted in a band. More may stand in its walls but add nothing.
     */
    public static final int MAX_COILS = 8;

    /**
     * Layers of shaft in a band, and the most bands a pit counts: one per rung.
     */
    public static final int BAND_HEIGHT = 2;
    public static final int MAX_BANDS   = 6;

    /**
     * Half the shaft's width: a 3x3 hollow inside a 5x5 ring.
     */
    public static final int SHAFT_RADIUS = 1;
    public static final int RING_RADIUS  = SHAFT_RADIUS + 1;

    /**
     * Ticks between the Head's scans of its shaft, which gets no block updates from deep in the pit.
     */
    public static final int SCAN_TICKS = 40;

    /**
     * Guess: essence each band holds of what it takes in, and of what it made waiting to go down or out through its taps.
     */
    public static final int BAND_TANK = 4_000;

    /**
     * Taint pushed into the node for each Contravoid made at the Steady pace, scaled by the pace's cost. A full band at Steady makes 600 a minute, so
     * this adds 1 taint a minute: at full taint that outruns the node's healing, about 0.47 a minute at taint 50, and drives it toward Breached.
     */
    public static final double TAINT_PER_CONTRAVOID = 1D / 600;

    /**
     * How long the Contravoid band's haze sickens whoever it touched, refreshed every {@code VoidFissureBalance.SICKNESS_INTERVAL} while they stay in
     * it, so it lapses a few seconds after they climb out, as a Contravoid field's does.
     */
    public static final int HAZE_SICKNESS_TICKS = 100;

    /** How long a band's haze holds after it last drew, so a draw faltering a tick doesn't thin it. */
    public static final int HAZE_HOLD_TICKS = 40;

    private DistillBalance()
    {
    }
}
