package net.voxelindustry.voidheart.common.content.armor;

/**
 * The Void Armor's numbers, from docs/plans/void-armor.md. Amounts are void energy, rates per tick. All guesses, to be tuned from play.
 */
public final class ArmorBalance
{
    public static final long FRAME_CAPACITY   = 150_000;
    public static final long BATTERY_CAPACITY = 500_000;

    // What each active module adds to the frame's capacity, sized to its own use, so fitting it never costs the sortie the batteries it displaced would
    // have given. The sights and exoskeletons bring none: their cost is the sortie itself.
    /** Two minutes of wings, on top of what the frame and its batteries give. */
    public static final long LEVITATION_RESERVE     = 192_000;
    /** Five minutes of the walking pylon's own drain. */
    public static final long WALKING_PYLON_RESERVE  = 120_000;
    /** Thirty arcs. */
    public static final long ARC_RESERVE            = 60_000;
    /** Thirty pushes held. */
    public static final long ANCHOR_RESERVE         = 9_000;
    /** Twenty points of blows taken by the plating. */
    public static final long PLATING_RESERVE        = 30_000;
    /** Answers of its own rune each rune mount brings, as an armor piece holds, and casts the Assault Staff brings. */
    public static final int  MOUNT_RESERVE_ANSWERS  = 40;
    public static final int  ASSAULT_RESERVE_CASTS  = 30;

    /** Guess: what a fight costs a tick on average with the bare frame, walking and sprinting included. */
    public static final long FIGHT_DRAIN             = 40;
    /** Guess: what the frame's guard costs a tick over a fight, half of what standing still among four of the Daedalus' mobs in enchanted netherite would. */
    public static final long GUARD_FIGHT_DRAIN       = 15;
    /** Guess: added by exoskeleton power over a fight, its hum and its powered jumps and hits. */
    public static final long EXOSKELETON_FIGHT_DRAIN = 14;
    public static final long NIGHT_VISION_DRAIN      = 2;
    /** Guess: the spectral lens drains 24 a tick while on, and is on about half a fight. */
    public static final long SPECTRAL_FIGHT_DRAIN    = 12;

    /** Guess: what the worn frame costs a tick standing still, before its modules. */
    public static final long   STANDING_DRAIN         = 12;
    public static final long   EXOSKELETON_DRAIN      = 6;
    public static final long   SPECTRAL_DRAIN         = 24;
    /** Guess: by the block, about 8 a tick walking and 20 sprinting at the frame's pace. */
    public static final double WALK_DRAIN_PER_BLOCK   = 32;
    public static final double SPRINT_DRAIN_PER_BLOCK = 60;
    /** Guess: what the wings cost a tick in the air, on top of standing; about a minute and a half of flight on a bare frame. */
    public static final long   LEVITATION_DRAIN       = 80;
    /** Guess: what the inertial anchor costs for each push it holds. */
    public static final long   ANCHOR_HOLD_DRAIN      = 300;
    /** Guess: what an arc costs, whatever it strikes. */
    public static final long   ARC_DRAIN              = 2_000;
    /** Guess: void energy a rune on the frame's mounts draws for each point of essence a staff would spend, as the Rune Pedestal pours a Void rune. */
    public static final long   RUNE_DRAIN_PER_CHARGE  = 24;
    /** The share of a mount's price for a rune the Assault Staff takes off its casts. */
    public static final double ASSAULT_DISCOUNT       = 0.8;
    /** Ticks the Assault Staff winds up before its rune leaves, half a Rune Staff's. */
    public static final int    ASSAULT_WINDUP         = 2;
    /** Ticks its barrels take to run back out after a shot, drawn on every client. */
    public static final int    ASSAULT_RECOIL         = 6;
    /** Guess: what the walking pylon costs a tick while on, on top of whatever is drawn from its field. */
    public static final long   WALKING_PYLON_DRAIN    = 20;
    public static final long   POWERED_JUMP_DRAIN     = 300;
    public static final long   POWERED_HIT_DRAIN      = 200;
    /** Guess: what each shield point the frame refills in its socketed apparatus costs. */
    public static final double REGEN_DRAIN_PER_POINT = 40;
    /** How much faster the frame refills its socketed apparatus than the apparatus would alone. */
    public static final float  REGEN_BOOST           = 1.5F;
    /** How much of that pace it keeps while the apparatus waits after a hit, so a shield under fire still comes back a little. A broken one waits in full. */
    public static final float  REFILL_UNDER_FIRE     = 1 / 3F;
    /** Guess: the share of each blow the frame itself takes, once armour and enchantments have had it and before the socketed apparatus. */
    public static final float  GUARD_SHARE           = 0.5F;
    /** Guess: the share it takes of a blow that rends frames, and the share of such a blow past its threshold the ablative plating catches. */
    public static final float  RENT_GUARD_SHARE      = 0.1F;
    public static final float  RENT_PLATING_SHARE    = 0.2F;
    /** Guess: what each point of a blow the frame takes costs it. */
    public static final long   GUARD_DRAIN_PER_POINT = 300;
    /**
     * Guess: the health the ablative plating lets the wearer lose over {@value #PLATING_WINDOW} ticks, however many blows it comes in, once armour, the
     * frame and the socketed apparatus have had them.
     */
    public static final float  PLATING_THRESHOLD      = 3;
    public static final int    PLATING_WINDOW         = 20;
    /** Guess: what each point past the threshold costs the plating. */
    public static final long   PLATING_DRAIN_PER_POINT = 1_500;
    /** Guess: 500 a heart of fall damage taken by the legs instead of the wearer. */
    public static final long   FALL_DRAIN_PER_POINT   = 250;

    /** Shares of the capacity below which the frame warns, then cuts its wings, spectral lens, night vision, exoskeleton power with the anchor and plating, and apparatus regen in turn. */
    public static final double LOW               = 0.25;
    public static final double SHED_LEVITATION   = 0.20;
    public static final double SHED_PYLON        = 0.18;
    public static final double SHED_ARC          = 0.165;
    public static final double SHED_SPECTRAL     = 0.15;
    public static final double SHED_NIGHT_VISION = 0.10;
    public static final double SHED_EXOSKELETON  = 0.05;
    public static final double SHED_REGEN        = 0.02;

    /** A limp frame's wearer moves at this share of their speed less, and can't jump or sprint. */
    public static final double LIMP_SLOW = 0.65;
    /** Added to a wearer's fall each tick in water, so the frame sinks and walks the bottom. */
    public static final double WATER_SINK = 0.03;
    /** Most ticks between telling clients a worn frame's charge, sooner when the frame cuts a module. */
    public static final int    CHARGE_SYNC = 20;

    public static final float FRAME_SPEED       = 0.15F;
    public static final float EXOSKELETON_SPEED = 0.20F;
    public static final float ENTITY_REACH      = 1.5F;
    public static final float BLOCK_REACH       = 1F;
    /** Blocks cleared by a jump with and without exoskeleton power. */
    public static final float FRAME_JUMP        = 1.25F;
    public static final float EXOSKELETON_JUMP  = 2F;
    /** Guess: about what each exoskeleton past the first adds to the jump, in blocks, for the frame's screen. */
    public static final float EXTRA_EXOSKELETON_JUMP = 0.85F;
    /** Guess: how much harder the frame's own weight lands every blow, the held weapon's damage and the exoskeletons' included. */
    public static final float FRAME_HIT         = 0.25F;
    public static final float EXOSKELETON_HIT   = 3F;
    /** Guess: knockback added to a powered hit, half of a Knockback I. */
    public static final float EXOSKELETON_KNOCKBACK = 0.5F;

    /** Jump strength added by exoskeleton power, about two blocks of jump over vanilla's 0.42. */
    public static final double EXOSKELETON_JUMP_STRENGTH = 0.12;

    // The arc conductor: how far the first mob can be, how far each leap reaches, how many it strikes, how hard, and how soon it throws again
    public static final double ARC_REACH          = 16;
    public static final double ARC_LEAP           = 6;
    public static final int    ARC_TARGETS        = 5;
    /** Guess: about an iron sword's hit on each mob struck. */
    public static final float  ARC_DAMAGE         = 7;
    public static final int    ARC_COOLDOWN_TICKS = 20;
    /** How many void intakes a frame takes. */
    public static final int    INTAKE_LIMIT       = 3;
    /** Guess: what one intake breathes in a tick out of the void's reach, a sixth of what the frame costs standing, so three never keep it standing. */
    public static final double INTAKE_PER_TICK    = 2;
    /**
     * How much more an intake breathes at the deepest place in the void than out of it: its pace climbs with the depth's corruption ceiling, so three
     * intakes at the deepest outbreathe a frame standing still, but never one fighting.
     */
    public static final double INTAKE_DEPTH_BONUS = 2;
    /**
     * Guess: what a limp frame's intakes bank before it stirs again, or a frame's before they wake a module it cut, a minute of standing, so it doesn't
     * stir and fall back, nor the module flicker, every tick.
     */
    public static final long   INTAKE_RESTART     = STANDING_DRAIN * 1200;
    /** The walking pylon's field around its wearer. */
    public static final int    WALKING_PYLON_RADIUS = 6;

    public static final float  SCALE             = 1.5F;
    public static final double WEARER_WIDTH      = 0.6 * SCALE;
    public static final double WEARER_HEIGHT     = 1.8 * SCALE;
    /** Before the frame's scale: crouched, it stands under 2 blocks, so it gets through the Underway's and most doorways' two-high passages. */
    public static final float  CROUCH_HEIGHT     = 1.3F;
    public static final float  CROUCH_EYE        = 1.1F;
    /** Added to vanilla's 0.6, so the frame walks up full blocks. */
    public static final double STEP_HEIGHT_BONUS = 0.4;
    public static final double SAFE_FALL_BONUS   = 3;

    public static final int STEP_IN_TICKS       = 30;
    public static final int STEP_OUT_TICKS      = 20;
    public static final int STEP_OUT_HOLD_TICKS = 15;
    /** How far from a respawned player a frame with no base to go home to stands. */
    public static final double PARK_BESIDE      = 1.5;

    /** Guess: most a base puts into its frame a tick, from the pylon field first, then its own cell: a frame on two batteries with wings and the other active modules fills from empty in over five minutes. */
    public static final long BASE_INTAKE   = 240;
    public static final int  BASE_SYNC     = 10;

    // Chthonian and Firmament worn under the frame (UnderFrame)
    /** The Fire-control link: the share of the spectral lens's drain a Chthonian helmet leaves. */
    public static final double LINKED_SPECTRAL_SHARE         = 0.5;
    /** Guess: the Lining's cost a point caught, a third under the bare plating's. */
    public static final long   LINED_PLATING_DRAIN_PER_POINT = 1_000;
    /** The Underframe: the share of walking's and sprinting's cost both limb pieces take off. */
    public static final double UNDERFRAME_WALK_CUT           = 0.25;
    /** The Underframe: how much a limp frame slows its wearer on both limb pieces. */
    public static final double UNDERFRAME_LIMP_SLOW          = 0.30;
    /** Ticks after the wearer last struck or was struck by one of the Underway's units before the Walker's gait fools them again. */
    public static final int    GAIT_REVEALED_TICKS           = 400;
    /**
     * Tide-stride: how far in the tide may have come, from 0 at low water to 1 at high, for each Firmament limb piece, while the frame wades it. Both
     * pieces wade it rising and falling, never at high water; one wades it only while it is less than half in.
     */
    public static final float  STRIDE_REACH_PER_PIECE        = 0.5F;
    /** Guess: what wading the tide costs a tick, about the frame's own standing drain again. */
    public static final long   STRIDE_DRAIN                  = 12;

    public static final int RACKS        = 4;
    public static final int SOCKET_SLOT  = RACKS;
    public static final int FRAME_SLOTS  = RACKS + 1;

    private ArmorBalance()
    {
    }
}
