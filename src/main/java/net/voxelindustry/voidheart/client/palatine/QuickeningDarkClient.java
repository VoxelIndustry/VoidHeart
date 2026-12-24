package net.voxelindustry.voidheart.client.palatine;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.palatine.quickening.Quickening;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningDark;

/** The dark that falls round the player between two waves of the breath while something grows at the Seat's foot near them, on their client alone. */
public final class QuickeningDarkClient
{
    private static final double NEAR = 160;
    /** The most it changes in a tick, so that it never snaps as its crystal opens or it falls. */
    private static final float  STEP = 0.05F;
    /** How much of the light it takes. */
    private static final float  TAKES = 0.9F;

    private static float dark, before;

    private QuickeningDarkClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(QuickeningDarkClient::tick);
    }

    /** How dark it is, 0 not at all to 1. */
    public static float now(float partialTicks)
    {
        return Mth.lerp(partialTicks, before, dark);
    }

    /** What is left of the light, 1 all of it. */
    public static float left(float partialTicks)
    {
        return 1 - TAKES * now(partialTicks);
    }

    private static void tick(Minecraft minecraft)
    {
        before = dark;
        if (minecraft.level == null || minecraft.player == null)
        {
            before = dark = 0;
            return;
        }
        dark = Mth.approach(dark, (float) wanted(minecraft), STEP);
    }

    private static double wanted(Minecraft minecraft)
    {
        var at = minecraft.gameRenderer.mainCamera().position();
        double phase = PalatineBreathClient.cameraPhase(at.x, at.z, 0);
        if (Double.isNaN(phase))
            return 0;
        for (var entity : minecraft.level.entitiesForRendering())
        {
            if (entity instanceof Quickening quickening && quickening.isAlive() && quickening.position().closerThan(at, NEAR))
                return QuickeningDark.dark(phase, quickening.phase());
        }
        return 0;
    }
}
