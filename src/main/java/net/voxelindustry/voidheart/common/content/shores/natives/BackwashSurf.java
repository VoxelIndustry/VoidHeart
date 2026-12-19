package net.voxelindustry.voidheart.common.content.shores.natives;

import net.voxelindustry.voidheart.common.content.armor.TideStride;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Raises Backwashes out of the high tide near those at its edge, by {@link BackwashRise}: every so often for each, never more than a couple near anyone,
 * only where the tide lies over open sand.
 */
public final class BackwashSurf
{
    /** How often it looks, how long between two rising for one player, how many may be near anyone, and how near counts. */
    private static final int    CHECK_EVERY = 40;
    public static final int     RISE_GAP    = 10 * 20;
    public static final int     MOST_NEAR   = 2;
    private static final double NEAR        = 24;
    /** Where one stands from, just under the tide's sheet so its base never shows. */
    public static final double  STAND       = ShoresTide.SURFACE - 0.5;

    private static final Map<UUID, Long> LAST_RISE = new HashMap<>();

    private BackwashSurf()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(BackwashSurf::tickServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LAST_RISE.clear());
    }

    private static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
            return;
        long now = level.getGameTime();
        if (now % CHECK_EVERY != 0)
            return;
        double time = now + ShoresClocks.get(server).tideShift();
        if (ShoresTide.reach(time) < BackwashRise.TIDE_IN)
            return;
        for (var player : level.players())
        {
            if (player.isCreative() || player.isSpectator() || !player.isAlive() || !BackwashRise.reaches(time, -player.getZ()) || TideStride.wading(player))
                continue;
            if (now - LAST_RISE.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) < RISE_GAP)
                continue;
            if (level.getEntitiesOfClass(Backwash.class, new AABB(player.blockPosition()).inflate(NEAR)).size() >= MOST_NEAR)
                continue;
            double[] spot = BackwashRise.spot(time, player.getX(), -player.getZ(), new java.util.Random(level.getRandom().nextLong()));
            if (spot == null)
                continue;
            int x = (int) Math.floor(spot[0]), z = (int) Math.floor(-spot[1]);
            // Over open sand under the tide, never out of a wreck or over the void; it stands from just under the sheet, however deep the sand
            int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (ground > ShoresTide.SURFACE - 1 || ground < ShoresTide.FLOOR)
                continue;
            var backwash = VoidHeartEntities.BACKWASH.create(level, EntitySpawnReason.EVENT);
            if (backwash == null)
                continue;
            backwash.snapTo(x + 0.5, STAND, z + 0.5, level.getRandom().nextFloat() * 360, 0);
            level.addFreshEntity(backwash);
            level.playSound(null, x + 0.5, ShoresTide.SURFACE, z + 0.5, VoidHeartSounds.BACKWASH_RISE, net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
            LAST_RISE.put(player.getUUID(), now);
        }
    }

    /** Raises one at a place now, for review. */
    public static Backwash raise(net.minecraft.server.level.ServerLevel level, BlockPos at)
    {
        var backwash = VoidHeartEntities.BACKWASH.create(level, EntitySpawnReason.COMMAND);
        backwash.snapTo(at.getX() + 0.5, STAND, at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(backwash);
        return backwash;
    }
}
