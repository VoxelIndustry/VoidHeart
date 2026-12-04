package net.voxelindustry.voidheart.client.render.invasion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One cloud of the swarm, hanging over a stretch of infested ground: where its middle wanders, how it billows and stretches, the streams it lets
 * down to the flesh now and then, and whom it falls on. Its gnats steer by it.
 */
public final class SwarmCloud
{
    // How far its middle wanders round its anchor, and how fast
    private static final double WANDER       = 3;
    private static final double WANDER_SPEED = 0.006;
    // How much its size breathes, and how far it stretches along a turning axis
    private static final double BILLOW       = 0.3;
    private static final double STRETCH      = 0.8;
    // A stream: how often one may start, how long it lasts, and the share of gnats in it
    private static final int    STREAM_EVERY = 160;
    private static final int    STREAM_TICKS = 90;
    static final float          STREAM_SHARE = 0.22F;

    final int    id;
    final long   cell;
    final double anchorX;
    final double anchorZ;
    final double ground;
    final double height;
    final double radius;
    final int    gnats;
    private final double phase;

    int     born;
    int     alive;
    boolean dispersing;
    int     age;

    // The stream under way: when it started, and where on the ground it dips
    private int    streamStart = Integer.MIN_VALUE;
    private double streamX;
    private double streamZ;

    @Nullable Entity prey;

    SwarmCloud(int id, long cell, double anchorX, double anchorZ, double ground, double height, double radius, int gnats, double phase)
    {
        this.id = id;
        this.cell = cell;
        this.anchorX = anchorX;
        this.anchorZ = anchorZ;
        this.ground = ground;
        this.height = height;
        this.radius = radius;
        this.gnats = gnats;
        this.phase = phase;
    }

    void tick(ClientLevel level)
    {
        age++;
        var random = level.getRandom();
        if (!streaming() && age > STREAM_TICKS && random.nextInt(STREAM_EVERY) == 0)
        {
            streamStart = age;
            double angle = random.nextDouble() * Mth.TWO_PI, out = radius * (1 + random.nextDouble() * 1.5);
            streamX = anchorX + Math.cos(angle) * out;
            streamZ = anchorZ + Math.sin(angle) * out;
        }
    }

    double time(float partial)
    {
        return age + partial;
    }

    double centerX(double t)
    {
        return anchorX + Math.cos(t * WANDER_SPEED + phase) * WANDER + Math.sin(t * WANDER_SPEED * 2.3 + phase * 3) * WANDER * 0.4;
    }

    double centerY(double t)
    {
        return ground + height + Math.sin(t * WANDER_SPEED * 3 + phase) * 1.2;
    }

    double centerZ(double t)
    {
        return anchorZ + Math.sin(t * WANDER_SPEED * 1.3 + phase) * WANDER + Math.cos(t * WANDER_SPEED * 1.7 + phase * 2) * WANDER * 0.4;
    }

    /**
     * Its size against its radius, breathing slowly.
     */
    double billow(double t)
    {
        return 1 + Math.sin(t * 0.021 + phase) * BILLOW + Math.sin(t * 0.047 + phase * 2) * BILLOW * 0.5;
    }

    /**
     * The direction it stretches along, turning, and how far.
     */
    double stretchAngle(double t)
    {
        return t * 0.004 + phase;
    }

    double stretch(double t)
    {
        return 1 + (0.5 + 0.5 * Math.sin(t * 0.013 + phase * 5)) * STRETCH;
    }

    boolean streaming()
    {
        // Never streamed yet, and the unset start would overflow the subtraction into a stream that never ends
        return streamStart != Integer.MIN_VALUE && age - streamStart < STREAM_TICKS;
    }

    /**
     * Where a gnat in the stream makes for: down from the cloud to the flesh and back, those further along the stream nearer the ground.
     */
    Vec3 streamPoint(double place)
    {
        double progress = (age - streamStart) / (double) STREAM_TICKS;
        // Out and down for the first half, back up for the second
        double reach = Math.sin(progress * Math.PI) * place;
        double cx = centerX(age), cy = centerY(age), cz = centerZ(age);
        return new Vec3(Mth.lerp(reach, cx, streamX), Mth.lerp(reach, cy, ground + 0.6), Mth.lerp(reach, cz, streamZ));
    }
}
