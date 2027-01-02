package net.voxelindustry.voidheart.client.body.farhand;

import net.minecraft.util.Mth;

/** When a far hand comes out, goes to something else near by, and goes back in, all in ticks. */
public final class HandMotion
{
    public static final float RISE = 4, SINK = 4, TURN = 3;
    public static final float LINGER = 20;
    private static final float SPREAD = 3, DRY = 6;
    /** How far the hand draws back before a knock, and how far past its rest it goes, in radians at the wrist. */
    private static final float DRAWN = 0.35F, STRUCK = 0.3F;

    private HandMotion()
    {
    }

    public static float out(float age, float letGo)
    {
        float risen = eased(age / RISE);
        return letGo < 0 ? risen : risen * (1 - eased(letGo / SINK));
    }

    public static float stain(float age, float letGo)
    {
        float spread = Mth.clamp(age / SPREAD, 0, 1);
        float dried = Mth.clamp((letGo - SINK / 2) / DRY, 0, 1);
        return spread * (1 - dried * dried);
    }

    public static boolean gone(float letGo)
    {
        return letGo > SINK / 2 + DRY;
    }

    public static float turned(float since)
    {
        return eased(since / TURN);
    }

    /** How a hand knocks as its bearer's arm swings: drawn back, under 0, then struck home and settling. */
    public static float knock(float swing)
    {
        if (swing <= 0 || swing >= 1)
            return 0;
        return swing < 0.35F ? -DRAWN * Mth.sin(swing / 0.35F * Mth.HALF_PI) : Mth.lerp(eased((swing - 0.35F) / 0.25F), -DRAWN, STRUCK) * (1 - eased((swing - 0.7F) / 0.3F));
    }

    private static float eased(float share)
    {
        return Mth.smoothstep(Mth.clamp(share, 0, 1));
    }
}
