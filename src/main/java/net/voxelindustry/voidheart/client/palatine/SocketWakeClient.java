package net.voxelindustry.voidheart.client.palatine;

import com.google.common.collect.Sets;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.PalatineSockets;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.SocketWake;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;

/**
 * The halls' sockets kindling round this client's player while they carry a warp shard, on their client alone: which sockets are in reach, found
 * a few times a second, how bright each is, stepped every tick, and the chime each gives as it kindles, the nearest first.
 */
public final class SocketWakeClient
{
    /** Ticks between two looks for the sockets in reach. */
    private static final int SCAN_TICKS = 10;
    /** The most chimes a tick, so a wall of sockets kindling at once rings as a ripple, not a crash. */
    private static final int CHIMES_PER_TICK = 1;
    /** How near a socket the player's own shard is set in must be to be watched and lit. */
    private static final double SET_REACH = 96;
    private static final float CHIME_VOLUME = 1.4F;
    private static final float CHIME_PITCH_SPREAD = 0.12F;

    /** A socket being watched: its faces open to the air, as a mask by direction, and its light now and a tick before. */
    public static final class Socket
    {
        public final BlockPos pos;
        public int open;
        public double light;
        public double before;

        private Socket(BlockPos pos)
        {
            this.pos = pos;
        }

        public float light(float partialTick)
        {
            return (float) Mth.lerp(partialTick, before, light);
        }
    }

    private static final Long2ObjectOpenHashMap<Socket> SOCKETS = new Long2ObjectOpenHashMap<>();
    private static int bearingTicks;
    private static int sinceScan;
    private static int chimes;

    private SocketWakeClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(SocketWakeClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(SocketWakeClient::clear));
    }

    public static Collection<Socket> sockets()
    {
        return SOCKETS.values();
    }

    /** How many sockets have kindled, for tests. */
    public static int kindled()
    {
        int count = 0;
        for (var socket : SOCKETS.values())
        {
            if (socket.light >= SocketWake.KINDLED)
                count++;
        }
        return count;
    }

    /** The brightest socket's light, for tests. */
    public static double brightest()
    {
        double most = 0;
        for (var socket : SOCKETS.values())
            most = Math.max(most, socket.light);
        return most;
    }

    /** How many chimes have rung, for tests. */
    public static int chimes()
    {
        return chimes;
    }

    private static void clear()
    {
        SOCKETS.clear();
        bearingTicks = 0;
        sinceScan = 0;
    }

    /** Watches a socket, or looks again at which of its faces are open. */
    private static void watch(Level level, BlockPos pos)
    {
        var socket = SOCKETS.computeIfAbsent(pos.asLong(), key -> new Socket(pos));
        socket.open = 0;
        for (var direction : Direction.values())
        {
            if (!level.getBlockState(pos.relative(direction)).canOcclude())
                socket.open |= 1 << direction.ordinal();
        }
    }

    private static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || level.dimension() != VoidPalatine.WORLD_KEY)
        {
            if (!SOCKETS.isEmpty() || bearingTicks > 0)
                clear();
            return;
        }
        boolean bearer = !player.isSpectator() && player.getInventory().contains(stack -> stack.is(VoidHeartItems.WARP_SHARD));
        bearingTicks = bearer ? bearingTicks + 1 : 0;
        var eyes = player.getEyePosition();
        // Those their own shards are set in, or something of theirs is laid in, stay lit whether they carry another or not
        var held = Sets.union(ReliquaryClient.sockets(), BalanceClient.sockets());
        for (var set : held)
        {
            if (!SOCKETS.containsKey(set.asLong()) && eyes.distanceToSqr(Vec3.atCenterOf(set)) <= SET_REACH * SET_REACH && level.getBlockState(set).is(PalatineContent.SOCKET))
                watch(level, set);
        }
        if (!bearer && SOCKETS.isEmpty())
            return;

        sinceScan++;
        // Looked for at once as the shard is first borne, so the ripple starts from the sockets already round them
        if (bearer && (bearingTicks == 1 || sinceScan >= SCAN_TICKS))
        {
            sinceScan = 0;
            var seen = new LongOpenHashSet();
            PalatineSockets.near(level, eyes, SocketWake.REACH, pos ->
            {
                seen.add(pos.asLong());
                watch(level, pos);
            });
            // A socket in reach no longer found has been taken out
            SOCKETS.values().removeIf(socket -> !seen.contains(socket.pos.asLong())
                    && eyes.distanceToSqr(Vec3.atCenterOf(socket.pos)) <= SocketWake.REACH * SocketWake.REACH);
        }

        double seconds = bearingTicks / 20.0;
        var rung = new ArrayList<Socket>();
        for (var iterator = SOCKETS.values().iterator(); iterator.hasNext(); )
        {
            var socket = iterator.next();
            if (!level.getBlockState(socket.pos).is(PalatineContent.SOCKET))
            {
                iterator.remove();
                continue;
            }
            double distance = Math.sqrt(eyes.distanceToSqr(Vec3.atCenterOf(socket.pos)));
            boolean set = held.contains(socket.pos) && distance <= SET_REACH;
            double toward = set ? 1 : bearer && SocketWake.reached(seconds, distance) && !net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields.holds(level, Vec3.atCenterOf(socket.pos)) ? SocketWake.brightness(distance) : 0;
            socket.before = socket.light;
            socket.light = SocketWake.step(socket.light, toward, 1 / 20.0);
            if (SocketWake.kindled(socket.before, socket.light))
                rung.add(socket);
            // One in reach the ripple hasn't come to yet is kept, so it kindles the tick the ripple reaches it rather than at the next look
            if (socket.light <= 0 && socket.before <= 0 && toward <= 0 && !set && (!bearer || distance > SocketWake.REACH))
                iterator.remove();
        }
        rung.sort(Comparator.comparingDouble(socket -> eyes.distanceToSqr(Vec3.atCenterOf(socket.pos))));
        for (int i = 0; i < Math.min(CHIMES_PER_TICK, rung.size()); i++)
        {
            var pos = Vec3.atCenterOf(rung.get(i).pos);
            float pitch = 1 + (level.getRandom().nextFloat() * 2 - 1) * CHIME_PITCH_SPREAD;
            level.playLocalSound(pos.x, pos.y, pos.z, VoidHeartSounds.PALATINE_SOCKET_KINDLE, SoundSource.AMBIENT, CHIME_VOLUME, pitch, false);
            chimes++;
        }
    }
}
