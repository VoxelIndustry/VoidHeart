package net.voxelindustry.voidheart.client.render.invasion;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.OvercastReach;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * A gathering breach's overcast as this client sees it: a bruised sky settling over its region, the clouds purple-maroon, the sky a third darker with
 * a red cast, the fog a little closer and warmer, and no rain. It closes in over a minute coming under it and clears in half one, thinning toward its
 * edge rather than stopping at it ({@link OvercastReach}). It draws nothing of its own: the sky's and clouds' colours are layered over vanilla's
 * ({@code MixinClientLevelOvercast}) and the fog set after every other rule but Clarity.
 */
public final class OvercastClient
{
    // The sky: how much darker it gets, the red it is cast toward and how far
    private static final float SKY_DARKEN   = 0.32F;
    private static final int   SKY_CAST     = 0x5A1E2A;
    private static final float SKY_CAST_SHARE = 0.4F;
    // The clouds: the bruise they turn to, how far, and how much more solid they get
    private static final int   CLOUD_TINT   = 0x4A2440;
    private static final float CLOUD_SHARE  = 0.85F;
    private static final float CLOUD_ALPHA  = 0.15F;
    // The fog: the flesh-red it warms toward, how far, and how much nearer its end draws
    private static final int   FOG_TINT     = 0x5C2228;
    private static final float FOG_SHARE    = 0.5F;
    private static final float FOG_CLOSER   = 0.2F;

    private static float thick;
    private static float lastThick;

    private OvercastClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> tick(minecraft));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> thick = lastThick = 0);
    }

    private static void tick(Minecraft minecraft)
    {
        lastThick = thick;
        var level = minecraft.level;
        var player = minecraft.player;
        if (level == null || player == null || level.dimension() != Level.OVERWORLD)
        {
            thick = lastThick = 0;
            return;
        }
        thick = OvercastReach.approach(thick, target(player.getX(), player.getZ()));
    }

    /**
     * How thick the overcast should hang at a spot: the thickest of every gathering breach's.
     */
    static float target(double x, double z)
    {
        float target = 0;
        for (var sky : BreachSkiesClient.skies())
        {
            if (!sky.stage().atLeast(HarvestStage.GATHERING))
                continue;
            double dx = x - sky.x() - 0.5, dz = z - sky.z() - 0.5;
            target = Math.max(target, OvercastReach.at(Math.sqrt(dx * dx + dz * dz)));
        }
        return target;
    }

    /**
     * How thick it hangs now, between ticks.
     */
    public static float thickness(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastThick, thick);
    }

    private static float now()
    {
        return thickness(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    private static boolean overworld(ClientLevel level)
    {
        return level.dimension() == Level.OVERWORLD;
    }

    public static Vector3fc sky(ClientLevel level, Vector3fc color)
    {
        float t = overworld(level) ? now() : 0;
        if (t <= 0)
            return color;
        var dark = new Vector3f(color).mul(1 - SKY_DARKEN * t);
        var cast = new Vector3f(ARGB.red(SKY_CAST) / 255F, ARGB.green(SKY_CAST) / 255F, ARGB.blue(SKY_CAST) / 255F);
        return ARGB.srgbLerp(SKY_CAST_SHARE * t, dark, cast);
    }

    public static Vector4fc clouds(ClientLevel level, Vector4fc color)
    {
        float t = overworld(level) ? now() : 0;
        if (t <= 0)
            return color;
        float share = CLOUD_SHARE * t;
        return new Vector4f(
                Mth.lerp(share, color.x(), ARGB.red(CLOUD_TINT) / 255F),
                Mth.lerp(share, color.y(), ARGB.green(CLOUD_TINT) / 255F),
                Mth.lerp(share, color.z(), ARGB.blue(CLOUD_TINT) / 255F),
                Math.min(1, color.w() + CLOUD_ALPHA * t));
    }

    public static Vector3fc fogColor(Vector3fc color, ClientLevel level, float partialTicks)
    {
        float t = overworld(level) ? thickness(partialTicks) : 0;
        if (t <= 0)
            return color;
        var tint = new Vector3f(ARGB.red(FOG_TINT) / 255F, ARGB.green(FOG_TINT) / 255F, ARGB.blue(FOG_TINT) / 255F);
        return ARGB.srgbLerp(FOG_SHARE * t, color, tint);
    }

    public static void fog(FogData fog, ClientLevel level, float partialTicks)
    {
        float t = overworld(level) ? thickness(partialTicks) : 0;
        if (t <= 0)
            return;
        // The render distance's own fog is only set after this, so it is read from the options
        float renderDistance = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16F;
        fog.environmentalEnd = Math.min(fog.environmentalEnd, renderDistance * (1 - FOG_CLOSER * t));
        fog.environmentalStart = Math.min(fog.environmentalStart, fog.environmentalEnd * 0.4F);
    }
}
