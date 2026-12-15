package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The fight for a keep's top: Contravoid paid into the suture of its tear while someone holds the chamber, at most so fast; the suture unwinding once
 * the chamber has stood empty a while; the waves sent up the tower meanwhile; and the closing once it is paid. Saved with its keep. Pure, so it is unit
 * tested: the world's side is {@code KeepHolding}.
 */
public final class KeepHold
{
    /** A time that never came. */
    public static final long NEVER = Long.MIN_VALUE / 2;

    public static final Codec<KeepHold> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("paid", 0).forGetter(hold -> hold.paid),
            Codec.LONG.optionalFieldOf("held_at", NEVER).forGetter(hold -> hold.heldAt),
            Codec.LONG.optionalFieldOf("closing_since", -1L).forGetter(hold -> hold.closingSince),
            Codec.LONG.optionalFieldOf("last_wave", NEVER).forGetter(hold -> hold.lastWave),
            Codec.INT.optionalFieldOf("waves", 0).forGetter(hold -> hold.waves),
            Codec.INT.optionalFieldOf("attempt", 0).forGetter(hold -> hold.attempt)
    ).apply(instance, KeepHold::new));

    public enum Step
    {
        NONE,
        /** The suture just unwound to nothing. */
        UNWOUND,
        /** It was just paid and starts to close. */
        CLOSING,
        /** Its closing is done: the keep falls. */
        CLOSED
    }

    private int  paid;
    private long heldAt;
    private long closingSince;
    private long lastWave;
    private int  waves;
    private int  attempt;

    // What a relay may still bring, accrued since it was last looked at; not saved
    private double credit;
    private long   creditAt = NEVER;

    public KeepHold()
    {
        this(0, NEVER, -1, NEVER, 0, 0);
    }

    private KeepHold(int paid, long heldAt, long closingSince, long lastWave, int waves, int attempt)
    {
        this.attempt = attempt;
        this.paid = Math.clamp(paid, 0, KeepBalance.SUTURE_COST);
        this.heldAt = heldAt;
        this.closingSince = Math.max(-1, closingSince);
        this.lastWave = lastWave;
        this.waves = Math.max(0, waves);
    }

    public int paid()
    {
        return paid;
    }

    /** Share of its suture paid, from 0 to 1. */
    public float share()
    {
        return paid / (float) KeepBalance.SUTURE_COST;
    }

    public long heldAt()
    {
        return heldAt;
    }

    /** When it started to close, or -1. */
    public long closingSince()
    {
        return closingSince;
    }

    public boolean isClosing()
    {
        return closingSince >= 0;
    }

    public int waves()
    {
        return waves;
    }

    /** How many times its suture has unwound to nothing, so a wave knows the attempt it climbed for. */
    public int attempt()
    {
        return attempt;
    }

    /** Someone stands in the chamber now. */
    public void hold(long now)
    {
        heldAt = now;
    }

    /** Whether someone stood in the chamber lately enough that it pours. */
    public boolean held(long now)
    {
        return now - heldAt <= KeepBalance.HELD_FRESH;
    }

    /** How long the chamber has stood empty, or 0 while it is held. */
    public long emptyFor(long now)
    {
        return held(now) ? 0 : now - heldAt;
    }

    /** How much Contravoid it would take now: none unless held and still open, and no faster than its intake. */
    public int room(long now)
    {
        if (isClosing() || !held(now))
            return 0;
        return (int) Math.min(KeepBalance.SUTURE_COST - paid, Math.floor(creditAt(now)));
    }

    private double creditAt(long now)
    {
        if (creditAt == NEVER)
            return KeepBalance.SUTURE_BURST;
        return Math.min(KeepBalance.SUTURE_BURST, credit + Math.max(0, now - creditAt) * KeepBalance.SUTURE_INTAKE);
    }

    /**
     * Pours Contravoid in, as much as it has room for now.
     *
     * @return how much it took
     */
    public int pay(int offered, long now)
    {
        int taken = Math.min(Math.max(0, offered), room(now));
        if (taken <= 0)
            return 0;
        credit = creditAt(now) - taken;
        creditAt = now;
        // The first Contravoid sets the climb going: its first wave comes a little after
        if (paid == 0 && now - lastWave >= KeepBalance.WAVE_EVERY)
            lastWave = now - KeepBalance.WAVE_EVERY + KeepBalance.WAVE_LEAD;
        paid += taken;
        return taken;
    }

    /** Pays it outright, past its intake and whether held, for review. */
    public void force(int amount)
    {
        if (isClosing())
            return;
        paid = Math.clamp(paid + (long) amount, 0, KeepBalance.SUTURE_COST);
    }

    /** Leaves the chamber empty as of long ago, so the suture unwinds now, for review. */
    public void abandon(long now)
    {
        heldAt = now - KeepBalance.EMPTY_GRACE - 1;
    }

    /**
     * One tick of its clock: paid, it starts to close and closes on time; left empty past its grace, its suture unwinds.
     */
    public Step step(long now)
    {
        if (isClosing())
            return now - closingSince >= KeepBalance.CLOSE_TICKS ? Step.CLOSED : Step.NONE;
        if (paid >= KeepBalance.SUTURE_COST)
        {
            closingSince = now;
            return Step.CLOSING;
        }
        if (paid > 0 && emptyFor(now) > KeepBalance.EMPTY_GRACE)
        {
            paid = Math.max(0, paid - unwindPerTick());
            if (paid == 0)
            {
                waves = 0;
                // The next attempt's first wave comes its lead after it first pours, as this one's did
                lastWave = NEVER;
                attempt++;
                return Step.UNWOUND;
            }
        }
        return Step.NONE;
    }

    static int unwindPerTick()
    {
        return Math.ceilDiv(KeepBalance.SUTURE_COST, KeepBalance.UNWIND_TICKS);
    }

    /** Whether a wave should climb now: only while it pours and holds, every so often, and while not too many stand already. */
    public boolean waveDue(long now, int standing)
    {
        return paid > 0 && !isClosing() && held(now) && now - lastWave >= KeepBalance.WAVE_EVERY && standing < KeepBalance.WAVE_MOST;
    }

    /**
     * Sends the next wave now.
     *
     * @return who climbs in it, no more than room is left for
     */
    public List<KeepGarrison.Troop> sendWave(long now, int standing)
    {
        lastWave = now;
        var wave = wave(waves++);
        return wave.subList(0, Math.max(0, Math.min(wave.size(), KeepBalance.WAVE_MOST - standing)));
    }

    /**
     * Who climbs in a wave, counted from 0 since the suture first poured: guards and hallebardiers by turns, more each second wave, and from the third
     * a knight at their head.
     */
    public static List<KeepGarrison.Troop> wave(int number)
    {
        int size = Math.min(KeepBalance.WAVE_LARGEST, KeepBalance.WAVE_FIRST + number / 2);
        var troops = new ArrayList<KeepGarrison.Troop>(size);
        if (number >= 2)
            troops.add(KeepGarrison.Troop.KNIGHT);
        while (troops.size() < size)
            troops.add(troops.size() % 2 == 0 ? KeepGarrison.Troop.GUARD : KeepGarrison.Troop.HALLEBARDIER);
        return troops;
    }

    // Its closing, as both sides time it from when it started

    /** How fast the bands still turn, from 1 to 0 as they slow to a stop. */
    public static float turning(float since)
    {
        float left = 1 - Math.clamp(since / KeepBalance.BANDS_STOP, 0, 1);
        return left * left;
    }

    /** How far the slit has drawn shut, from 0 to 1, once the bands have stopped. */
    public static float shut(float since)
    {
        float t = Math.clamp((since - KeepBalance.BANDS_STOP) / (KeepBalance.SLIT_SHUT - KeepBalance.BANDS_STOP), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** How far the bands have fallen, from 0 hanging to 1 on the floor, falling as a dropped thing does. */
    public static float fallen(float since)
    {
        float t = Math.clamp((since - KeepBalance.SLIT_SHUT) / (KeepBalance.BANDS_LAND - KeepBalance.SLIT_SHUT), 0, 1);
        return t * t;
    }

    /**
     * Where the top chamber cracks open as the keep falls, from the tear's column at the keep's base: a jagged split across the roof from one wall to
     * the other, gaping in the middle, its parapet broken at both ends and running a little way down each wall. Never below the chamber's floor, so the
     * keep below stands whole.
     */
    public static List<int[]> cracks(long seed)
    {
        var random = new Random(seed ^ 0x6B656570L);
        boolean alongX = random.nextBoolean();
        Set<Long> seen = new LinkedHashSet<>();
        var cracks = new ArrayList<int[]>();
        int across = random.nextInt(3) - 1;
        int half = KeepPlan.KEEP_HALF;
        for (int along = -half; along <= half; along++)
        {
            across = Math.clamp(across + random.nextInt(3) - 1, -2, 2);
            int gape = Math.abs(along) <= 1 ? 2 : Math.abs(along) <= 3 ? 1 : 0;
            for (int width = -gape / 2; width <= (gape + 1) / 2; width++)
                add(cracks, seen, alongX, along, KeepPlan.KEEP_ROOF, across + width);
            if (Math.abs(along) == half)
            {
                add(cracks, seen, alongX, along, KeepPlan.KEEP_ROOF + 1, across);
                int down = 1 + random.nextInt(3);
                for (int h = 1; h <= down; h++)
                    add(cracks, seen, alongX, along, KeepPlan.KEEP_ROOF - h, across + (h == down ? random.nextInt(3) - 1 : 0));
            }
        }
        return cracks;
    }

    private static void add(List<int[]> cracks, Set<Long> seen, boolean alongX, int along, int h, int across)
    {
        int x = alongX ? along : across;
        int z = alongX ? across : along;
        if (h < KeepPlan.CHAMBER_FEET || !seen.add(((long) x & 0xFFFF) << 32 | ((long) h & 0xFFFF) << 16 | (long) z & 0xFFFF))
            return;
        cracks.add(new int[] { x, h, z });
    }
}
