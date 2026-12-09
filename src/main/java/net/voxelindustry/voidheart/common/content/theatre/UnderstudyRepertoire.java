package net.voxelindustry.voidheart.common.content.theatre;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Grand Theatre's Understudy has learned to play, and how each act runs. It starts knowing only a slap; every kind of blow a player lands
 * on it (a sword, an axe, a bow, a trident or spear, a mace) it learns for good and plays back from then on with a prop of its own. In a limelight's
 * beam it performs: every act opens on a flourish, but then winds up and recovers in half the time, and it moves faster.
 */
public final class UnderstudyRepertoire
{
    /** Ticks of flourish before each act it performs in the light, after which its windup runs at twice the speed. */
    public static final int FLOURISH_TICKS = 8;
    /** Ticks an act's strike pose holds once it lands. */
    public static final int STRIKE_TICKS = 8;
    public static final double LIT_SPEED = 1.4;
    /** How long it stays lit after a beam leaves it. */
    public static final int LIT_GRACE = 10;

    public static final double SWING_ARC_DEGREES = 120;
    public static final double MACE_RADIUS = 2.5;
    public static final double MACE_LEAP_LIFT = 0.55;
    public static final int MACE_AIR_LIMIT = 24;
    /** Blocks a tick it charges through a thrust, for up to {@link #STRIKE_TICKS}. */
    public static final double THRUST_SPEED = 0.75;
    public static final int AXE_SHIELD_SECONDS = 5;
    /** How far it keeps from a foe when the bow is all it can reach them with. */
    public static final double BOW_STANDOFF = 9;

    public enum Act
    {
        // reach from, reach to, windup, recovery, damage
        SLAP(0, 2.6, 7, 16, 4, false),
        SWORD(0, 3.0, 6, 14, 6, true),
        AXE(0, 3.0, 14, 28, 10, true),
        BOW(5, 16, 20, 30, 5, true),
        TRIDENT(2.5, 7, 10, 40, 7, true),
        MACE(2, 6, 14, 50, 9, true);

        public final double reachFrom;
        public final double reachTo;
        public final int windup;
        public final int recovery;
        public final float damage;
        public final boolean learnable;

        Act(double reachFrom, double reachTo, int windup, int recovery, float damage, boolean learnable)
        {
            this.reachFrom = reachFrom;
            this.reachTo = reachTo;
            this.windup = windup;
            this.recovery = recovery;
            this.damage = damage;
            this.learnable = learnable;
        }

        public boolean reaches(double distance)
        {
            return distance >= reachFrom && distance <= reachTo;
        }

        /** The bit this act takes in a repertoire. */
        public int bit()
        {
            return 1 << ordinal();
        }

        /** Whether it closes on a foe to play this act, rather than keeping its distance. */
        public boolean isClose()
        {
            return this != BOW;
        }
    }

    private static final Act[] ACTS = Act.values();

    /** What kind of blow landed on it, read from the attack. */
    public enum Blow
    {
        SWORD, AXE, ARROW, TRIDENT, SPEAR, MACE, OTHER;

        public Act act()
        {
            return switch (this)
            {
                case SWORD -> Act.SWORD;
                case AXE -> Act.AXE;
                case ARROW -> Act.BOW;
                case TRIDENT, SPEAR -> Act.TRIDENT;
                case MACE -> Act.MACE;
                case OTHER -> null;
            };
        }
    }

    private UnderstudyRepertoire()
    {
    }

    public static boolean knows(int repertoire, Act act)
    {
        return !act.learnable || (repertoire & act.bit()) != 0;
    }

    /** The repertoire after a blow of this kind, the same when it already knew it or the blow teaches nothing. */
    public static int learn(int repertoire, Blow blow)
    {
        var act = blow.act();
        return act == null ? repertoire : repertoire | act.bit();
    }

    public static List<Act> known(int repertoire)
    {
        var acts = new ArrayList<Act>();
        for (var act : ACTS)
        {
            if (act.learnable && knows(repertoire, act))
                acts.add(act);
        }
        return acts;
    }

    /**
     * The acts it could open with a foe this far, of those it knows. The slap is only there when none of its learned acts reach, so a learned one
     * always plays in its place.
     */
    public static List<Act> playable(int repertoire, double distance)
    {
        var acts = new ArrayList<Act>();
        for (var act : known(repertoire))
        {
            if (act.reaches(distance))
                acts.add(act);
        }
        if (acts.isEmpty() && Act.SLAP.reaches(distance))
            acts.add(Act.SLAP);
        return acts;
    }

    /** Whether it keeps its distance: the bow is the only thing it knows. */
    public static boolean keepsDistance(int repertoire)
    {
        var known = known(repertoire);
        return !known.isEmpty() && known.stream().noneMatch(Act::isClose);
    }

    /** Ticks from an act's start to its strike: its windup, or in the light a flourish and then the windup at twice the speed. */
    public static int strikeAt(Act act, boolean lit)
    {
        return lit ? FLOURISH_TICKS + (act.windup + 1) / 2 : act.windup;
    }

    /** Ticks from an act's start until it ends. */
    public static int length(Act act, boolean lit)
    {
        return strikeAt(act, lit) + STRIKE_TICKS;
    }

    /** Ticks after an act ends before it may open another. */
    public static int recovery(Act act, boolean lit)
    {
        return lit ? act.recovery / 2 : act.recovery;
    }

    /** Whether something at dx, dz lies within the arc in front of a body facing this yaw, yaw 0 facing +z. */
    public static boolean inFront(double dx, double dz, float yawDegrees)
    {
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4)
            return true;
        double yaw = Math.toRadians(yawDegrees);
        double facingX = -Math.sin(yaw);
        double facingZ = Math.cos(yaw);
        return (dx * facingX + dz * facingZ) / length >= Math.cos(Math.toRadians(SWING_ARC_DEGREES / 2));
    }

    /** How hard a mace's slam strikes something this far from where it lands: whole at the middle, half at the edge. */
    public static float slamDamage(double distance)
    {
        if (distance > MACE_RADIUS)
            return 0;
        return (float) (Act.MACE.damage * (1 - 0.5 * distance / MACE_RADIUS));
    }

    /** The act encoded for syncing, 0 for none. */
    public static int encode(Act act)
    {
        return act == null ? 0 : act.ordinal() + 1;
    }

    public static Act decode(int code)
    {
        return code <= 0 || code > ACTS.length ? null : ACTS[code - 1];
    }
}
