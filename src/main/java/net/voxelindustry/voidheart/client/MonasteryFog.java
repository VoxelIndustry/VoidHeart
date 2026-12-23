package net.voxelindustry.voidheart.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.monastery.CloudDrift;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBiomeSource;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

/**
 * Lets the Windward Monastery's cloud thicken and thin by {@link CloudDrift} around the biome's own fog. Its hold eases in on entering and out on
 * leaving, so crossing into the cube doesn't snap the fog. Leaving the dungeons altogether drops it at once, so no other world's fog drifts.
 */
public final class MonasteryFog
{
    public static final int EASE_TICKS = 40;

    private static float weight;
    private static float weightO;

    private MonasteryFog()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        if (minecraft.level == null || minecraft.gameRenderer == null || minecraft.level.dimension() != VoidDungeons.WORLD_KEY)
        {
            weight = weightO = 0;
            return;
        }
        weightO = weight;
        boolean inside = minecraft.level.getBiome(minecraft.gameRenderer.mainCamera().blockPosition()).is(DungeonBiomeSource.MONASTERY);
        float target = inside ? 1 : 0;
        weight = target > weight ? Math.min(target, weight + 1F / EASE_TICKS) : Math.max(target, weight - 1F / EASE_TICKS);
    }

    /**
     * Run before Clarity, which then pushes back whatever fog the drift left.
     */
    public static void apply(FogData fog, Camera camera, ClientLevel level, float partialTicks)
    {
        float hold = Mth.lerp(partialTicks, weightO, weight);
        if (hold <= 0 || level.dimension() != VoidDungeons.WORLD_KEY)
            return;
        var at = camera.position();
        double density = CloudDrift.density(GameClock.exact(level.getGameTime(), partialTicks), at.x, at.z);
        fog.environmentalEnd *= Mth.lerp(hold, 1, CloudDrift.endScale(density));
        fog.environmentalStart *= Mth.lerp(hold, 1, CloudDrift.startScale(density));
    }

    /** The density the camera stands in now, for review. */
    public static double density(Camera camera, ClientLevel level)
    {
        var at = camera.position();
        return CloudDrift.density(level.getGameTime(), at.x, at.z);
    }
}
