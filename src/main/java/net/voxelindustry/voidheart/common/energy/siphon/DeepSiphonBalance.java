package net.voxelindustry.voidheart.common.energy.siphon;

/**
 * Numbers owned by the Deep Siphon, copied from docs/plans/energy-numbers.md (N0), and the user's ruling on how it draws Daedalus mobs (2026-11-09).
 */
public final class DeepSiphonBalance
{
    /**
     * Sim: VE/t drawn while the Daedalus link holds, 32 VE/t more than the hold costs, so the link pays for itself. Ruled 2026-12-26: also what a bridge
     * gives whatever its notice, all its siphons together. What they draw past it shrinks as the notice grows, down to nothing at its cap.
     */
    public static final long OUTPUT = 96;

    /**
     * Ruled, guess for the amount: void energy drawn per mob of notice, one mob per 4 minutes at full draw.
     */
    public static final long NOTICE_PER_MOB = OUTPUT * 20 * 60 * 4;

    /**
     * Ruled, guess for the amount: the most mobs the notice of one bridge can bank, those that climbed out and still stand included.
     */
    public static final int NOTICE_CAP = 12;

    /**
     * Ruled, guess for the amount: the most mobs one wave brings.
     */
    public static final int WAVE_SIZE = 4;

    /**
     * Ruled, guess for the amount: ticks between waves while a player is near.
     */
    public static final int WAVE_INTERVAL = 20 * 20;

    /**
     * Ruled, guess for the amount: how close a player must be for banked notice to come as waves.
     */
    public static final double PLAYER_RANGE = 48;

    /**
     * Guess: how far from a siphon a mob of its waves may wander and still be found. It must reach past {@link #PLAYER_RANGE}.
     */
    public static final double STRAY_RANGE = 64;

    /**
     * Guess: how far under its bridge's lowest deck a mob of a wave may be and still be found. The floor of the chasm must lie deeper, since a mob that
     * outlived the fall there can't climb back.
     */
    public static final int STRAY_DROP = 4;

    /**
     * Guess: ticks a player must be near without a mob of a wave being found before another may climb out in its place. Long enough for chunks to load.
     */
    public static final int STRAY_TICKS = 30 * 20;

    private DeepSiphonBalance()
    {
    }
}
