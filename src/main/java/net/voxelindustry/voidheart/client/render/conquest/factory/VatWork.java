package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;

/** How the vat lets a body down in two pulls, dunks it as the red climbs it and lifts it in three, its notches open for one too low for the lip. Pure and unit tested. */
final class VatWork
{
    static final int   DIP = 1, DOWN = 2, LIFT = 25, OUT = 27;
    /** Where its feet come to, in blocks over the floor. */
    static final float FEET = 0.58F;
    private static final float FIRST_PULL = 0.55F, DUNK = 0.07F;
    private static final int   DUNK_EVERY = 4, LIP_THICK = 2;
    /** How many cells before the vat a low body is as the notches open for it, and how many past it as they shut. */
    private static final int   BEFORE = 3, AFTER = 2;

    private VatWork()
    {
    }

    static float down(int beat, float since)
    {
        float dunk = beat > DOWN && beat < LIFT && beat % DUNK_EVERY == 0 ? DUNK * Mth.sin(Mth.PI * Math.clamp((since - 1) / 12, 0, 1)) : 0;
        return Mth.lerp(Beat.struck(since - 1), hangs(beat - 1), hangs(beat)) + dunk;
    }

    private static float hangs(int beat)
    {
        if (beat <= 0 || beat >= OUT)
            return 0;
        if (beat < DOWN)
            return FIRST_PULL;
        return beat < LIFT ? 1 : 1 - (beat - LIFT + 1) / (float) (OUT - LIFT + 1);
    }

    static float soaked(int beat, float since)
    {
        return Math.clamp((beat - DOWN - 1 + Math.clamp(since / Beat.LENGTH, 0, 1)) / (LIFT - DOWN - 1), 0, 1);
    }

    static boolean low(float feet)
    {
        return feet * 16 < StationGeometry.LIP + LIP_THICK;
    }

    static boolean opens(HungBody body, int past)
    {
        return past == 0 ? body.stage() == HungBody.Stage.BLED : past >= -BEFORE && past <= AFTER;
    }

    /** They open on the beat, and shut only once whatever went through has gone by. */
    static float open(boolean before, boolean now, float since)
    {
        return Mth.lerp(now ? Beat.struck(since) : PressWork.eased((since - Beat.PULL) / Beat.PULL), before ? 1 : 0, now ? 1 : 0);
    }

    static float blood(float open)
    {
        return Mth.lerp(Math.clamp(open, 0, 1), StationGeometry.BLOOD_HIGH, StationGeometry.BLOOD_LOW) / 16;
    }
}
