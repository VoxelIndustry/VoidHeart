package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * How the Seneschal duels, pure so its timings are unit tested. It stands in guard, its halberd level before it, and parries whatever comes at it from the
 * front, answering with a riposte {@link #RIPOSTE_TICKS} later. From guard it attacks in runs of up to three swings, and after a run it stands open for
 * {@link #OPEN_TICKS}, front included, its halberd's tip on the floor. Blows from its flanks and back always land.
 * <p>
 * One instance per Seneschal, ticked by it on the server; the client only sees the stance and move it syncs.
 */
public final class SeneschalDuel
{
    /** How far either side of its front a blow is met by its halberd. */
    public static final double FRONT_HALF_ANGLE = 60;
    /** From a parry to the riposte's blow, the blade drawn back meanwhile. */
    public static final int RIPOSTE_TICKS = 8;
    /** After the riposte's blow, before it settles back into guard. */
    public static final int RIPOSTE_RECOVERY = 6;
    public static final double RIPOSTE_REACH = 3.6;
    /** After each swing's blow, before the next swing or its opening. */
    public static final int SWING_RECOVERY = 6;
    /** How long it stands open after a run. */
    public static final int OPEN_TICKS = 30;
    /** The least it holds its guard before it may attack again. */
    public static final int GUARD_LEAST = 16;
    public static final int MOST_SWINGS = 3;
    /** Odds of a run of one, two or three swings. */
    private static final int[] RUN_WEIGHTS = { 2, 4, 4 };

    public enum Stance
    {
        GUARD,
        RIPOSTE,
        SWING,
        OPEN
    }

    /**
     * A halberd swing: its wind-up, how far it reaches, how wide either side of its front it sweeps, and its damage against the halberd's base.
     */
    public enum Move
    {
        WIDE(14, 3.2, 75, 1),
        THRUST(10, 4.2, 20, 1),
        OVERHEAD(18, 3.0, 35, 1.35F);

        public final int windup;
        public final double reach;
        public final double halfArc;
        public final float damage;

        Move(int windup, double reach, double halfArc, float damage)
        {
            this.windup = windup;
            this.reach = reach;
            this.halfArc = halfArc;
            this.damage = damage;
        }

        /** Ticks from its start to the end of its recovery. */
        public int length()
        {
            return windup + SWING_RECOVERY;
        }
    }

    /** What a tick brought about, for the Seneschal to act on. */
    public enum Event
    {
        NONE,
        /** The current move's blow lands now */
        STRIKE,
        RIPOSTE,
        OPENED,
        GUARDED
    }

    private Stance stance = Stance.GUARD;
    private int ticks;
    private final List<Move> run = new ArrayList<>();
    private int swing;

    public Stance stance()
    {
        return stance;
    }

    /** Ticks into its stance, or into the current swing while it swings. */
    public int ticks()
    {
        return ticks;
    }

    /** The swing under way, or null outside a run. */
    public Move move()
    {
        return stance == Stance.SWING ? run.get(swing) : null;
    }

    public boolean canAttack()
    {
        return stance == Stance.GUARD && ticks >= GUARD_LEAST;
    }

    /**
     * Whether a blow from this side is parried: only in guard, or while it draws back to riposte, and only within its front.
     */
    public boolean parries(float yaw, double dx, double dz)
    {
        boolean guarding = stance == Stance.GUARD || stance == Stance.RIPOSTE && ticks < RIPOSTE_TICKS;
        return guarding && isWithin(yaw, dx, dz, FRONT_HALF_ANGLE);
    }

    /**
     * Meets a blow: it draws back to riposte. A blow parried while already drawn back doesn't put the riposte off.
     */
    public void parry()
    {
        if (stance == Stance.RIPOSTE)
            return;
        stance = Stance.RIPOSTE;
        ticks = 0;
    }

    /**
     * Starts a run of swings, if it may attack.
     *
     * @return whether it started
     */
    public boolean attack(List<Move> moves)
    {
        if (!canAttack() || moves.isEmpty())
            return false;
        run.clear();
        run.addAll(moves.subList(0, Math.min(MOST_SWINGS, moves.size())));
        swing = 0;
        stance = Stance.SWING;
        ticks = 0;
        return true;
    }

    /** Back to guard at once, as when it loses its target. */
    public void reset()
    {
        stance = Stance.GUARD;
        ticks = 0;
        run.clear();
    }

    public Event tick()
    {
        ticks++;
        switch (stance)
        {
            case RIPOSTE ->
            {
                if (ticks == RIPOSTE_TICKS)
                    return Event.RIPOSTE;
                if (ticks >= RIPOSTE_TICKS + RIPOSTE_RECOVERY)
                {
                    stance = Stance.GUARD;
                    ticks = 0;
                    return Event.GUARDED;
                }
            }
            case SWING ->
            {
                var move = run.get(swing);
                if (ticks == move.windup)
                    return Event.STRIKE;
                if (ticks >= move.length())
                {
                    ticks = 0;
                    if (++swing < run.size())
                        return Event.NONE;
                    run.clear();
                    stance = Stance.OPEN;
                    return Event.OPENED;
                }
            }
            case OPEN ->
            {
                if (ticks >= OPEN_TICKS)
                {
                    stance = Stance.GUARD;
                    ticks = 0;
                    return Event.GUARDED;
                }
            }
            case GUARD ->
            {
            }
        }
        return Event.NONE;
    }

    /**
     * A run of swings for a target this far off: a thrust first when only it reaches, the rest drawn without repeating.
     */
    public static List<Move> run(RandomSource random, double distance)
    {
        int length = pickLength(random);
        var left = new ArrayList<>(List.of(Move.values()));
        var moves = new ArrayList<Move>();
        if (distance > Move.WIDE.reach)
        {
            moves.add(Move.THRUST);
            left.remove(Move.THRUST);
        }
        while (moves.size() < length)
            moves.add(left.remove(random.nextInt(left.size())));
        return moves;
    }

    private static int pickLength(RandomSource random)
    {
        int total = 0;
        for (int weight : RUN_WEIGHTS)
            total += weight;
        int pick = random.nextInt(total);
        for (int i = 0; i < RUN_WEIGHTS.length; i++)
        {
            pick -= RUN_WEIGHTS[i];
            if (pick < 0)
                return i + 1;
        }
        return MOST_SWINGS;
    }

    /** Whether a creature this far off and this way lies in a swing's sweep. */
    public static boolean inSweep(Move move, float yaw, double dx, double dz)
    {
        return dx * dx + dz * dz <= move.reach * move.reach && isWithin(yaw, dx, dz, move.halfArc);
    }

    /**
     * @param yaw the way it faces, in Minecraft's degrees
     */
    public static boolean isWithin(float yaw, double dx, double dz, double halfAngle)
    {
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-6)
            return true;
        double radians = Math.toRadians(yaw);
        double ahead = (-Math.sin(radians) * dx + Math.cos(radians) * dz) / length;
        return ahead >= Math.cos(Math.toRadians(halfAngle));
    }
}
