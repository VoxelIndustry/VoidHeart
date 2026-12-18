package net.voxelindustry.voidheart.common.content.blight;

/**
 * Numbers of the void blights, guesses to be tuned from play.
 */
public final class BlightBalance
{
    /** The rapier hits for this on top of the player's 1, well past a netherite sword, since what it meets first wears netherite-tier armor. */
    public static final float RAPIER_DAMAGE         = 9;
    /** Added to the player's 4 attacks a second, for 2 a second. */
    public static final float RAPIER_SPEED          = -2;
    public static final float RAPIER_REACH          = 0.5F;

    public static final float UNSEAMING_DAMAGE      = 30;
    /** Share of the target's maximum health added to the Unseaming. */
    public static final float UNSEAMING_HEALTH_SHARE = 0.2F;
    /** How long the target stays folded out of the world before it snaps back and takes the Unseaming. */
    public static final int   UNSEAMING_FOLD_TICKS  = 10;

    /** The scythe hits for this on top of the player's 1, slower than a sword. */
    public static final float SCYTHE_DAMAGE         = 15;
    /** Added to the player's 4 attacks a second, for 1.2 a second. */
    public static final float SCYTHE_SPEED          = -2.8F;
    public static final float SCYTHE_REACH          = 0.5F;

    /** A slain mob must have had at least this much health to rise. */
    public static final float WRAITH_SOURCE_HEALTH  = 10;
    public static final float WRAITH_HEALTH         = 40;
    public static final float WRAITH_DAMAGE         = 12;
    public static final int   WRAITH_ATTACK_TICKS   = 20;
    /** How long a wraith fights before it sinks back, and how many one wielder keeps. */
    public static final int   WRAITH_LIFE_TICKS     = 600;
    public static final int   WRAITH_MAX            = 3;
    /** Blocks a tick it glides at, and how far from its wielder it looks for what to fight. */
    public static final double WRAITH_SPEED         = 0.32;
    public static final double WRAITH_REACH         = 24;
    /** The ink spreading under the corpse before the wraith comes up, its rise out of the ground, and its sinking back. */
    public static final int   WRAITH_STAIN_TICKS    = 5;
    public static final int   WRAITH_RISE_TICKS     = 15;
    public static final int   WRAITH_SINK_TICKS     = 15;

    /** How long right click must be held before letting go throws the spear, as a trident's, and the wait after a throw before the next. */
    public static final int   SPEAR_CHARGE_TICKS    = 10;
    public static final int   SPEAR_COOLDOWN_TICKS  = 80;
    /** The thrown spear's speed in blocks a tick, and what it hits for when it strikes a mob. */
    public static final float SPEAR_THROW_SPEED     = 2.5F;
    public static final float SPEAR_THROW_DAMAGE    = 20;
    /** A throw that hits nothing opens its hole wherever it is after this long. */
    public static final int   SPEAR_FLIGHT_TICKS    = 40;
    /** Blocks a tick it flies back to its thrower at once the hole has closed. */
    public static final double SPEAR_RETURN_SPEED   = 0.9;

    /** The hole's radius at full size, and how far off the surface the spear struck its middle hangs, so it stands clear of it. */
    public static final double HOLE_RADIUS          = 1;
    public static final double HOLE_STANDOFF        = 0.9;
    /** Its whole life, opening, and closing at the end of it. */
    public static final int   HOLE_TICKS            = 60;
    public static final int   HOLE_OPEN_TICKS       = 4;
    public static final int   HOLE_CLOSE_TICKS      = 4;
    /** It crushes what is inside this often, for this much, through armor. */
    public static final int   HOLE_CRUSH_EVERY      = 10;
    public static final float HOLE_CRUSH_DAMAGE     = 10;
    /** How much it pinches at each crush, and how long it takes to open back out. */
    public static final float HOLE_PINCH            = 0.15F;
    public static final float HOLE_PINCH_TICKS      = 4;
    /** How far it reaches, the speed it gives a mob at the edge of that reach, twice that at its middle, and how much of a mob's own speed is kept. */
    public static final double HOLE_PULL_RANGE      = 6;
    public static final double HOLE_PULL            = 0.22;
    public static final double HOLE_DRAG            = 0.5;
    /** How much of its speed a mob inside the hole keeps, so it stays caught. */
    public static final double HOLE_HOLD            = 0.3;

    /** How long the crossbow takes to load, against a crossbow's 25 ticks, and what its bolt hits for. */
    public static final int   CROSSBOW_CHARGE_TICKS = 14;
    public static final float BOLT_DAMAGE           = 18;

    /** The most mobs one link holds, how long it lasts unless struck again, and how far apart two members may stand before it comes apart. */
    public static final int    LINK_MAX             = 3;
    public static final int    LINK_TICKS           = 160;
    public static final double LINK_BREAK           = 16;
    /** Share of the damage a member takes that each other member takes too. */
    public static final float  LINK_SHARE           = 0.5F;

    // The warp blights, the void blights reforged around a shard: about two fifths harder, measured against the Shores

    /** The warp rapier hits for this on top of the player's 1, at the void rapier's speed and reach. */
    public static final float  WARP_RAPIER_DAMAGE          = 13;
    /** How many open punctures unseam a foe once the warp rapier struck last, and what that Unseaming deals. */
    public static final int    WARP_RAPIER_HITS            = 6;
    public static final float  WARP_UNSEAMING_DAMAGE       = 40;
    public static final float  WARP_UNSEAMING_HEALTH_SHARE = 0.25F;
    /** How far a dying foe's punctures run on to the nearest other foe. */
    public static final double SEAM_RUN_RANGE              = 6;

    /** How far Seamstep carries its wielder, how many punctures each foe passed through takes, and the wait before the next. */
    public static final double SEAMSTEP_REACH              = 8;
    public static final int    SEAMSTEP_PUNCTURES          = 2;
    public static final int    SEAMSTEP_COOLDOWN_TICKS     = 160;
    /** How long the wielder stays out of reach after stepping through. */
    public static final int    SEAMSTEP_UNTOUCHABLE_TICKS  = 6;
    /** How much wider than the wielder the path is, for the foes it passes through. */
    public static final double SEAMSTEP_SWEEP              = 0.4;

    /** The warp scythe hits for this on top of the player's 1, at the void scythe's speed and reach. */
    public static final float  WARP_SCYTHE_DAMAGE          = 21;
    /** A warp wraith's health and blow, and how many one wielder keeps. It lasts as long as a void wraith. */
    public static final float  WARP_WRAITH_HEALTH          = 60;
    public static final float  WARP_WRAITH_DAMAGE          = 16;
    public static final int    WARP_WRAITH_MAX             = 5;

    /** How far the Gathering reaches for the foe its wielder looks at, and how much a foe's box is widened to forgive the aim. */
    public static final double GATHERING_REACH             = 24;
    public static final double GATHERING_AIM_SLACK         = 0.5;
    /** What each wraith passing through the foe deals, through armor. */
    public static final float  GATHERING_DAMAGE            = 30;
    /** Ticks between one wraith stooping and the next, the speed they stoop at, and how long one flies before it strikes wherever it is. */
    public static final int    GATHERING_GAP_TICKS         = 4;
    public static final double GATHERING_SPEED             = 1.4;
    public static final int    GATHERING_FLIGHT_TICKS      = 30;

    /** What the thrown warp spear hits for when it strikes a mob. It jabs as the void spear does. */
    public static final float  WARP_SPEAR_THROW_DAMAGE     = 28;
    /** The warp spear's hole: its radius at full size, its whole life, how far it draws from, and what each crush deals. */
    public static final double WARP_HOLE_RADIUS            = 1.5;
    public static final int    WARP_HOLE_TICKS             = 80;
    public static final double WARP_HOLE_PULL_RANGE        = 9;
    public static final float  WARP_HOLE_CRUSH_DAMAGE      = 14;
    /** How far past the hole's edge Fall Through still takes a mob as held, and how hard it throws them outward and up. */
    public static final double FALL_THROUGH_HOLD_SLACK     = 0.5;
    public static final double FALL_THROUGH_THROW          = 1.1;
    public static final double FALL_THROUGH_LIFT           = 0.45;
    /** Ticks the hole takes to shrink to a point once its thrower falls through, before it bursts and throws what it held. */
    public static final int    FALL_THROUGH_COLLAPSE_TICKS = 3;
    /** Ticks the spear lingers after the burst, unseen, while the ring it leaves runs out over the ground. */
    public static final int    FALL_THROUGH_RING_TICKS     = 6;

    /** How long the warp crossbow takes to load, against a crossbow's 25 ticks, and what its bolt hits for. */
    public static final int    WARP_CROSSBOW_CHARGE_TICKS  = 12;
    public static final float  WARP_BOLT_DAMAGE            = 26;
    /** The most mobs a warp link holds, and how long it lasts unless struck again. */
    public static final int    WARP_LINK_MAX               = 5;
    public static final int    WARP_LINK_TICKS             = 200;

    /** Ticks Cinch takes to drag its mobs together, what each takes through armor for every other it meets, and how long they stay bound after. */
    public static final int    CINCH_PULL_TICKS            = 4;
    public static final float  CINCH_DAMAGE                = 8;
    public static final int    CINCH_BOUND_TICKS           = 30;
    /** The wait before the next Cinch, apart from the crossbow's own, so it still loads and shoots meanwhile. */
    public static final int    CINCH_COOLDOWN_TICKS        = 200;

    private BlightBalance()
    {
    }

    public static float unseamingDamage(float maxHealth)
    {
        return UNSEAMING_DAMAGE + UNSEAMING_HEALTH_SHARE * maxHealth;
    }

    public static float unseamingDamage(float maxHealth, boolean warp)
    {
        return warp ? WARP_UNSEAMING_DAMAGE + WARP_UNSEAMING_HEALTH_SHARE * maxHealth : unseamingDamage(maxHealth);
    }
}
