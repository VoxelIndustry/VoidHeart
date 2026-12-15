package net.voxelindustry.voidheart.common.energy.reactor;

/**
 * Numbers owned by the Contravoid reactor, copied from docs/plans/energy-numbers.md (N0). A pair is one Contravoid cancelled against one essence.
 * Rows N0 doesn't give are marked as W10's own guesses.
 */
public final class ReactorBalance
{
    /**
     * Sim: void energy one pair gives with Fiery, scaled by the essence's factor below.
     */
    public static final double PAIR_ENERGY = 200;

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
    public static final int SHARD_PAIRS = 60 * 20 * 2;

    /**
     * Guess: allicium shards an intake holds, an hour of the fullest burn.
     */
    public static final int INTAKE_SHARDS = 64;

    /**
     * Sim: most pairs burned a tick, so 400 VE/t with Fiery (320 Stillness, 500 Suffering), which needs 3 large pylons.
     */
    public static final double MAX_PAIRS = 2;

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

    /**
     * Guess: the dead zone's radius, from an empty Contravoid intake to a full one. Even a dry intake leaves the least of each range.
     */
    public static final float DEAD_ZONE_MIN_RADIUS = 8;
    public static final float DEAD_ZONE_MAX_RADIUS = 32;

    /**
     * Guess: how long the dead zone stands, in ticks, from an empty Contravoid intake to a full one.
     */
    public static final int DEAD_ZONE_MIN_TICKS = 10 * 60 * 20;
    public static final int DEAD_ZONE_MAX_TICKS = 30 * 60 * 20;

    /**
     * Guess: the share of its time, at the end, over which the dead zone's edge closes in to the wound.
     */
    public static final float DEAD_ZONE_CLOSING = 1 / 3F;

    /**
     * Guess: how long the fuel's aftermath lasts, in ticks, from an empty essence intake to a full one.
     */
    public static final int AFTERMATH_MIN_TICKS = 5 * 60 * 20;
    public static final int AFTERMATH_MAX_TICKS = 15 * 60 * 20;

    /**
     * Guess: how far the aftermath reaches from the wound, whatever the dead zone's own size.
     */
    public static final float AFTERMATH_RADIUS = DEAD_ZONE_MAX_RADIUS;

    /**
     * Guess: how far an allicium reactor's dark reaches from the wound, from an empty intake to a full one, how far round it is wholly dark, how long it
     * takes to spread out and to draw back in, and the step it spreads by, each step redrawing the sections it reaches.
     */
    public static final int ALLICIUM_DARK_MIN_REACH = 16;
    public static final int ALLICIUM_DARK_MAX_REACH = 32;
    public static final int ALLICIUM_DARK_CORE      = 6;
    public static final int ALLICIUM_DARK_SPREAD    = 60 * 20;
    public static final int ALLICIUM_DARK_STEP      = 2;

    /**
     * Guess: the chance the pulse fouls a placed bundle at the core, falling evenly to none at the dead zone's edge.
     */
    public static final float PULSE_FOUL_CHANCE = 0.5F;

    /**
     * Ruled look: how fast the fouling runs out from the core, in blocks a tick, and by how many ticks each bundle may foul early or late, so the
     * ripple's front is ragged.
     */
    public static final float FOUL_RIPPLE_SPEED  = 1;
    public static final int   FOUL_RIPPLE_JITTER = 3;

    /**
     * Ruled: how long the pulse stalls the void-powered gear of a player it catches, in ticks.
     */
    public static final int PULSE_STALL_TICKS = 30 * 20;

    /**
     * Ruled: how many waves of void dungeon mobs Suffering's aftermath brings, and how far apart, in ticks.
     */
    public static final int SCAR_WAVES        = 3;
    public static final int SCAR_WAVE_INTERVAL = 2 * 60 * 20;

    /**
     * Guess: how many mobs each wave brings, from an empty essence intake to a full one.
     */
    public static final int SCAR_WAVE_MIN_SIZE = 4;
    public static final int SCAR_WAVE_MAX_SIZE = 8;

    /**
     * Guess: the depth whose roster and share of elites a wave takes, from an empty essence intake to a full one.
     */
    public static final int SCAR_WAVE_MIN_DEPTH = 2;
    public static final int SCAR_WAVE_MAX_DEPTH = 5;

    /**
     * Guess: how far from the scar's centre a wave's mobs take shape, in blocks.
     */
    public static final int SCAR_WAVE_NEAR = 6;
    public static final int SCAR_WAVE_FAR  = 16;

    /**
     * Ruled: the share of their pace creatures and random ticks keep in Stillness's still air.
     */
    public static final float STILL_AIR_PACE = 0.25F;

    /**
     * Guess: the wildfire's ticks, in game ticks, half vanilla fire's 30 to 40 so it spreads twice as fast.
     */
    public static final int WOUND_FIRE_TICK_MIN    = 15;
    public static final int WOUND_FIRE_TICK_SPREAD = 5;

    /**
     * Guess: how often the wound throws out green fire through Fiery's aftermath, in ticks, and how many spots each throw tries.
     */
    public static final int WOUND_FIRE_THROW_TICKS = 40;
    public static final int WOUND_FIRE_THROWS      = 3;

    private ReactorBalance()
    {
    }
}
