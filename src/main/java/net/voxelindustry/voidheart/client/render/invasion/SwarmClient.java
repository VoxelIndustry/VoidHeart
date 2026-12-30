package net.voxelindustry.voidheart.client.render.invasion;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.Swarm;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * The swarm as each client sees it: clouds of flesh gnats over the infested ground round the camera, one at most to a stretch of it, the nearest few
 * alive, and the clouds near anyone the server says the swarm bites pouring onto them.
 */
public final class SwarmClient
{
    // Stretches of ground a cloud may hang over, how far round the camera they are looked for, how many clouds are alive at once, and the share of
    // stretches that hold one
    private static final int    CELL          = 16;
    private static final int    SCAN_RADIUS   = 56;
    private static final int    MAX_CLOUDS    = 4;
    private static final float  CLOUD_CHANCE  = 0.7F;
    private static final int    RESCAN_TICKS  = 20;
    // A cloud: how many gnats, how high over the flesh, how wide, and how many gnats rise out of the flesh into it a tick
    private static final int    GNATS_MIN     = 450;
    private static final int    GNATS_MAX     = 600;
    private static final double HEIGHT_MIN    = 4;
    private static final double HEIGHT_MAX    = 8;
    private static final double RADIUS_MIN    = 1.6;
    private static final double RADIUS_MAX    = 2.6;
    private static final int    BIRTHS        = 14;
    // How near a bitten entity a cloud must hang to fall on it, and how long after the last bite it keeps on
    private static final double ATTACK_RANGE  = 28;
    private static final int    BITE_HOLD     = 20;

    private static final Long2ObjectOpenHashMap<SwarmCloud> CLOUDS = new Long2ObjectOpenHashMap<>();
    private static final ArrayList<SwarmCloud>              GOING  = new ArrayList<>();
    private static final Int2LongOpenHashMap                BITTEN = new Int2LongOpenHashMap();
    private static @Nullable SpriteSet  sprites;
    private static @Nullable ClientLevel seen;
    private static int                  nextId;

    private SwarmClient()
    {
    }

    public static void register()
    {
        ParticleProviderRegistry.getInstance().register(InvasionContent.SWARM_GNAT, spriteSet ->
        {
            sprites = spriteSet;
            // Gnats are only ever made here, each for its cloud; one asked for by anything else makes nothing
            return (options, level, x, y, z, xAux, yAux, zAux, random) -> null;
        });
        ClientPlayNetworking.registerGlobalReceiver(Swarm.Bite.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level != null)
                BITTEN.put(payload.entity(), level.getGameTime() + BITE_HOLD);
        });
        ClientTickEvents.END_CLIENT_TICK.register(SwarmClient::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level != seen)
        {
            CLOUDS.clear();
            GOING.clear();
            BITTEN.clear();
            seen = level;
        }
        if (level == null || minecraft.isPaused() || sprites == null)
            return;

        var camera = minecraft.gameRenderer.mainCamera().position();
        if (level.getGameTime() % RESCAN_TICKS == 0)
            rescan(level, camera.x, camera.z);

        long now = level.getGameTime();
        BITTEN.int2LongEntrySet().removeIf(entry -> entry.getLongValue() < now);
        for (var cloud : CLOUDS.values())
        {
            cloud.tick(level);
            cloud.prey = prey(level, cloud);
            for (int i = 0; i < BIRTHS && cloud.born < cloud.gnats; i++)
                hatch(minecraft, level, cloud);
        }
        GOING.removeIf(cloud ->
        {
            cloud.tick(level);
            cloud.prey = null;
            return cloud.alive <= 0;
        });
    }

    /**
     * Keeps a cloud over each of the nearest stretches of infested ground that hold one, and sends the rest off.
     */
    private static void rescan(ClientLevel level, double cameraX, double cameraZ)
    {
        var wanted = new ArrayList<long[]>();
        int fromX = Math.floorDiv((int) Math.floor(cameraX) - SCAN_RADIUS, CELL), toX = Math.floorDiv((int) Math.floor(cameraX) + SCAN_RADIUS, CELL);
        int fromZ = Math.floorDiv((int) Math.floor(cameraZ) - SCAN_RADIUS, CELL), toZ = Math.floorDiv((int) Math.floor(cameraZ) + SCAN_RADIUS, CELL);
        for (int cx = fromX; cx <= toX; cx++)
            for (int cz = fromZ; cz <= toZ; cz++)
            {
                long seed = mix(cx * 341873128712L + cz * 132897987541L);
                if ((seed & 0xFFFF) / 65536F >= CLOUD_CHANCE)
                    continue;
                // Anchored off the middle of its stretch, so clouds keep no grid
                int x = cx * CELL + 2 + (int) (seed >>> 16 & 0xF) % (CELL - 4);
                int z = cz * CELL + 2 + (int) (seed >>> 24 & 0xF) % (CELL - 4);
                double distance = (x - cameraX) * (x - cameraX) + (z - cameraZ) * (z - cameraZ);
                if (distance > SCAN_RADIUS * SCAN_RADIUS || !Swarm.hosted(BreachSkiesClient.hosts(), x, z) || !level.hasChunkAt(new BlockPos(x, 0, z)))
                    continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int ground = Swarm.infestedGround(level, new BlockPos(x, top, z));
                if (ground == Integer.MIN_VALUE)
                    continue;
                wanted.add(new long[] { cell(cx, cz), x, z, ground, seed, (long) distance });
            }
        wanted.sort(Comparator.comparingLong(entry -> entry[5]));
        var keep = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (int i = 0; i < Math.min(MAX_CLOUDS, wanted.size()); i++)
        {
            var entry = wanted.get(i);
            keep.add(entry[0]);
            if (CLOUDS.containsKey(entry[0]))
                continue;
            long seed = entry[4];
            double share = (seed >>> 32 & 0xFFFF) / 65536D, other = (seed >>> 48 & 0xFFFF) / 65536D;
            CLOUDS.put(entry[0], new SwarmCloud(nextId++, entry[0], entry[1] + 0.5, entry[2] + 0.5, entry[3] + 1,
                    HEIGHT_MIN + (HEIGHT_MAX - HEIGHT_MIN) * share, RADIUS_MIN + (RADIUS_MAX - RADIUS_MIN) * other,
                    GNATS_MIN + (int) ((GNATS_MAX - GNATS_MIN) * (share + other) * 0.5), share * Math.PI * 2 + other));
        }
        CLOUDS.long2ObjectEntrySet().removeIf(entry ->
        {
            if (keep.contains(entry.getLongKey()))
                return false;
            entry.getValue().dispersing = true;
            GOING.add(entry.getValue());
            return true;
        });
    }

    private static void hatch(Minecraft minecraft, ClientLevel level, SwarmCloud cloud)
    {
        var random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2, out = Math.sqrt(random.nextDouble()) * cloud.radius * 1.5;
        var gnat = new SwarmGnatParticle(level, cloud.anchorX + Math.cos(angle) * out, cloud.ground + 0.2, cloud.anchorZ + Math.sin(angle) * out, cloud,
                sprites);
        // It counts itself alive on its first tick, as the engine may refuse it when full
        minecraft.particleEngine.add(gnat);
        cloud.born++;
    }

    /**
     * The nearest bitten entity close enough for a cloud to fall on.
     */
    private static @Nullable Entity prey(ClientLevel level, SwarmCloud cloud)
    {
        Entity best = null;
        double nearest = ATTACK_RANGE * ATTACK_RANGE;
        double x = cloud.centerX(cloud.age), y = cloud.centerY(cloud.age), z = cloud.centerZ(cloud.age);
        for (int id : BITTEN.keySet())
        {
            var entity = level.getEntity(id);
            if (entity == null)
                continue;
            double distance = entity.distanceToSqr(x, y, z);
            if (distance < nearest)
            {
                nearest = distance;
                best = entity;
            }
        }
        return best;
    }

    /**
     * How many gnats are alive, for tests.
     */
    public static int gnats()
    {
        int count = 0;
        for (var cloud : CLOUDS.values())
            count += cloud.alive;
        for (var cloud : GOING)
            count += cloud.alive;
        return count;
    }

    /**
     * How many clouds hang round the camera, for tests.
     */
    public static int clouds()
    {
        return CLOUDS.size();
    }

    /**
     * Whether any cloud is falling on someone, for tests.
     */
    public static boolean hunting()
    {
        for (var cloud : CLOUDS.values())
            if (cloud.prey != null)
                return true;
        return false;
    }

    private static long cell(int cx, int cz)
    {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    private static long mix(long value)
    {
        value = (value ^ value >>> 33) * 0xff51afd7ed558ccdL;
        value = (value ^ value >>> 33) * 0xc4ceb9fe1a85ec53L;
        return value ^ value >>> 33;
    }
}
