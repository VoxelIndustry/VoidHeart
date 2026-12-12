package net.voxelindustry.voidheart.common.energy.reactor;

/**
 * Numbers owned by the Contravoid reactor, first copied from docs/plans/energy-numbers.md (N0). A pair is one Contravoid cancelled against
 * {@link #ESSENCE_PER_PAIR} essence. Rows N0 doesn't give are marked as W10's own guesses.
 * <p>
 * Retuned against the Contravoid players can gather: a fullest burn takes 18,000 Contravoid an hour and the least 4,500, which two spikes bleeding
 * half their nodes and a fissure torn wide keep up with. It took eight times that before, more than any player made. The essence it draws, the
 * energy it gives and how long a shard of allicium lasts are as they were.
 */
public final class ReactorBalance
{
    /**
     * Retuned: essence one Contravoid cancels. Allicium, burning without Contravoid, counts its own pairs.
     */
    public static final int ESSENCE_PER_PAIR = 8;

    /**
     * Retuned: void energy one pair gives with Fiery, scaled by the essence's factor below; 200 for each essence it cancels, as before.
     */
    public static final double PAIR_ENERGY = 200 * ESSENCE_PER_PAIR;

    /**
     * Sim: factors on {@link #PAIR_ENERGY} for each essence cancelled against Contravoid.
     */
    public static final double STILLNESS_FACTOR = 0.8;
    public static final double FIERY_FACTOR     = 1.0;
    public static final double SUFFERING_FACTOR = 1.25;
    /**
     * Ruled: allicium fused against Contravoid gives twice what Fiery does, 800 VE/t at the fullest burn.
     */
    public static final double ALLICIUM_FACTOR  = 2.0;

    /**
     * Ruled: Contravoid burned once to light a fusion with allicium, the only Contravoid it takes; lit, it burns allicium alone.
     */
    public static final int FUSION_KINDLING = 1_000;

    /**
     * Ruled: pairs one allicium shard burns, a minute at the fullest burn.
     */
    public static final int SHARD_PAIRS = 60 * 20 * 2 / ESSENCE_PER_PAIR;

    /**
     * Guess: allicium shards an intake holds, an hour of the fullest burn.
     */
    public static final int INTAKE_SHARDS = 64;

    /**
     * Retuned: most pairs burned a tick, so 400 VE/t with Fiery (320 Stillness, 500 Suffering), which needs 3 large pylons: a quarter of a Contravoid
     * and two essence a tick.
     */
    public static final double MAX_PAIRS = 2D / ESSENCE_PER_PAIR;

    /**
     * Sim: the least it burns while lit, as a share of {@link #MAX_PAIRS}, whatever the network takes.
     */
    public static final double MIN_BURN  = 0.25;
    public static final double MIN_PAIRS = MAX_PAIRS * MIN_BURN;

    /**
     * Guess: void energy drawn to light it.
     */
    public static final long IGNITION = 200_000;

    /**
     * W10's guess: most void energy asked a tick while lighting. The pylons covering the core usually limit it first.
     */
    public static final long IGNITION_DRAW = 2_000;

    /**
     * The plan: the warned countdown after a mistake, in ticks.
     */
    public static final int COUNTDOWN = 45 * 20;

    /**
     * From energy-looks.md: how long the light takes to collapse into the point once the countdown runs out, before the wound opens.
     */
    public static final int COLLAPSE = 10;

    /**
     * Guess: taint added at once to the nearest node on failure.
     */
    public static final float FAILURE_TAINT = 60;

    /**
     * W10's guess: what each intake holds.
     */
    public static final int INTAKE_TANK = 4_000;

    /**
     * W10's guess: what a dry intake must hold again before the warning ends, so a trickle doesn't flick it on and off every tick.
     */
    public static final int RECOVER_FUEL = 20;

    private ReactorBalance()
    {
    }
}
