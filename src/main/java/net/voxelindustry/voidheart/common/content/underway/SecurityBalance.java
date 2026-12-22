package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;

/** The numbers of the Underway's security, all guesses to tune in play. Damage is balanced for netherite with Protection IV, like the Daedalus above. */
public final class SecurityBalance
{
    private static final int SECOND = 20;

    /** A full rubrum cell holds a section live for about ten minutes. */
    public static final long DRAIN_PER_TICK = RubrumBalance.CELL_CAPACITY / (10 * 60 * SECOND);
    /** How long the klaxon keeps sounding after the last sighting. */
    public static final int ALARM_TICKS = 20 * SECOND;
    /** How long a Breaker Fuse set in a live section's cabinet holds its board dead before the power comes back. */
    public static final int FUSE_BLOWN_TICKS = 30 * SECOND;
    /** How far round where it lands a Jamming Spool's chaff blinds the section's eyes and hides from its Marshal's mark. */
    public static final double JAM_RADIUS = 8;
    /** How long its chaff hangs in the air. */
    public static final int JAM_TICKS = 20 * SECOND;

    public static final float EYE_HEALTH = 12;
    public static final double EYE_RANGE = 12;
    /** Half the width of an eye's cone, in degrees. */
    public static final float EYE_CONE = 22;
    /** How far an eye swings to each side of the way it faces, in degrees. */
    public static final float EYE_SWEEP = 55;
    public static final int EYE_SWEEP_TICKS = 6 * SECOND;
    /** How long a player may stand in an eye's cone before it raises the alarm. */
    public static final int EYE_NOTICE_TICKS = 30;

    public static final float CUPOLA_HEALTH = 50;
    public static final float EMBRASURE_HEALTH = 40;
    public static final double GUN_RANGE = 20;
    public static final int GUN_DEPLOY_TICKS = 12;
    /** How long a gun shows its aiming line before it fires. */
    public static final int GUN_AIM_TICKS = 24;
    /** The last of the aim, when the line no longer follows its target. */
    public static final int GUN_LOCK_TICKS = 6;
    public static final int GUN_BURST_SHOTS = 4;
    public static final int GUN_SHOT_EVERY = 3;
    public static final int GUN_COOL_TICKS = 2 * SECOND;
    /** A gun with nothing in sight for this long folds away. */
    public static final int GUN_STAND_DOWN_TICKS = 5 * SECOND;
    /** A bullet ignores armour but not Protection, so a burst that lands whole takes about a third of a netherite player's health. */
    public static final float GUN_SHOT_DAMAGE = 5;
    /** How far from a locked line a body is still struck. */
    public static final double GUN_SHOT_WIDTH = 0.45;
    /** Half the arc an embrasure's gun can swing through, in degrees. */
    public static final float EMBRASURE_ARC = 32;

    public static final float AUTOMATON_HEALTH = 70;
    public static final float AUTOMATON_ARMOUR = 14;
    public static final double AUTOMATON_SPEED = 0.27;
    public static final double AUTOMATON_SIGHT = 28;
    /** A thrust of its lance, as raw damage against armour: about 5 health through Protection IV netherite. */
    public static final float AUTOMATON_LANCE_DAMAGE = 32;
    public static final float AUTOMATON_SHOT_DAMAGE = 7;
    public static final double AUTOMATON_SHOT_RANGE = 22;
    /** Closer than this it stops shooting and charges. */
    public static final double AUTOMATON_CHARGE_RANGE = 5;
    public static final int AUTOMATON_AIM_TICKS = 18;
    public static final int AUTOMATON_LOCK_TICKS = 5;
    public static final int AUTOMATON_RELOAD_TICKS = 50;
    /** How far from its post an Automaton follows before it turns back. */
    public static final double AUTOMATON_LEASH = 72;

    /** The alarm's two notes follow each other this many ticks apart. */
    public static final int KLAXON_EVERY = 8;

    /** A live section's cabinet hums and its machinery throbs once this often, each a little out of step with the rest, overlapping the last. */
    public static final int HUM_EVERY = 8 * SECOND;
    /** How near a player a humming machine must stand to be sounded at all: as far as the server sends a sound played at full volume. */
    public static final int HUM_REACH = 16;

    public static final float TRIPWIRE_HEALTH = 6;
    public static final double TRIPWIRE_REACH = 8;
    /** How long a broken beam stays quiet before it can be broken again. */
    public static final int TRIPWIRE_RESET_TICKS = 3 * SECOND;
    /** How far from a tripwire the pit it releases may lie, and how far the doors it shuts. */
    public static final double TRIPWIRE_PIT_REACH = 4;
    public static final int TRIPWIRE_DOOR_REACH = 24;

    public static final float SEARCHLIGHT_HEALTH = 20;
    public static final double SEARCHLIGHT_RANGE = 26;
    public static final float SEARCHLIGHT_CONE = 9;
    public static final float SEARCHLIGHT_SWEEP = 50;
    public static final int SEARCHLIGHT_SWEEP_TICKS = 9 * SECOND;
    public static final int SEARCHLIGHT_NOTICE_TICKS = 8;
    /** How long a section knows where whoever a searchlight caught is. */
    public static final int SPOTTED_TICKS = 6 * SECOND;

    public static final float WELL_HEALTH = 60;
    public static final double WELL_RANGE = 26;
    /** Closer than this a mortar cannot drop a shell: the place to stand to wreck it. */
    public static final double WELL_MIN_RANGE = 4.5;
    public static final int WELL_RISE_TICKS = 16;
    public static final int WELL_SALVO_SHELLS = 3;
    public static final int WELL_SHELL_EVERY = 30;
    /** How long a shell flies, which is how long its circle shows on the ground. */
    public static final int WELL_FLIGHT_TICKS = 26;
    public static final int WELL_COOL_TICKS = 5 * SECOND;
    public static final int WELL_STAND_DOWN_TICKS = 6 * SECOND;
    public static final double WELL_BLAST_RADIUS = 2.6;
    /** A shell at the middle of its circle, as raw damage against armour: about 6 health through Protection IV netherite. */
    public static final float WELL_SHELL_DAMAGE = 38;

    public static final float MANTLET_HEALTH = 90;
    public static final float MANTLET_ARMOUR = 14;
    public static final double MANTLET_SPEED = 0.2;
    /** A blow of its shield, as raw damage against armour, which also throws its target back. */
    public static final float MANTLET_BASH_DAMAGE = 24;
    public static final double MANTLET_BASH_KNOCKBACK = 2.5;
    /** How far to each side of where its shield faces a blow glances off, in degrees. */
    public static final float MANTLET_SHIELD_ARC = 80;
    /** How fast it brings its shield around, in degrees a tick: a sprinting player circles faster up close. */
    public static final float MANTLET_TURN_PER_TICK = 4;
    public static final float MANTLET_SHOT_DAMAGE = 5;
    public static final double MANTLET_SHOT_RANGE = 16;
    public static final double MANTLET_BASH_RANGE = 3.5;
    public static final int MANTLET_AIM_TICKS = 22;
    public static final int MANTLET_LOCK_TICKS = 6;
    public static final int MANTLET_BURST_SHOTS = 3;
    public static final int MANTLET_SHOT_EVERY = 4;
    /** How long its slit stays open after its burst. */
    public static final int MANTLET_SLIT_TICKS = 14;
    public static final int MANTLET_RELOAD_TICKS = 4 * SECOND;

    public static final float CART_HEALTH = 80;
    public static final float CART_ARMOUR = 16;
    public static final double CART_SIGHT = 30;
    /** How far to each side of its track someone still stands in its way. */
    public static final double CART_TRACK_WIDTH = 1.1;
    public static final int CART_WIND_UP_TICKS = 24;
    public static final double CART_TOP_SPEED = 0.95;
    public static final double CART_SPEED_UP = 0.07;
    /** How far past whoever it charges it keeps going. */
    public static final double CART_OVERSHOOT = 5;
    public static final int CART_BRAKE_TICKS = 3 * SECOND;
    /** Being run over, as raw damage against armour: about 7 health through Protection IV netherite. */
    public static final float CART_RAM_DAMAGE = 44;
    /** How far to each side of its track's line a blow glances off its ram plates, in degrees. */
    public static final float CART_PLATE_ARC = 40;

    public static final float SAPPER_HEALTH = 10;
    public static final double SAPPER_SPEED = 0.36;
    public static final double SAPPER_SIGHT = 26;
    public static final double SAPPER_ARM_RANGE = 2.6;
    public static final int SAPPER_FUSE_TICKS = 30;
    public static final double SAPPER_BLAST_RADIUS = 3.5;
    public static final float SAPPER_DAMAGE = 34;

    public static final float FITTER_HEALTH = 30;
    public static final float FITTER_ARMOUR = 8;
    public static final double FITTER_SPEED = 0.3;
    public static final int FITTER_REPAIR_TICKS = 5 * SECOND;
    /** How near a wreck a fitter must stand to work on it, level with the floor. */
    public static final double FITTER_REACH = 2.5;

    /**
     * A station's head unit, above the Daedalus's wardens and below the Kernacian Mess. While it fights it burns its section's cell this many times as
     * fast as the section does, so a full cell lasts under two minutes.
     */
    public static final float STOKER_HEALTH = 320;
    public static final float STOKER_ARMOUR = 18;
    public static final double STOKER_SPEED = 0.24;
    public static final double STOKER_SIGHT = 28;
    public static final int STOKER_WAKE_TICKS = 40;
    public static final int STOKER_BURN = 6;
    /** Its ram, as raw damage against armour, on a half full cell: about 7 health through Protection IV netherite. */
    public static final float STOKER_RAM_DAMAGE = 40;
    public static final double STOKER_RAM_KNOCKBACK = 3;
    /** How near its foe must be for it to ram, from its middle. */
    public static final double STOKER_RAM_REACH = 3.2;
    /** The tell: it draws back on its legs with its whistle shrieking, then lunges this many ticks. */
    public static final int STOKER_RAM_WIND_TICKS = 14;
    public static final int STOKER_RAM_LUNGE_TICKS = 5;
    public static final double STOKER_RAM_LUNGE_SPEED = 0.7;
    public static final int STOKER_RAM_COOLDOWN = 30;
    /** How much faster it moves and harder it hits on a dry cell and on a full one, against a half full one. */
    public static final float STOKER_STOKE_EMPTY = 0.8F;
    public static final float STOKER_STOKE_FULL = 1.25F;
    /** Banked in the dark: how fast it moves and how hard it hits against a half full cell, and how much more its open firebox lets a blow hurt it. */
    public static final float STOKER_BANKED_SPEED = 0.55F;
    public static final float STOKER_BANKED_DAMAGE = 0.5F;
    public static final float STOKER_BANKED_HURT = 2;
    /** How often its whistle shrills while it hunts with power. */
    public static final int STOKER_WHISTLE_EVERY = 6 * SECOND;
    /** The share of its health a head unit gains for each player past the first who fights it, as the Mess does. */
    public static final double HEAD_HEALTH_PER_MATE = 0.5;

    // The Marshal, a hub's head unit, standing in its control room
    public static final float MARSHAL_HEALTH = 340;
    public static final float MARSHAL_ARMOUR = 16;
    public static final float MARSHAL_LANCE_DAMAGE = 36;
    public static final double MARSHAL_SPEED = 0.26;
    public static final double MARSHAL_SIGHT = 28;
    public static final int MARSHAL_WAKE_TICKS = 40;
    /** How often it signals a player it sees, and how long its shutters clatter at them before the mark is laid. */
    public static final int MARSHAL_SIGNAL_EVERY = 10 * SECOND;
    public static final int MARSHAL_SIGNAL_TICKS = SECOND;
    /** How long a mark lasts once the Marshal no longer sees whom it marked. */
    public static final int MARSHAL_MARK_FADE = 4 * SECOND;
    /** How often its shutters clack while it is awake, each time answered by a click from the units of its section near enough to hear. */
    public static final int MARSHAL_CLACK_EVERY = 4 * SECOND;
    public static final double MARSHAL_ANSWER_REACH = 32;
    /** At what share of its health it calls its section's reserve, once, and how long its lamp sweeps the ceiling as it calls. */
    public static final float MARSHAL_RESERVE_AT = 0.5F;
    public static final int MARSHAL_CALL_TICKS = 2 * SECOND;

    // The Gunlayer, a post's head unit, standing in its vestibule
    public static final float GUNLAYER_HEALTH = 280;
    public static final float GUNLAYER_ARMOUR = 20;
    /** Its rifle's butt, raw, and how hard it shoves. */
    public static final float GUNLAYER_CLUB_DAMAGE = 24;
    public static final float GUNLAYER_CLUB_KNOCKBACK = 2.5F;
    public static final double GUNLAYER_SPEED = 0.24;
    public static final double GUNLAYER_SIGHT = 32;
    public static final int GUNLAYER_WAKE_TICKS = 40;
    /** A round, as the fort's guns' passing armour, less at each glance off iron, which it may make twice at most; and how long its whole way may be. */
    public static final float GUNLAYER_ROUND = 14;
    public static final float GUNLAYER_GLANCE_LOSS = 3;
    public static final int GUNLAYER_GLANCES = 2;
    public static final double GUNLAYER_RANGE = 32;
    /** How often it lays a shot at a player it knows of, how long its line shows first, and for how much of the end it no longer follows them. */
    public static final int GUNLAYER_LAY_EVERY = 6 * SECOND;
    public static final int GUNLAYER_LAY_TICKS = 30;
    public static final int GUNLAYER_LOCK_TICKS = 8;
    /** How long it knows of a player it saw or heard, and how near a player who isn't sneaking it hears. */
    public static final int GUNLAYER_KNOWS_FOR = 4 * SECOND;
    public static final double GUNLAYER_HEARING = 10;
    /** How often its spotting round rings down the gallery while it hunts. */
    public static final int GUNLAYER_SPOT_EVERY = 4 * SECOND;
    /** How near it clubs, how long the swing takes, and how long it backs off after. */
    public static final double GUNLAYER_CLUB_REACH = 2.6;
    public static final int GUNLAYER_CLUB_TICKS = 8;
    public static final int GUNLAYER_BACK_OFF_TICKS = 30;

    // The kick a walled-in walker brings a wall down with
    /** How long it draws its foot back before the kick lands, which is the tell, and how long the whole kick takes. */
    public static final int KICK_WIND_TICKS = 12;
    public static final int KICK_TICKS = 20;
    /** The hardest block one kick breaks, such as planks, stone and cobblestone; each as much again takes one more, as obsidian does up to the most. */
    public static final float KICK_BREAKS = 3;
    public static final int KICKS_MOST = 6;
    /** How often it looks for a way through while walled in, how long it waits after finding none, and how long it gives itself to walk up to a wall. */
    public static final int KICK_LOOK_EVERY = 20;
    public static final int KICK_GIVE_UP_TICKS = 3 * SECOND;
    public static final int KICK_WALK_TICKS = 8 * SECOND;
    /** How near someone out of sight must be for it to come through a wall at them. */
    public static final double KICK_HEARS = 16;
    /** How fast a kicked block flies, in blocks a tick, and its blow, as raw damage against armour, a little under a thrust of an Automaton's lance. */
    public static final double KICK_FLIGHT = 1.1;
    public static final float KICK_BLOCK_DAMAGE = 28;
    public static final double KICK_BLOCK_KNOCKBACK = 1.4;

    private SecurityBalance()
    {
    }
}
