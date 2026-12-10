package net.voxelindustry.voidheart.client.curse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.curse.CurseTimings;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/**
 * The thing riding one bearer's back, as one client sees it: where it looks, and how far through its time it is.
 */
public final class StigmaPresence
{
    /** How far it looks for someone to watch. */
    public static final double WATCH_RANGE = 16;
    /** How high over the bearer's feet its head rests. */
    private static final double HEAD_HEIGHT = 1.55;
    // With no one to watch, it hangs its head and sways it slowly
    private static final float IDLE_PITCH = 20;
    private static final float IDLE_SWAY  = 25;
    private static final int   ASH_EVERY  = 1;

    private final int  entityId;
    private final long seed;
    private final int  duration;
    private int age;

    private float headYaw;
    private float headPitch;
    private float lastHeadYaw;
    private float lastHeadPitch;
    private @Nullable Entity watched;

    StigmaPresence(int entityId, long seed, int age)
    {
        this.entityId = entityId;
        this.seed = seed;
        this.age = age;
        duration = CurseTimings.STIGMA_TICKS;
    }

    void tick(Minecraft minecraft, AbstractClientPlayer bearer)
    {
        lastHeadYaw = headYaw;
        lastHeadPitch = headPitch;

        watched = nearest(bearer);
        float yaw;
        float pitch;
        if (watched != null)
        {
            var eyes = new Vec3(bearer.getX(), bearer.getY() + HEAD_HEIGHT, bearer.getZ());
            var toward = watched.getEyePosition().subtract(eyes);
            float worldYaw = (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
            yaw = StigmaTimeline.wrap(worldYaw - bearer.yBodyRot);
            pitch = (float) -Math.toDegrees(Math.atan2(toward.y, Math.hypot(toward.x, toward.z)));
        }
        else
        {
            // Only a little of the seed for the phase: a whole long as a float swallows the age and holds the sway still
            yaw = Mth.sin(age / 60F + (seed & 0x3FF) / 100F) * IDLE_SWAY;
            pitch = IDLE_PITCH;
        }
        yaw = Math.clamp(yaw, -StigmaTimeline.YAW_LIMIT, StigmaTimeline.YAW_LIMIT);
        pitch = Math.clamp(pitch, -StigmaTimeline.PITCH_LIMIT, StigmaTimeline.PITCH_LIMIT);
        headYaw = StigmaTimeline.turn(headYaw, yaw, StigmaTimeline.TURN_STEP);
        headPitch = StigmaTimeline.turn(headPitch, pitch, StigmaTimeline.TURN_STEP);

        if (StigmaTimeline.remaining(age, duration) < 1 && age % ASH_EVERY == 0)
            shed(minecraft, bearer);
        age++;
    }

    /**
     * Whom it watches: the nearest other player in range, or failing one, the nearest creature.
     */
    private @Nullable Entity nearest(AbstractClientPlayer bearer)
    {
        var area = bearer.getBoundingBox().inflate(WATCH_RANGE);
        var byDistance = Comparator.comparingDouble((Entity entity) -> entity.distanceToSqr(bearer));
        var candidates = bearer.level().getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity != bearer && entity.isAlive() && !entity.isSpectator() && !(entity instanceof ArmorStand)
                        && entity.distanceToSqr(bearer) <= WATCH_RANGE * WATCH_RANGE);
        var player = candidates.stream().filter(Player.class::isInstance).min(byDistance);
        if (player.isPresent())
            return player.get();
        return candidates.stream().min(byDistance).orElse(null);
    }

    /**
     * Ash falling from it as it comes apart, off the bearer's back.
     */
    private void shed(Minecraft minecraft, AbstractClientPlayer bearer)
    {
        var level = minecraft.level;
        if (level == null)
            return;
        double yaw = Math.toRadians(bearer.yBodyRot);
        double backX = Math.sin(yaw) * 0.3;
        double backZ = -Math.cos(yaw) * 0.3;
        var random = bearer.getRandom();
        double y = bearer.getY() + 1.0 - StigmaTimeline.slide(age, duration) * 0.4 + random.nextDouble() * 0.5;
        level.addParticle(ParticleTypes.WHITE_ASH, bearer.getX() + backX + (random.nextDouble() - 0.5) * 0.4, y,
                bearer.getZ() + backZ + (random.nextDouble() - 0.5) * 0.4, 0, -0.02, 0);
    }

    public int entityId()
    {
        return entityId;
    }

    public long seed()
    {
        return seed;
    }

    public int duration()
    {
        return duration;
    }

    public int age()
    {
        return age;
    }

    /**
     * For tests: skips ahead in its time.
     */
    public void skipTo(int age)
    {
        this.age = age;
    }

    public boolean isFinished()
    {
        return age >= duration;
    }

    public float time(float partialTicks)
    {
        return age - 1 + partialTicks;
    }

    public float headYaw(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastHeadYaw, headYaw);
    }

    public float headPitch(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastHeadPitch, headPitch);
    }

    public @Nullable Entity watched()
    {
        return watched;
    }
}
