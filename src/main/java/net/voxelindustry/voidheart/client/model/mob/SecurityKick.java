package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** The kick every walking machine of the Underway shares, its leg drawn back and then driven out level in front. */
final class SecurityKick
{
    private static final float BACK = 0.6F;
    private static final float OUT = 1.45F;

    private SecurityKick()
    {
    }

    /** @param kick how far the leg swings, from -1 drawn back to 1 straight out in front; at 0 it walks on as it did */
    static void pose(ModelPart leg, float kick)
    {
        leg.xRot = Mth.lerp(Math.min(1, Math.abs(kick) * 3), leg.xRot, kick < 0 ? -kick * BACK : -kick * OUT);
    }
}
