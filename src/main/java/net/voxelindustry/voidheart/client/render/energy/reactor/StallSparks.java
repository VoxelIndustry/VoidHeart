package net.voxelindustry.voidheart.client.render.energy.reactor;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorBalance;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorPulsePayload;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sparks spitting off a player whose gear a reactor's pulse stalled: a burst of a few short bright streaks from the chest or waist every so often,
 * falling and dying within a few ticks, the bursts rarer as the stall wears off, each with a quiet crackle.
 * <p>
 * Render type: additive {@code GLOW}, no depth writes, like the arcs. Each spark is a streak from where it was a tick ago to where it is, so it reads
 * as a fleck of hot metal rather than a dust mote. Per frame: under {@value #MAX_SPARKS} streaks per player, each four small quads.
 */
public final class StallSparks
{
    private static final int   MIN_GAP      = 6;
    private static final int   MAX_GAP      = 12;
    /** How much longer the gaps grow by the stall's end. */
    private static final float GAP_GROWTH   = 2.5F;
    private static final int   MIN_BURST    = 2;
    private static final int   MAX_BURST    = 4;
    private static final int   MIN_LIFE     = 4;
    private static final int   MAX_LIFE     = 8;
    private static final int   MAX_SPARKS   = 20;
    private static final float SPEED        = 0.16F;
    private static final float RISE         = 0.08F;
    private static final float GRAVITY      = 0.04F;
    private static final float TAIL         = 1.6F;
    private static final float CHEST_HEIGHT = 0.65F;
    private static final float WAIST_HEIGHT = 0.45F;
    private static final float BODY_RADIUS  = 0.28F;
    private static final float CRACKLE_VOLUME = 0.3F;
    /** About a block pixel wide, so a spark reads as a fleck of hot metal. */
    private static final float HALO_WIDTH   = 0.09F;
    private static final float CORE_WIDTH   = 0.03F;

    private record Spark(Vector3f origin, Vector3f velocity, long born, int life)
    {
        Vector3f at(float age)
        {
            return new Vector3f(origin).add(velocity.x * age, velocity.y * age - 0.5F * GRAVITY * age * age, velocity.z * age);
        }
    }

    private static final class Stalled
    {
        final long start;
        final long end;
        long nextBurst;
        final List<Spark> sparks = new ArrayList<>();

        Stalled(long start)
        {
            this.start = start;
            this.end = start + ReactorBalance.PULSE_STALL_TICKS;
            this.nextBurst = start;
        }
    }

    private static final Map<UUID, Stalled> STALLED = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static @Nullable ClientLevel shownIn;

    private StallSparks()
    {
    }

    /** The sparks flying off a player now, for the game tests. */
    public static int flying(UUID player)
    {
        var stalled = STALLED.get(player);
        return stalled == null ? 0 : stalled.sparks.size();
    }

    static void receive(ReactorPulsePayload payload, long now)
    {
        var level = Minecraft.getInstance().level;
        if (shownIn != level)
        {
            STALLED.clear();
            shownIn = level;
        }
        for (var id : payload.stalled())
            STALLED.put(id, new Stalled(now));
    }

    public static void tick(Minecraft minecraft)
    {
        if (STALLED.isEmpty())
            return;
        var level = minecraft.level;
        if (level == null || level != shownIn || minecraft.isPaused())
        {
            if (level != shownIn)
                STALLED.clear();
            return;
        }
        long now = level.getGameTime();
        var iterator = STALLED.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            var stalled = entry.getValue();
            stalled.sparks.removeIf(spark -> now - spark.born() >= spark.life());
            if (now >= stalled.end)
            {
                if (stalled.sparks.isEmpty())
                    iterator.remove();
                continue;
            }
            var player = level.getPlayerByUUID(entry.getKey());
            if (player == null || now < stalled.nextBurst)
                continue;
            burst(level, player, stalled, now);
            var worn = (now - stalled.start) / (float) ReactorBalance.PULSE_STALL_TICKS;
            stalled.nextBurst = now + Math.round((MIN_GAP + RANDOM.nextInt(MAX_GAP - MIN_GAP + 1)) * (1 + GAP_GROWTH * worn));
        }
    }

    private static void burst(ClientLevel level, Player player, Stalled stalled, long now)
    {
        var height = player.getBbHeight() * (RANDOM.nextBoolean() ? CHEST_HEIGHT : WAIST_HEIGHT);
        var yaw = RANDOM.nextFloat() * Mth.TWO_PI;
        var count = MIN_BURST + RANDOM.nextInt(MAX_BURST - MIN_BURST + 1);
        for (int i = 0; i < count && stalled.sparks.size() < MAX_SPARKS; i++)
        {
            var angle = yaw + (RANDOM.nextFloat() - 0.5F) * 1.4F;
            var outward = new Vector3f(Mth.cos(angle), 0, Mth.sin(angle));
            var origin = new Vector3f((float) player.getX(), (float) player.getY() + height, (float) player.getZ()).add(new Vector3f(outward).mul(BODY_RADIUS));
            var speed = SPEED * (0.6F + RANDOM.nextFloat() * 0.8F);
            var velocity = new Vector3f(outward).mul(speed).add(0, RISE * RANDOM.nextFloat(), 0);
            stalled.sparks.add(new Spark(origin, velocity, now, MIN_LIFE + RANDOM.nextInt(MAX_LIFE - MIN_LIFE + 1)));
        }
        level.playLocalSound(player.getX(), player.getY() + height, player.getZ(), VoidHeartSounds.VOID_STALL_CRACKLE, SoundSource.PLAYERS,
                CRACKLE_VOLUME, 0.9F + RANDOM.nextFloat() * 0.3F, false);
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        if (STALLED.isEmpty())
            return;
        var levelState = context.levelState();
        long now = levelState.gameTime;
        float partial = levelState.worldPartialTicks;
        var camera = levelState.cameraRenderState.pos;
        var drawn = new ArrayList<Spark>();
        for (var stalled : STALLED.values())
            drawn.addAll(stalled.sparks);
        if (drawn.isEmpty())
            return;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var spark : drawn)
            {
                var age = now - spark.born() + partial;
                if (age < 0 || age >= spark.life())
                    continue;
                var head = relative(spark.at(age), camera);
                var tail = relative(spark.at(Math.max(0, age - TAIL)), camera);
                var fade = 1 - 0.6F * age / spark.life();
                var normal = new Vector3f(head).sub(tail).cross(0, 1, 0);
                PulseArcsRender.segment(pose, buffer, tail, head, normal.lengthSquared() < 1e-6F ? new Vector3f(1, 0, 0) : normal.normalize(), fade, HALO_WIDTH, CORE_WIDTH);
            }
        });
    }

    private static Vector3f relative(Vector3f point, Vec3 camera)
    {
        return new Vector3f((float) (point.x - camera.x), (float) (point.y - camera.y), (float) (point.z - camera.z));
    }
}
