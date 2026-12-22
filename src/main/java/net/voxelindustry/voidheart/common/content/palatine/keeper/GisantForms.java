package net.voxelindustry.voidheart.common.content.palatine.keeper;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.GisantBalance.*;

/**
 * What a Gisant does with its glaive, tick by tick, the same for the blade drawn and the one that lands. Two that stand across from one another work one
 * form at once, each the other's reflection, so their blades come to whoever stands between them together. Pure and unit tested.
 */
public final class GisantForms
{
    public enum Form
    {
        SWEEP(SWEEP_WINDUP, SWEEP_TICKS, SWEEP_REST),
        /** A sweep and then its twin's own answer to it, from one left with nobody across from it. */
        BOTH(SWEEP_WINDUP, SWEEP_TICKS * 2 + TURNED, SWEEP_REST),
        CLEAVE(CLEAVE_WINDUP, CLEAVE_TICKS, CLEAVE_REST);

        public final int windup, blow, rest;

        Form(int windup, int blow, int rest)
        {
            this.windup = windup;
            this.blow = blow;
            this.rest = rest;
        }

        public int ticks()
        {
            return windup + blow + rest;
        }

        public boolean lands(double ticks)
        {
            return ticks > windup && ticks <= windup + blow;
        }
    }

    /** How long the blade hangs at the end of the first of two sweeps. */
    private static final int TURNED = 7;

    /**
     * Where the glaive points: how far round from the way its bearer faces, to its right positive, and how far up from level, in degrees.
     */
    public record Aim(double round, double up)
    {
    }

    /** How it is carried as it strides: at its right side, its blade up. */
    public static final Aim CARRIED = new Aim(35, 82);
    private static final double LOW = -20, DRAWN_UP = 14;

    private GisantForms()
    {
    }

    /**
     * Where the glaive points so far into a form.
     *
     * @param side 1 for a sweep from its left to its right, -1 for its reflection
     */
    public static Aim aim(Form form, int side, double ticks)
    {
        double rest = Math.clamp((ticks - form.windup - form.blow) / form.rest, 0, 1);
        return switch (form)
        {
            case SWEEP, BOTH ->
            {
                if (ticks <= form.windup)
                {
                    double t = ease(Math.min(1, ticks / (form.windup * 0.6)));
                    double drawn = ease(Math.clamp((ticks - form.windup * 0.6) / (form.windup * 0.4), 0, 1));
                    yield new Aim(mix(t, CARRIED.round, -side * SWEEP_ARC), mix(t, CARRIED.up, DRAWN_UP) + mix(drawn, 0, LOW - DRAWN_UP));
                }
                double end = form == Form.BOTH ? -side : side;
                if (ticks <= form.windup + form.blow)
                    yield new Aim(swept(form, side, ticks), LOW);
                double t = ease(rest);
                yield new Aim(mix(t, end * SWEEP_ARC, CARRIED.round), mix(t, LOW, CARRIED.up));
            }
            case CLEAVE ->
            {
                if (ticks <= form.windup)
                {
                    double t = ease(Math.min(1, ticks / (form.windup * 0.7)));
                    yield new Aim(mix(t, CARRIED.round, 0), mix(t, CARRIED.up, 118));
                }
                double t = Math.clamp((ticks - form.windup) / form.blow, 0, 1);
                double raised = ease(Math.clamp((rest - 0.55) / 0.45, 0, 1));
                yield new Aim(mix(raised, 0, CARRIED.round), rest > 0 ? mix(raised, DOWN, CARRIED.up) : mix(t * t, 118, DOWN));
            }
        };
    }

    private static final double DOWN = -24;

    /** How far round a sweeping blade is. */
    private static double swept(Form form, int side, double ticks)
    {
        double at = ticks - form.windup;
        if (form == Form.SWEEP || at <= SWEEP_TICKS)
            return mix(Math.clamp(at / SWEEP_TICKS, 0, 1), -side * SWEEP_ARC, side * SWEEP_ARC);
        return mix(Math.clamp((at - SWEEP_TICKS - TURNED) / SWEEP_TICKS, 0, 1), side * SWEEP_ARC, -side * SWEEP_ARC);
    }

    /**
     * Whether the blade cuts somebody in the tick ending at {@code tick}.
     *
     * @param ahead how far before the bearer they stand, and {@code aside} how far to its right
     * @param feet  how high their feet are over the ground it stands on, and {@code head} the top of their head
     * @param girth half their width
     */
    public static boolean cuts(Form form, int side, int tick, double ahead, double aside, double feet, double head, double girth)
    {
        if (!form.lands(tick))
            return false;
        double far = Math.hypot(ahead, aside);
        if (form == Form.CLEAVE)
            return tick == form.windup + form.blow && ahead > INSIDE - girth && ahead < REACH + girth && Math.abs(aside) < CLEAVE_HALF + girth && feet < 2.5 && head > -1;
        // Whoever has jumped is over it, and it goes over whoever lies low enough
        if (far < INSIDE - girth || far > REACH + girth || feet > SWEEP_HIGH || head < SWEEP_LOW)
            return false;
        double from = swept(form, side, tick - 1), to = swept(form, side, tick);
        if (from == to)
            return false;
        double round = Math.toDegrees(Math.atan2(aside, ahead));
        double wide = Math.toDegrees(Math.atan2(girth, Math.max(far, 0.5)));
        return round >= Math.min(from, to) - wide && round <= Math.max(from, to) + wide;
    }

    private static double ease(double t)
    {
        return t * t * (3 - 2 * t);
    }

    private static double mix(double t, double from, double to)
    {
        return from + (to - from) * t;
    }
}
