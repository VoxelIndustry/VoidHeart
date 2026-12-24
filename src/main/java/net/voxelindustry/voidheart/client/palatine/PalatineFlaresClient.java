package net.voxelindustry.voidheart.client.palatine;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatineFlares;
import net.voxelindustry.voidheart.common.world.palatine.ShardDrift;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The flares running out from the confluences and fallen shards round this client's player, out to where the horizon still shows them, as the land's and
 * the horizon's shaders take them, and what the near shards hold in the air round them.
 */
public final class PalatineFlaresClient
{
    /** The most sources the shaders take at once. */
    public static final int MOST = 8;
    private static final PalatineSeeker<ShardDrift.Held> DRIFTS = new PalatineSeeker<>("fallen shards' fragments", 448, 96, ShardDrift::near);
    private static final PalatineSeeker<PalatineFlares.Source> SOURCES = new PalatineSeeker<>("flares", 3072, 512, PalatineFlares::near);

    /** A source as it flares now, from the camera. */
    public record Flare(float x, float y, float z, PalatineFlares.Fronts fronts)
    {
        double distance()
        {
            return Math.sqrt(x * x + y * y + z * z);
        }
    }

    private PalatineFlaresClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft ->
        {
            DRIFTS.tick(minecraft);
            SOURCES.tick(minecraft);
        });
    }

    public static List<ShardDrift.Held> drifts()
    {
        return DRIFTS.found();
    }

    public static List<PalatineFlares.Source> sources()
    {
        return SOURCES.found();
    }

    /** What flares now, the nearest first, {@link #MOST} at the most. */
    public static List<Flare> now(double cameraX, double cameraY, double cameraZ, float partialTick)
    {
        var level = Minecraft.getInstance().level;
        var sources = SOURCES.found();
        if (level == null || sources.isEmpty())
            return List.of();
        double seconds = PalatineBreath.seconds(level.getGameTime(), partialTick);
        var flares = new ArrayList<Flare>();
        for (var source : sources)
        {
            var fronts = source.fronts(seconds);
            if (fronts.any())
                flares.add(new Flare((float) (source.x() - cameraX), (float) (source.y() - cameraY), (float) (source.z() - cameraZ), fronts));
        }
        flares.sort(Comparator.comparingDouble(Flare::distance));
        return flares.size() > MOST ? flares.subList(0, MOST) : flares;
    }

    /** Whether any of the flares given lights anything within so far of the camera. */
    public static boolean within(List<Flare> flares, double reach)
    {
        return !flares.isEmpty() && flares.getFirst().distance() <= reach + PalatineFlares.REACH;
    }
}
