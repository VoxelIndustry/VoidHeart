package net.voxelindustry.voidheart.client.body.bearing;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.body.bearing.Splinters;

/** How far each of a bearer's splinters trails the turn of their head, and how brightly it glows, a tick at a time. */
public final class SplinterDrift
{
    public static final float MOST = 50;

    private static final float SLOWEST = 0.14F, QUICKEST = 0.34F;
    private static final float LIGHTS = 0.14F, FADES = 0.07F;

    private final float[] trails = new float[Splinters.COUNT], trailed = new float[Splinters.COUNT];
    private final float[] lights = new float[Splinters.COUNT], lit = new float[Splinters.COUNT];

    private float   yaw;
    private boolean started;

    public void tick(float headYaw, int lighting)
    {
        float turned = started ? Mth.wrapDegrees(headYaw - yaw) : 0;
        yaw = headYaw;
        started = true;
        for (int splinter = 0; splinter < Splinters.COUNT; splinter++)
        {
            trailed[splinter] = trails[splinter];
            lit[splinter] = lights[splinter];
            trails[splinter] = Math.clamp((trails[splinter] - turned) * (1 - follows(splinter)), -MOST, MOST);
            boolean glows = (lighting >> splinter & 1) != 0;
            lights[splinter] = Math.clamp(lights[splinter] + (glows ? LIGHTS : -FADES), 0, 1);
        }
    }

    /** No two of them keep up alike. */
    private static float follows(int splinter)
    {
        return Mth.lerp(splinter * 7 % Splinters.COUNT / (Splinters.COUNT - 1F), SLOWEST, QUICKEST);
    }

    /** In degrees, behind the head's own turn. */
    public float trail(int splinter, float partialTicks)
    {
        return Mth.lerp(partialTicks, trailed[splinter], trails[splinter]);
    }

    public float light(int splinter, float partialTicks)
    {
        return Mth.smoothstep(Mth.lerp(partialTicks, lit[splinter], lights[splinter]));
    }
}
