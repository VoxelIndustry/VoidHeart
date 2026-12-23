package net.voxelindustry.voidheart.client.palatine;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.PalatineLamps;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.LampWake;
import net.voxelindustry.voidheart.common.world.palatine.SocketWake;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Collection;

/**
 * A lampadarium's dark lamps kindling round this client's player while they carry a warp shard, on their client alone, as {@link SocketWakeClient} does
 * the sockets: which lamps hang in reach, found once a second, how bright each is, stepped every tick, and the note the nearest gives as it kindles.
 */
public final class LampWakeClient
{
    private static final int SCAN_TICKS = 20;
    /** Ticks between two notes, so a hall of lamps kindling rings as a scatter of them. */
    private static final int NOTE_TICKS = 3;
    private static final float NOTE_VOLUME = 1.6F;
    private static final float NOTE_PITCH_SPREAD = 0.25F;

    /** A lamp being watched: the middle block of its body, and its light now and a tick before. */
    public static final class Lamp
    {
        public final BlockPos middle;
        public double light;
        public double before;

        private Lamp(BlockPos middle)
        {
            this.middle = middle;
        }

        public float light(float partialTick)
        {
            return (float) Mth.lerp(partialTick, before, light);
        }
    }

    private static final Long2ObjectOpenHashMap<Lamp> LAMPS = new Long2ObjectOpenHashMap<>();
    private static int bearingTicks;
    private static int sinceScan;
    private static int sinceNote;

    private LampWakeClient()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(LampWakeClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(LampWakeClient::clear));
    }

    public static Collection<Lamp> lamps()
    {
        return LAMPS.values();
    }

    /** How many lamps have kindled, for tests. */
    public static int kindled()
    {
        return (int) LAMPS.values().stream().filter(lamp -> lamp.light >= SocketWake.KINDLED).count();
    }

    private static void clear()
    {
        LAMPS.clear();
        bearingTicks = 0;
        sinceScan = 0;
    }

    private static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || level.dimension() != VoidPalatine.WORLD_KEY)
        {
            if (!LAMPS.isEmpty() || bearingTicks > 0)
                clear();
            return;
        }
        boolean bearer = !player.isSpectator() && player.getInventory().contains(stack -> stack.is(VoidHeartItems.WARP_SHARD));
        bearingTicks = bearer ? bearingTicks + 1 : 0;
        if (!bearer && LAMPS.isEmpty())
            return;

        var eyes = player.getEyePosition();
        sinceScan++;
        // Looked for at once as the shard is first borne, so the ripple starts from the lamps already round them
        if (bearingTicks == 1 || sinceScan >= SCAN_TICKS)
        {
            sinceScan = 0;
            LAMPS.values().removeIf(lamp -> !PalatineLamps.hangs(level, lamp.middle));
            if (bearer)
                PalatineLamps.near(level, eyes, LampWake.REACH, middle -> LAMPS.computeIfAbsent(middle.asLong(), key -> new Lamp(middle)));
        }

        double seconds = bearingTicks / 20.0;
        Lamp rung = null;
        double nearest = Double.MAX_VALUE;
        for (var iterator = LAMPS.values().iterator(); iterator.hasNext(); )
        {
            var lamp = iterator.next();
            double distance = Math.sqrt(eyes.distanceToSqr(Vec3.atCenterOf(lamp.middle)));
            double toward = bearer && LampWake.reached(seconds, distance) && !net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields.holds(level, Vec3.atCenterOf(lamp.middle)) ? LampWake.brightness(distance) : 0;
            lamp.before = lamp.light;
            lamp.light = SocketWake.step(lamp.light, toward, 1 / 20.0);
            if (SocketWake.kindled(lamp.before, lamp.light) && distance < nearest)
            {
                rung = lamp;
                nearest = distance;
            }
            // One in reach the ripple hasn't come to yet is kept, so it kindles the tick the ripple reaches it
            if (lamp.light <= 0 && lamp.before <= 0 && toward <= 0 && (!bearer || distance > LampWake.REACH))
                iterator.remove();
        }
        sinceNote++;
        if (rung != null && sinceNote >= NOTE_TICKS)
        {
            sinceNote = 0;
            var pos = Vec3.atCenterOf(rung.middle);
            float pitch = 1 + (level.getRandom().nextFloat() * 2 - 1) * NOTE_PITCH_SPREAD;
            level.playLocalSound(pos.x, pos.y, pos.z, VoidHeartSounds.PALATINE_LAMP_KINDLE, SoundSource.AMBIENT, NOTE_VOLUME, pitch, false);
        }
    }
}
