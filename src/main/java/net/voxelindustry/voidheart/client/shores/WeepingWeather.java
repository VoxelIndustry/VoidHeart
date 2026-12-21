package net.voxelindustry.voidheart.client.shores;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.shores.ShoresEnvironment;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Arrays;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Weeping as the client sees it. Vanilla's rain is drawn wherever {@link #rainsAt} says, so it falls over the weeping dominion only, black with a red
 * cast; the level's rain level is set from how near the player stands to a weeping dominion, which darkens the sky, and the fog closes in and reddens
 * with it.
 */
public final class WeepingWeather
{
    public static final Identifier RAIN = Identifier.fromNamespaceAndPath(MODID, "textures/environment/weeping_rain.png");

    /** How far outside a weeping dominion its rain still darkens the air, fading to nothing there. */
    private static final double FADE_REACH  = 32;
    /** Where the fog starts and ends once the rain has set in, closing from the dominion's own. */
    private static final float  FOG_START   = 4;
    private static final float  FOG_END     = 56;
    /** The dark red the fog turns toward, and how far. */
    private static final int    FOG_TINT    = 0x150A0C;
    private static final float  TINT_SHARE  = 0.6F;
    /** The splash's colour, multiplied over vanilla's pale one. */
    public static final float   SPLASH_RED   = 0.26F;
    public static final float   SPLASH_GREEN = 0.05F;
    public static final float   SPLASH_BLUE  = 0.07F;

    // How hard the rain falls over each dominion this tick
    private static final float[] WEEPING = new float[VoidShores.DOMINIONS];

    private WeepingWeather()
    {
    }

    public static void register()
    {
        ParticleProviderRegistry.getInstance().register(ShoresEnvironment.WEEPING_SPLASH,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new WeepingSplashParticle(level, x, y, z, spriteSet.get(random)));
        ParticleProviderRegistry.getInstance().register(ShoresEnvironment.WEEPING_TEAR,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new WeepingTearParticle(level, x, y, z, spriteSet));
    }

    public static boolean onShores(ClientLevel level)
    {
        return level.dimension() == VoidShores.WORLD_KEY;
    }

    /** Reads the Weeping over every dominion and sets how hard it rains where the player stands. */
    static void tick(ClientLevel level, double x)
    {
        var times = ShoresClient.times();
        long now = level.getGameTime();
        float near = 0;
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            WEEPING[dominion] = times.weeping(dominion, now);
            int west = VoidShores.dominionWest(dominion);
            int east = west + VoidShores.DOMINION_WIDTH;
            // The end dominions run on over the islets past them
            if (dominion == 0)
                west = Integer.MIN_VALUE / 2;
            if (dominion == VoidShores.DOMINIONS - 1)
                east = Integer.MAX_VALUE / 2;
            double outside = Math.max(0, Math.max(west - x, x - east));
            near = Math.max(near, WEEPING[dominion] * (float) Mth.clamp(1 - outside / FADE_REACH, 0, 1));
        }
        level.setRainLevel(near);
    }

    static void forget()
    {
        Arrays.fill(WEEPING, 0);
    }

    public static boolean rainsAt(ClientLevel level, BlockPos pos)
    {
        return WEEPING[ShoresTerrain.dominionNear(pos.getX())] > 0
               && level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    public static ParticleOptions splash(ClientLevel level, ParticleOptions options)
    {
        return options == ParticleTypes.RAIN && onShores(level) ? ShoresEnvironment.WEEPING_SPLASH : options;
    }

    public static Identifier rainTexture(Identifier texture)
    {
        var level = Minecraft.getInstance().level;
        return level != null && onShores(level) ? RAIN : texture;
    }

    public static void fog(FogData fog, ClientLevel level, float partialTicks)
    {
        if (!onShores(level))
            return;
        float rain = level.getRainLevel(partialTicks);
        if (rain <= 0)
            return;
        fog.environmentalStart = Math.min(fog.environmentalStart, Mth.lerp(rain, fog.environmentalStart, FOG_START));
        fog.environmentalEnd = Math.min(fog.environmentalEnd, Mth.lerp(rain, fog.environmentalEnd, FOG_END));
    }

    public static Vector3fc tint(Vector3fc color, ClientLevel level, float partialTicks)
    {
        if (!onShores(level))
            return color;
        float rain = level.getRainLevel(partialTicks);
        if (rain <= 0)
            return color;
        var tint = new Vector3f(ARGB.red(FOG_TINT) / 255F, ARGB.green(FOG_TINT) / 255F, ARGB.blue(FOG_TINT) / 255F);
        return ARGB.srgbLerp(rain * TINT_SHARE, color, tint);
    }
}
