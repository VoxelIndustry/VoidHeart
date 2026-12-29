package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood;

/**
 * How a Changeling holds itself at a moment, pure so that it is unit tested: each mood is one way of standing, eased into from the last. Cut, it goes through
 * the plant's fall instead, by {@link Fall}.
 *
 * @param lid    how far the lid is parted from the eye, and {@code petals} the other petals, in degrees
 * @param pitch  how far the bud is tipped down from where it looks, in degrees
 * @param drawn  how far the bud is drawn back along its own way, in pixels, less than nothing being thrust forward
 * @param leans  how far the stem leans ahead, in degrees
 * @param looks  how much of where the creature looks the bud follows
 * @param slump  how far the stem has slumped to one side, from 0 to 1
 * @param kneels how far the host has gone to its knees, from 0 to 1
 * @param lies   how far the host has lain down in an Espalier's arm, from 0 to 1
 * @param strike how far out a strike is, from 0 to 1
 * @param fall   how far along the plant's fall is
 */
record ChangelingMotion(float lid, float petals, float pitch, float drawn, float leans, float looks, float slump, float kneels, float lies, float strike, Fall fall)
{
    /**
     * A cut plant withering off its host.
     *
     * @param browned how far it has browned, {@code dropped} how far it has fallen off the host and {@code rooted} how much of its roots still shows
     * @param woken   how far the host has lifted its head, and {@code shut} whether its eyes are still shut
     */
    record Fall(float browned, float dropped, float rooted, float woken, boolean shut)
    {
        static final Fall NONE = new Fall(0, 0, 1, 0, true);

        static Fall at(float ticks)
        {
            float dropped = ramp(ticks, 14, 36);
            return new Fall(ramp(ticks, 0, 16), dropped * dropped, 1 - ramp(ticks, 16, 32), ease(ramp(ticks, 20, 38)),
                    ticks < OPENS || ticks >= BLINKS && ticks < BLINKS + BLINK_TICKS);
        }
    }

    /** When the host's eyes first open, and when they blink once after. */
    static final float OPENS = 24, BLINKS = 29, BLINK_TICKS = 3;

    private static final ChangelingMotion WALKING   = new ChangelingMotion(2, 18, 8, 0, 0, 1, 0, 0, 0, 0, Fall.NONE);
    private static final ChangelingMotion ROUSED    = new ChangelingMotion(46, 44, -14, 3, -14, 1, 0, 0, 0, 0, Fall.NONE);
    /** Its lid half shut over whoever it leans to. */
    private static final ChangelingMotion REGARDING = new ChangelingMotion(16, 30, 4, -1, 16, 1, 0, 0, 0, 0, Fall.NONE);
    private static final ChangelingMotion KNEELING  = new ChangelingMotion(0, 7, 30, 0, 0, 0, 1, 1, 0, 0, Fall.NONE);
    /** Its bud shut: an Espalier looks out of its own eye alone. */
    private static final ChangelingMotion BORNE     = new ChangelingMotion(0, 5, 10, 0, 0, 0, 0, 0, 1, 0, Fall.NONE);
    private static final ChangelingMotion DROOPING  = new ChangelingMotion(0, 5, 24, 0, 0, 0, 1, 0, 1, 0, Fall.NONE);

    /** The strike itself, quick out and slower back. */
    private static final float STRIKE_TICKS = 7;
    private static final float THRUST       = 6;
    static final float LUNGES               = 34;

    static ChangelingMotion of(Mood from, Mood mood, float ticks)
    {
        if (mood == Mood.CUT)
        {
            var fall = Fall.at(ticks);
            var was = at(from);
            float down = 1 - ease(ramp(ticks, 18, 38));
            return new ChangelingMotion(was.lid, was.petals, was.pitch, 0, 0, 0, was.slump, was.kneels * down, was.lies * down, 0, fall);
        }
        var held = at(from).toward(at(mood), ease(Mth.clamp(ticks / eases(from, mood), 0, 1)));
        if (from != Mood.ROUSED || mood != Mood.WALKING || ticks >= STRIKE_TICKS)
            return held;
        float strike = Mth.sin(Mth.PI * Mth.sqrt(Mth.clamp(ticks / STRIKE_TICKS, 0, 1)));
        return new ChangelingMotion(held.lid, held.petals, held.pitch, held.drawn - THRUST * strike, held.leans + LUNGES * strike, held.looks, 0, 0, 0, strike, Fall.NONE);
    }

    private static ChangelingMotion at(Mood mood)
    {
        return switch (mood)
        {
            case WALKING -> WALKING;
            case ROUSED -> ROUSED;
            case REGARDING -> REGARDING;
            case KNEELING, CUT -> KNEELING;
            case BORNE -> BORNE;
            case DROOPING -> DROOPING;
        };
    }

    /** How long it takes from one mood to the next, in ticks: drawn back just before the blow, and slow to lean to someone. */
    private static float eases(Mood from, Mood mood)
    {
        return switch (mood)
        {
            case ROUSED -> 8;
            case REGARDING -> 24;
            case KNEELING, DROOPING -> 12;
            case BORNE -> 24;
            case WALKING, CUT -> from == Mood.ROUSED ? 9 : 16;
        };
    }

    private ChangelingMotion toward(ChangelingMotion to, float far)
    {
        return new ChangelingMotion(Mth.lerp(far, lid, to.lid), Mth.lerp(far, petals, to.petals), Mth.lerp(far, pitch, to.pitch), Mth.lerp(far, drawn, to.drawn),
                Mth.lerp(far, leans, to.leans), Mth.lerp(far, looks, to.looks), Mth.lerp(far, slump, to.slump), Mth.lerp(far, kneels, to.kneels), Mth.lerp(far, lies, to.lies), 0, Fall.NONE);
    }

    private static float ramp(float ticks, float from, float to)
    {
        return Mth.clamp((ticks - from) / (to - from), 0, 1);
    }

    private static float ease(float far)
    {
        return far * far * (3 - 2 * far);
    }
}
