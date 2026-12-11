package net.voxelindustry.voidheart.common.world.underway;

/** The numbers of what an armed fort holds, all guesses to tune in play. Its units' own numbers are in {@code SecurityBalance}. */
public final class UnderwayBalance
{
    /** The share of the machines that may be refitted which are, above the Daedalus' 25% of elites. */
    public static final double REFIT_SHARE = 0.3;
    /** How many in a hundred of the rooms that hold supplies have a supply crate. */
    public static final int CRATE_PERCENT = 33;
    /** How many in a hundred of the rooms reinforced with a second machine get it. */
    public static final int SECOND_REINFORCEMENT_PERCENT = 50;

    /** The share of its aim before the lock an overdriven unit still takes. Its lock, the moment to step aside, stays whole. */
    public static final double OVERDRIVEN_AIM = 2.0 / 3;
    /** How much faster an overdriven ram cart runs at its fastest. */
    public static final double OVERDRIVEN_CART_SPEED = 1.2;
    /** How long a volatile unit's rubrum heart hisses before it bursts. */
    public static final int VOLATILE_FUSE_TICKS = 20;
    /** How hard it bursts, as an explosion's power: TNT's is 4. It breaks no block. */
    public static final float VOLATILE_POWER = 2.5F;
    /** How far its burst reaches the fort's hazards, as a mortar shell's does. */
    public static final double VOLATILE_REACH = 3;
    /** How often a linked unit tells its section whom it sees. */
    public static final int LINKED_EVERY = 20;
    /** How far a linked mounted unit looks for someone to tell of. */
    public static final double LINKED_RANGE = 24;
    /** How long a searing unit's blows and shots set burning. */
    public static final int SEARING_SECONDS = 4;
    /** The rubrum shards a refitted unit leaves when it is wrecked. */
    public static final int REFIT_SHARDS_MIN = 1;
    public static final int REFIT_SHARDS_MAX = 2;
    /** The rubrum shards a wrecked unit's housing gives, stripped once its section is secured. */
    public static final int SALVAGE_SHARDS_MIN = 1;
    public static final int SALVAGE_SHARDS_MAX = 2;

    /** How many waves each section holds in reserve: enough for a party of four, the first finding it as it was built. */
    public static final int WAVES = 3;
    /** A wave's size against the walking units the section was built with, but never fewer than {@link #WAVE_MIN}. */
    public static final double WAVE_SHARE = 0.5;
    public static final int WAVE_MIN = 2;
    /** Every this many of a wave's machines, one is a Mantlet; the rest are Automatons. */
    public static final int WAVE_MANTLET_EVERY = 3;
    /** The most of one wave posted in a single room, so a wave spreads over the section's emptiest garrisons. */
    public static final int WAVE_PER_ROOM = 3;

    /** How far a cell case's burst reaches, and how far it cooks the cases around it. */
    public static final double COOK_REACH = 3;
    /** What a burst does at its middle, before armour; half that at the edge of its reach. */
    public static final float COOK_DAMAGE = 30;
    /** How long a burst sets burning. */
    public static final int COOK_FIRE_SECONDS = 4;
    /** The stages a case heats through before it goes up, each this long: a case set off from cold whines for 1.5 s. */
    public static final int COOK_STAGES = 3;
    public static final int COOK_STAGE_TICKS = 10;

    /** The most lengths of pipe in one run of the steam mains, its ends included, and the fewest worth laying. */
    public static final int MAIN_RUN = 10;
    public static final int MAIN_RUN_MIN = 4;
    /** How long a struck main shudders, its gauge spinning, before it bursts. */
    public static final int STEAM_TELL_TICKS = 20;
    /** How long its steam fills the gallery, and how deep a slab of it, along the main. */
    public static final int STEAM_TICKS = 100;
    public static final int STEAM_DEPTH = 3;
    /** What the steam scalds a body in it for, every so many ticks: 2 a second, which armour does not stop. */
    public static final float STEAM_SCALD = 1;
    public static final int STEAM_SCALD_EVERY = 10;
    /** How long a lens in the steam, or looking through it, sees nothing. */
    public static final int STEAM_BLIND_TICKS = 80;

    /** The share of a flooded fort's bays that the water still holds behind their doors, at least one. */
    public static final float SURGE_SHARE = 0.25F;
    /** How long a held door shudders and roars before it bursts. */
    public static final int SURGE_TELL_TICKS = 20;
    /** How far along its gallery a surge runs, and how fast: blocks a tick. */
    public static final int SURGE_REACH = 24;
    public static final double SURGE_SPEED = 0.6;
    /** How tall the wall of water stands at the surge's front. */
    public static final int SURGE_HEIGHT = 3;
    /** What the surge throws a body against what stops it for, before armour. */
    public static final float SURGE_DAMAGE = 10;
    /** How long the gallery holds shallow water after the surge, draining away. */
    public static final int SURGE_AFTER_TICKS = 400;

    private UnderwayBalance()
    {
    }
}
