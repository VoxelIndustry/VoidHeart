package net.voxelindustry.voidheart.common.content.rune;

import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.RuneBalance.*;

/**
 * What a rune's tempers make of it, apart from the game. Each temper is a crystal habit and means in a rune what it means in a cell: Searing lets go at once,
 * stronger and shorter, and rests longer; Still holds, lingering and slower to land; Wrung drinks back part of the harm it does as charge; Deep reaches
 * further, stronger in the void and weaker out of it; Scoured cleanses and does no harm; Clear spares its user and their allies; Fouled is stronger and
 * corrupts its user. Teeth, a profane temper, bites harder than Searing without resting longer, opens a wound with every harm, and corrupts its user too.
 *
 * @param strength   how hard it acts: harm, healing, pushes
 * @param duration   how long what it leaves lasts: burns, holds, wards
 * @param range      how far it reaches and how wide it spreads
 * @param rest       how long its carrier waits before it answers again
 * @param speed      how fast its bolt flies
 * @param harms      whether it may harm at all
 * @param spares     whether its user and their allies are left out of what it spreads over
 * @param wrung      charge drunk back for each point of harm done
 * @param bites      whether every harm it does opens a bleeding wound
 * @param corruption corruption each use costs its user
 */
public record RuneTempering(float strength, float duration, float range, float rest, float speed, boolean harms, boolean spares, float wrung, boolean bites,
                            int corruption)
{
    public static final RuneTempering PLAIN = new RuneTempering(1, 1, 1, 1, 1, true, false, 0, false, 0);

    /**
     * @param inVoid whether the rune acts in the void: the pockets, the dungeons, the Daedalus or the Shores
     */
    public static RuneTempering of(Set<Glyph> tempers, boolean inVoid)
    {
        float strength = 1, duration = 1, range = 1, rest = 1, speed = 1, wrung = 0;
        boolean harms = true, spares = false, bites = false;
        int corruption = 0;
        if (tempers.contains(Glyph.SEARING))
        {
            strength *= SEARING_STRENGTH;
            duration *= SEARING_DURATION;
            rest *= SEARING_REST;
        }
        if (tempers.contains(Glyph.STILL))
        {
            duration *= STILL_DURATION;
            speed *= STILL_SPEED;
        }
        if (tempers.contains(Glyph.WRUNG))
            wrung = WRUNG_CHARGE_PER_HARM;
        if (tempers.contains(Glyph.DEEP))
        {
            range *= DEEP_RANGE;
            strength *= inVoid ? DEEP_IN_VOID : DEEP_OUT_OF_VOID;
        }
        if (tempers.contains(Glyph.SCOURED))
            harms = false;
        if (tempers.contains(Glyph.CLEAR))
            spares = true;
        if (tempers.contains(Glyph.FOULED))
            strength *= FOULED_STRENGTH;
        if (tempers.contains(Glyph.TEETH))
        {
            strength *= TEETH_STRENGTH;
            bites = true;
        }
        for (var temper : tempers)
            corruption += RuneBalance.corruption(temper);
        var tempering = new RuneTempering(strength, duration, range, rest, speed, harms, spares, wrung, bites, corruption);
        // An addon's tempers stretch it after the mod's own
        for (var temper : tempers)
            if (temper.temper() != null)
                tempering = temper.temper().temper(tempering, inVoid);
        return tempering;
    }

    /** As {@link #of(Set, boolean)}, then stretched by an addon's form as by one more temper. */
    public static RuneTempering of(RuneEffects.Cast cast, boolean inVoid)
    {
        return cast.form().form().temper(of(cast.tempers(), inVoid));
    }

    public int ticks(int base)
    {
        return Math.max(1, Math.round(base * duration));
    }

    public float seconds(float base)
    {
        return base * duration;
    }

    public double reach(double base)
    {
        return base * range;
    }

    public int restTicks(int base)
    {
        return Math.round(base * rest);
    }
}
