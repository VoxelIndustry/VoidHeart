package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.Mth;

/**
 * How the figure comes out of the plot, in ticks since the player first looked at it: the dirt stirs and its hands claw up through it, head and shoulders
 * follow as it drags itself forward over the edge, then it rises into its slouch and walks.
 */
public final class PsalmTimeline
{
    public static final int HAND_AT     = 12;
    public static final int SHOULDERS   = 45;
    public static final int STANDING    = 80;
    public static final int DIRT_UNTIL  = 70;

    public static final float BURIED_DEPTH   = 2.1F;
    public static final float SHOULDER_DEPTH = 0.75F;

    public static final float LEAN_DIGGING  = -5;
    public static final float LEAN_DRAGGING = 50;
    public static final float SLOUCH        = 22;

    // Arm pitches in degrees, as the player model takes them: -180 straight up, -90 straight ahead
    public static final float ARMS_UP       = -170;
    public static final float ARMS_PULLING  = -105;
    public static final float ARMS_REACHING = -88;
    public static final float CLAW_SWING    = 28;
    public static final float CLAW_RATE     = 0.45F;
    public static final int   CLAW_SETTLE   = 10;

    public static final int LUNGE_TICKS = 6;

    private PsalmTimeline()
    {
    }

    // Blocks below the ground of the figure's feet
    public static float depth(float sinceLooked)
    {
        if (sinceLooked < HAND_AT)
            return BURIED_DEPTH;
        if (sinceLooked < SHOULDERS)
            return Mth.lerp(ease((sinceLooked - HAND_AT) / (SHOULDERS - HAND_AT)), BURIED_DEPTH - 0.35F, SHOULDER_DEPTH);
        if (sinceLooked < STANDING)
            return Mth.lerp(ease((sinceLooked - SHOULDERS) / (STANDING - SHOULDERS)), SHOULDER_DEPTH, 0);
        return 0;
    }

    public static float lean(float sinceLooked)
    {
        if (sinceLooked < SHOULDERS)
            return Mth.lerp(ease((sinceLooked - HAND_AT) / (SHOULDERS - HAND_AT)), LEAN_DIGGING, LEAN_DRAGGING);
        if (sinceLooked < STANDING)
            return Mth.lerp(ease((sinceLooked - SHOULDERS) / (STANDING - SHOULDERS)), LEAN_DRAGGING, SLOUCH);
        return SLOUCH;
    }

    // The two arms, side 0 and 1, claw in turn while it drags itself out
    public static float armPitch(float sinceLooked, int side)
    {
        float base;
        if (sinceLooked < SHOULDERS)
            base = Mth.lerp(ease((sinceLooked - HAND_AT) / (SHOULDERS - HAND_AT)), ARMS_UP, ARMS_PULLING);
        else if (sinceLooked < STANDING)
            base = Mth.lerp(ease((sinceLooked - SHOULDERS) / (STANDING - SHOULDERS)), ARMS_PULLING, ARMS_REACHING);
        else
            return ARMS_REACHING;
        float clawing = sinceLooked >= HAND_AT ? Mth.sin(sinceLooked * CLAW_RATE + side * Mth.PI) * CLAW_SWING : 0;
        return base + clawing * Mth.clamp((STANDING - sinceLooked) / CLAW_SETTLE, 0, 1);
    }

    public static boolean walking(float sinceLooked)
    {
        return sinceLooked >= STANDING;
    }

    public static boolean stirring(float sinceLooked)
    {
        return sinceLooked >= 0 && sinceLooked < DIRT_UNTIL;
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
