package net.voxelindustry.voidheart.client.palatine;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.world.palatine.PalatineAbyss;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

/**
 * Closes the fog in round whoever sinks into the halls' abyss, from how far they already see toward the floor's few blocks, its colour turning to
 * the murk's, and keeps how sunk the camera is for the horizon to swallow itself by.
 */
public final class PalatineAbyssClient
{
    private static double sunk;
    private static float fogEnd = Float.NaN;

    private PalatineAbyssClient()
    {
    }

    public static void fog(FogData fog, Camera camera, ClientLevel level)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY)
        {
            sunk = 0;
            fogEnd = Float.NaN;
            return;
        }
        sunk = PalatineAbyss.sunk(camera.position().y);
        if (sunk > 0)
        {
            // From where the land is wholly fogged now, by whichever of the two fogs ends first, so it closes in from the first block sunk
            float landEnd = Math.min(fog.environmentalEnd, fog.renderDistanceEnd);
            float landStart = Math.min(fog.environmentalStart, landEnd);
            fog.environmentalStart = PalatineAbyss.fog(landStart, PalatineAbyss.FLOOR_FOG_START, sunk);
            fog.environmentalEnd = PalatineAbyss.fog(landEnd, PalatineAbyss.FLOOR_FOG_END, sunk);
            fog.skyEnd = Math.min(fog.skyEnd, fog.environmentalEnd);
            fog.cloudEnd = Math.min(fog.cloudEnd, fog.environmentalEnd);
            float share = (float) sunk;
            int murk = PalatineAbyss.MURK;
            fog.color.set(Mth.lerp(share, fog.color.x, ARGB.red(murk) / 255F), Mth.lerp(share, fog.color.y, ARGB.green(murk) / 255F),
                    Mth.lerp(share, fog.color.z, ARGB.blue(murk) / 255F), fog.color.w);
        }
        fogEnd = fog.environmentalEnd;
    }

    /** How sunk into the abyss the camera was at the last fog, 0 out of the halls. */
    public static double sunk()
    {
        return sunk;
    }

    /** Where the land's fog ended at the last fog in the halls, for tests; NaN out of them. */
    public static float fogEnd()
    {
        return fogEnd;
    }
}
