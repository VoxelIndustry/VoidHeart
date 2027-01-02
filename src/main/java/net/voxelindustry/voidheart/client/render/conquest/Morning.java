package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;
import org.jspecify.annotations.Nullable;

/** The daylight that goes with a world's champion over land that has none left: a pool of it round them, which goes out where they fall. */
final class Morning
{
    /** Its reach in cells on the march, and once its champion has stood a while. */
    static final float MARCHING = 8.5F;
    static final float STANDING = 12;
    static final float BREAKS   = 50;
    static final float GOES_OUT = 45;
    private static final float WIDENS   = 0.04F;
    private static final float GUTTERS  = 0.35F;
    private static final float EDGE     = 2.5F;

    private float   x;
    private float   y;
    private float   z;
    private float   wasX;
    private float   wasY;
    private float   wasZ;
    private float   reach = MARCHING;
    private float   wasReach = MARCHING;
    private float   light;
    private float   wasLight;
    private boolean out;
    private boolean turned;

    /**
     * @param at    where the champion stands in cells, or null while nobody sees one
     * @param stand whether they aren't on the march
     * @param shown whether it was looked at before now, or else what went on before isn't played over
     */
    void tick(float @Nullable [] at, boolean stand, boolean shown)
    {
        boolean there = at != null;
        turned = shown && there != out;
        wasX = x;
        wasY = y;
        wasZ = z;
        wasReach = reach;
        wasLight = light;
        if (there)
        {
            x = at[0];
            y = at[1];
            z = at[2];
            if (!out)
            {
                wasX = x;
                wasY = y;
                wasZ = z;
                reach = wasReach = MARCHING;
            }
            reach = stand ? Math.min(STANDING, reach + WIDENS) : Math.max(MARCHING, reach - WIDENS);
        }
        out = there;
        light = !shown ? there ? 1 : 0 : Math.clamp(light + (there ? 1 / BREAKS : -1 / GOES_OUT), 0, 1);
        if (!shown)
            wasLight = light;
    }

    /** Whether it broke or began to go out this very tick. */
    boolean turned()
    {
        return turned;
    }

    boolean out()
    {
        return out;
    }

    float x(float partial)
    {
        return Mth.lerp(partial, wasX, x);
    }

    float y(float partial)
    {
        return Mth.lerp(partial, wasY, y);
    }

    float z(float partial)
    {
        return Mth.lerp(partial, wasZ, z);
    }

    /** How bright it is, flickering as a flame does while it goes out. */
    float light(float partial)
    {
        float bright = Mth.lerp(partial, wasLight, light);
        if (out || bright <= 0)
            return Mth.smoothstep(bright);
        return Mth.smoothstep(Math.min(1, bright * 1.6F)) * (1 - GUTTERS * ShoresNoise.smooth(bright * GOES_OUT * 0.45F, 3, 7));
    }

    float reach(float partial)
    {
        return Mth.lerp(partial, wasReach, reach) * Mth.smoothstep(Mth.lerp(partial, wasLight, light));
    }

    /** From 0 to 1 how much of it falls on a place, but for its ragged edge, which only the shader has. */
    float over(float atX, float atZ, float partial)
    {
        float light = light(partial);
        return light <= 0 ? 0 : light * Math.clamp((reach(partial) - (float) Math.hypot(atX - x(partial), atZ - z(partial))) / EDGE + 0.5F, 0, 1);
    }

    float[] uniform(float partial)
    {
        return new float[] { x(partial), z(partial), reach(partial), light(partial) };
    }
}
