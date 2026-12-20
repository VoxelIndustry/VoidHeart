package net.voxelindustry.voidheart.common.content.shores;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.mark.CenserSmokes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Throne sight on the server. While a dominion's pilgrim stands, its light sweeps by {@link ThroneSight} from the citadel's spire, and whoever it
 * catches out under the sky with nothing between them and the eye and no sea-fret thick round them nor censer smoke, or anyone in the air at any time, is seen: the light halts on the first of a pass, a
 * flare marks them for every client, the dominion's horn sounds to everyone in it, and where they stood is kept for the dominion's muster to answer.
 */
public final class ThroneWatch
{
    /** How long the horn stays silent after it sounds, however many are seen meanwhile. */
    public static final int  ALARM_EVERY  = 10 * 20;
    /** How often someone in the air is seen again while they stay up. */
    public static final int  AIR_EVERY    = 5 * 20;
    /** How far from a listener the horn is played, toward the citadel, so it is heard from anywhere in the dominion. */
    private static final int HORN_NEAR    = 16;
    private static final float HORN_VOLUME = 64;

    /** Where someone was last seen in a dominion, and when, for its muster to send a wave to. */
    public record Sighting(BlockPos at, long time)
    {
    }

    private static final Sighting[]        SIGHTINGS  = new Sighting[VoidShores.DOMINIONS];
    private static final long[]            LAST_ALARM = new long[VoidShores.DOMINIONS];
    private static final long[]            HALT_PASS  = new long[VoidShores.DOMINIONS];
    // Per dominion, the pass each player was last caught in, and when someone in the air was last seen
    private static final List<Map<UUID, Long>> CAUGHT_IN = perDominion();
    private static final List<Map<UUID, Long>> AIR_SEEN  = perDominion();

    static
    {
        java.util.Arrays.fill(LAST_ALARM, Long.MIN_VALUE / 2);
        java.util.Arrays.fill(HALT_PASS, Long.MIN_VALUE);
    }

    private ThroneWatch()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Seen.TYPE, Seen.STREAM_CODEC);
        // A world closed and another opened in the same game must not inherit its sightings, which its musters would answer
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            reset();
            java.util.Arrays.fill(SIGHTINGS, null);
        });
    }

    private static List<Map<UUID, Long>> perDominion()
    {
        return IntStream.range(0, VoidShores.DOMINIONS).<Map<UUID, Long>>mapToObj(dominion -> new HashMap<>()).toList();
    }

    public static void reset()
    {
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            reset(dominion);
    }

    /** Forgets who a dominion's throne caught in which pass, for review after its sight is moved. */
    public static void reset(int dominion)
    {
        CAUGHT_IN.get(dominion).clear();
        AIR_SEEN.get(dominion).clear();
        LAST_ALARM[dominion] = Long.MIN_VALUE / 2;
        HALT_PASS[dominion] = Long.MIN_VALUE;
    }

    /** Whether a dominion's pilgrim stands, so its throne keeps watch: until it falls, and again once it re-forms. */
    public static boolean stands(MinecraftServer server, int dominion)
    {
        return PilgrimState.get(server).stands(dominion);
    }

    /** Where someone was last seen in a dominion, or null if no one has been. */
    public static @Nullable Sighting lastSighting(int dominion)
    {
        return SIGHTINGS[dominion];
    }

    public static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null || level.players().isEmpty())
            return;
        var clocks = ShoresClocks.get(server);
        var times = clocks.times(server);
        long now = level.getGameTime();
        for (var player : level.players())
        {
            if (player.isSpectator() || player.isCreative())
                continue;
            int dominion = ShoresTerrain.dominionNear(player.getBlockX());
            var eye = times.eye(dominion);
            if (eye == null || !stands(server, dominion))
                continue;
            var eyeAt = Vec3.atCenterOf(eye);

            int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, player.getBlockX(), player.getBlockZ());
            boolean flying = player.getAbilities().flying || player.isFallFlying();
            if (ThroneSight.inTheAir(player.getY() - ground, flying))
            {
                long last = AIR_SEEN.get(dominion).getOrDefault(player.getUUID(), Long.MIN_VALUE / 2);
                if (now - last >= AIR_EVERY)
                {
                    AIR_SEEN.get(dominion).put(player.getUUID(), now);
                    seen(level, dominion, player, eyeAt, now, false);
                }
                continue;
            }

            // The sea-fret hides whoever stands deep in it from the light, though not from the throne's watch on the air
            if (ShoresClocks.fret(level).hides(player.getX(), player.getEyeY(), player.getZ()))
                continue;
            // So does a censer court's smoke, lying in the court up to its rim
            if (CenserSmokes.hides(player))
                continue;
            double at = times.sight(dominion, now);
            long pass = ThroneSight.pass(at);
            if (CAUGHT_IN.get(dominion).getOrDefault(player.getUUID(), Long.MIN_VALUE) == pass)
                continue;
            boolean openSky = VoidShores.outdoors(level, player.getX(), player.getEyeY(), player.getZ());
            if (!ThroneSight.catches(at, eyeAt.x, eyeAt.z, player.getX(), player.getZ(), openSky, player.isShiftKeyDown()) || covered(level, eyeAt, player))
                continue;
            CAUGHT_IN.get(dominion).put(player.getUUID(), pass);
            boolean halt = HALT_PASS[dominion] != pass;
            if (halt)
            {
                HALT_PASS[dominion] = pass;
                clocks.holdSight(server, dominion, now);
            }
            seen(level, dominion, player, eyeAt, now, halt);
        }
    }

    /**
     * Someone a dominion's own land told on, as the Tallyman's stelae do whoever lingers among them: kept for its muster, flared and the horn sounded
     * exactly as if its throne had seen them, while its pilgrim stands.
     */
    public static void reported(ServerLevel level, int dominion, ServerPlayer player)
    {
        var server = level.getServer();
        if (!stands(server, dominion))
            return;
        var eye = ShoresClocks.get(server).times(server).eye(dominion);
        seen(level, dominion, player, eye == null ? player.position() : Vec3.atCenterOf(eye), level.getGameTime(), false);
    }

    /**
     * A place a dominion's own land sounded from, as a Precentor's bell does when tolled or a flock of gulls rising: kept for its muster as if its throne had seen someone there, and
     * the horn sounded, while its pilgrim stands. Nobody is flared, since nobody was seen.
     */
    public static void heard(ServerLevel level, int dominion, BlockPos at)
    {
        var server = level.getServer();
        if (!stands(server, dominion))
            return;
        var eye = ShoresClocks.get(server).times(server).eye(dominion);
        long now = level.getGameTime();
        SIGHTINGS[dominion] = new Sighting(at.immutable(), now);
        alarm(level, dominion, eye == null ? Vec3.atCenterOf(at) : Vec3.atCenterOf(eye), now);
    }

    /** Whether anything stands between the eye and a player's eyes, the citadel's own walls included. */
    private static boolean covered(ServerLevel level, Vec3 eye, ServerPlayer player)
    {
        var hit = level.clip(new ClipContext(eye, player.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() != HitResult.Type.MISS;
    }

    private static void seen(ServerLevel level, int dominion, ServerPlayer player, Vec3 eye, long now, boolean halted)
    {
        SIGHTINGS[dominion] = new Sighting(player.blockPosition(), now);
        var payload = new Seen(dominion, player.getId(), halted);
        for (var watcher : level.players())
            ServerPlayNetworking.send(watcher, payload);
        alarm(level, dominion, eye, now);
    }

    /** Sounds a dominion's horn to everyone in it, from the throne's way, unless it sounded a moment ago. */
    private static void alarm(ServerLevel level, int dominion, Vec3 eye, long now)
    {
        if (now - LAST_ALARM[dominion] < ALARM_EVERY)
            return;
        LAST_ALARM[dominion] = now;
        for (var listener : level.players())
        {
            if (ShoresTerrain.dominionNear(listener.getBlockX()) != dominion)
                continue;
            var toward = eye.subtract(listener.position()).multiply(1, 0, 1);
            var from = toward.lengthSqr() < 1 ? listener.position() : listener.position().add(toward.normalize().scale(HORN_NEAR));
            listener.connection.send(new ClientboundSoundPacket(SoundEvents.RAID_HORN, SoundSource.NEUTRAL, from.x, listener.getY(), from.z, HORN_VOLUME, 1,
                    listener.getRandom().nextLong()));
        }
    }

    /** Someone the throne has seen, for every client to flare the light on; halted when the light stopped on them. */
    public record Seen(int dominion, int entity, boolean halted) implements CustomPacketPayload
    {
        public static final Type<Seen> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "throne_seen"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Seen> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Seen::dominion,
                ByteBufCodecs.VAR_INT, Seen::entity,
                ByteBufCodecs.BOOL, Seen::halted,
                Seen::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }
}
