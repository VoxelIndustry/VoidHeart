package net.voxelindustry.voidheart.client.shores;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.content.shores.natives.GullFlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.GullFlight;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntBinaryOperator;

/**
 * The coast's gull flocks as this client knows them, as the server last told of each one's flight, and the sounds they make near the player: a resting
 * flock chattering now and then, a flying one crying.
 */
public final class ShoreGulls
{
    /** How near a resting flock is heard chattering, and how often on average, in ticks; and the same for a flying flock's cries. */
    static final double CHATTER_NEAR  = 24;
    static final int    CHATTER_EVERY = 140;
    static final double CRY_NEAR      = 64;
    static final int    CRY_EVERY     = 35;

    private static final Map<Long, GullFlight.Flight> FLIGHTS = new HashMap<>();

    private ShoreGulls()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(GullFlocks.Flocks.TYPE, (payload, context) ->
        {
            for (var entry : payload.entries())
                FLIGHTS.put(key(entry.dominion(), entry.index()), entry.flight());
        });
        ClientTickEvents.END_CLIENT_TICK.register(ShoreGulls::tick);
    }

    public static void forget()
    {
        FLIGHTS.clear();
    }

    /** Every flock this client has been told of. */
    public static Collection<GullFlight.Flight> flights()
    {
        return FLIGHTS.values();
    }

    /** One flock as this client knows it, or null. */
    public static GullFlight.Flight flight(int dominion, int index)
    {
        return FLIGHTS.get(key(dominion, index));
    }

    /** Where a bird's feet stand on a column of this client's world, or none where the column isn't loaded. */
    public static IntBinaryOperator ground(ClientLevel level)
    {
        return (x, z) -> level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))
                         ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : ShoresTerrain.NONE;
    }

    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        var player = minecraft.player;
        if (level == null || player == null || level.dimension() != VoidShores.WORLD_KEY || minecraft.isPaused())
            return;
        long now = level.getGameTime();
        var random = level.getRandom();
        for (var flight : FLIGHTS.values())
        {
            boolean resting = flight.resting(now);
            double reach = resting ? CHATTER_NEAR : CRY_NEAR;
            int every = resting ? CHATTER_EVERY : CRY_EVERY;
            var pose = GullFlight.at(flight, random.nextInt(flight.birds()), now, ground(level));
            double dx = pose.x() - player.getX(), dy = pose.y() - player.getY(), dz = pose.z() - player.getZ();
            if (dx * dx + dy * dy + dz * dz > reach * reach || random.nextInt(every) != 0)
                continue;
            level.playLocalSound(pose.x(), pose.y() + 0.2, pose.z(), resting ? VoidHeartSounds.GULLS_CHATTER : VoidHeartSounds.GULLS_CRY, SoundSource.AMBIENT,
                    1, 0.9F + random.nextFloat() * 0.25F, false);
        }
    }

    private static long key(int dominion, int index)
    {
        return (long) dominion << 32 | index & 0xFFFF_FFFFL;
    }
}
