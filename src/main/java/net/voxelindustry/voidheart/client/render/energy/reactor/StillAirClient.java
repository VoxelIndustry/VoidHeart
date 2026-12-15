package net.voxelindustry.voidheart.client.render.energy.reactor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorBalance;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorEssence;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScar;
import net.voxelindustry.voidheart.mixin.client.ParticleStillAirAccessor;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * How Stillness's still air looks: pale dust hanging in it, each mote drifting at a crawl and turning slowly, thinning toward the reach's edge, and
 * drifting down and fading once it ends; and every particle in it ticking one tick in four, held still between, so smoke and sparks hang.
 * <p>
 * Render type: {@code MARKER}, so the motes keep their pale colour against a bright sky instead of washing out as additive light would. Per frame: at
 * most {@value #MAX_MOTES} small camera-facing squares within {@value #RANGE} blocks of the camera; nothing but the motes themselves is kept.
 */
public final class StillAirClient
{
    private static final int   MAX_MOTES     = 150;
    private static final int   SPAWNS        = 12;
    private static final float RANGE         = 16;
    private static final float DRIFT         = 0.004F;
    private static final float MIN_SIZE      = 0.03F;
    private static final float MAX_SIZE      = 0.06F;
    private static final float MAX_SPIN      = 0.02F;
    private static final int   RGB           = 0xD8CFBF;
    private static final float ALPHA         = 0.4F;
    /** Some motes catch the light now and then, brightening to this. */
    private static final float GLINT_ALPHA   = 0.75F;
    private static final float GLINT_SHARE   = 0.3F;
    /** How far in from the reach's edge the motes thin out, in blocks. */
    private static final float EDGE_THIN     = 4;
    private static final int   FADE_IN       = 20;
    private static final int   FALL_TICKS    = 60;
    private static final float FALL_SPEED    = 0.02F;
    /** Particles in still air tick one tick in this many. */
    private static final int   PARTICLE_PACE = Math.round(1 / ReactorBalance.STILL_AIR_PACE);

    private static final class Mote
    {
        double x, y, z, xo, yo, zo;
        float vx, vy, vz, size, spin, spinSpeed, phase;
        boolean glints;
        long born;
        long fallingSince = Long.MIN_VALUE;
    }

    private static final List<Mote> MOTES = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static List<ReactorScar> still = List.of();
    private static long now;
    private static @Nullable ClientLevel seenIn;

    private StillAirClient()
    {
    }

    /** Whether a particle ticks this tick: always, but in still air one tick in four, held where it is between. */
    public static boolean ticks(Particle particle)
    {
        if (still.isEmpty())
            return true;
        var accessor = (ParticleStillAirAccessor) particle;
        var x = accessor.voidheart$x();
        var y = accessor.voidheart$y();
        var z = accessor.voidheart$z();
        if (reachLeft(x, y, z) <= 0 || (now + System.identityHashCode(particle)) % PARTICLE_PACE == 0)
            return true;
        accessor.voidheart$setXo(x);
        accessor.voidheart$setYo(y);
        accessor.voidheart$setZo(z);
        return false;
    }

    /** How far inside the still air of the nearest Stillness scar a point lies, in blocks, 0 or less outside. */
    private static double reachLeft(double x, double y, double z)
    {
        double left = 0;
        for (var scar : still)
        {
            double dx = x - (scar.x() + 0.5);
            double dy = y - (scar.y() + 0.5);
            double dz = z - (scar.z() + 0.5);
            left = Math.max(left, ReactorBalance.AFTERMATH_RADIUS - Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return left;
    }

    public static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level != seenIn)
        {
            MOTES.clear();
            seenIn = level;
        }
        if (level == null || minecraft.isPaused())
        {
            if (level == null)
                still = List.of();
            return;
        }
        now = level.getGameTime();
        still = ShownReactorScars.shown().stream().filter(scar -> scar.aftermath() == ReactorEssence.STILLNESS && scar.aftermathAt(now)).toList();
        if (still.isEmpty() && MOTES.isEmpty())
            return;
        var camera = minecraft.gameRenderer.mainCamera().position();

        MOTES.removeIf(mote ->
        {
            mote.xo = mote.x;
            mote.yo = mote.y;
            mote.zo = mote.z;
            if (mote.fallingSince != Long.MIN_VALUE)
            {
                mote.y -= FALL_SPEED;
                return now - mote.fallingSince >= FALL_TICKS;
            }
            mote.x += mote.vx;
            mote.y += mote.vy;
            mote.z += mote.vz;
            mote.spin += mote.spinSpeed;
            if (still.isEmpty())
            {
                // It ended: every mote drifts down and fades
                mote.fallingSince = now;
                return false;
            }
            return reachLeft(mote.x, mote.y, mote.z) <= 0 || camera.distanceToSqr(mote.x, mote.y, mote.z) > RANGE * RANGE;
        });

        if (still.isEmpty())
            return;
        for (int attempt = 0; attempt < SPAWNS * 3 && MOTES.size() < MAX_MOTES; attempt++)
        {
            var x = camera.x + (RANDOM.nextDouble() * 2 - 1) * RANGE;
            var y = camera.y + (RANDOM.nextDouble() * 2 - 1) * RANGE;
            var z = camera.z + (RANDOM.nextDouble() * 2 - 1) * RANGE;
            if (camera.distanceToSqr(x, y, z) > RANGE * RANGE || reachLeft(x, y, z) <= 0 || !level.getBlockState(BlockPos.containing(x, y, z)).isAir())
                continue;
            var mote = new Mote();
            mote.x = mote.xo = x;
            mote.y = mote.yo = y;
            mote.z = mote.zo = z;
            mote.vx = (RANDOM.nextFloat() * 2 - 1) * DRIFT;
            mote.vy = (RANDOM.nextFloat() * 2 - 1) * DRIFT;
            mote.vz = (RANDOM.nextFloat() * 2 - 1) * DRIFT;
            mote.size = MIN_SIZE + RANDOM.nextFloat() * (MAX_SIZE - MIN_SIZE);
            mote.spin = RANDOM.nextFloat() * Mth.TWO_PI;
            mote.spinSpeed = (RANDOM.nextFloat() * 2 - 1) * MAX_SPIN;
            mote.phase = RANDOM.nextFloat() * Mth.TWO_PI;
            mote.glints = RANDOM.nextFloat() < GLINT_SHARE;
            mote.born = now;
            MOTES.add(mote);
        }
    }

    /** How many motes hang in the air now, for the game tests. */
    public static int motes()
    {
        return MOTES.size();
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        if (MOTES.isEmpty())
            return;
        var levelState = context.levelState();
        float partial = levelState.worldPartialTicks;
        var camera = levelState.cameraRenderState.pos;
        var drawn = List.copyOf(MOTES);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (var mote : drawn)
                draw(pose, buffer, mote, partial, camera);
        });
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Mote mote, float partial, Vec3 camera)
    {
        var x = (float) (Mth.lerp(partial, mote.xo, mote.x) - camera.x);
        var y = (float) (Mth.lerp(partial, mote.yo, mote.y) - camera.y);
        var z = (float) (Mth.lerp(partial, mote.zo, mote.z) - camera.z);
        var age = now - mote.born + partial;
        var alpha = mote.glints ? Mth.lerp(Math.max(0, Mth.sin(age * 0.05F + mote.phase)), ALPHA, GLINT_ALPHA) : ALPHA;
        alpha *= Mth.clamp(age / FADE_IN, 0, 1);
        if (mote.fallingSince != Long.MIN_VALUE)
            alpha *= 1 - Mth.clamp((now - mote.fallingSince + partial) / FALL_TICKS, 0, 1);
        else
            alpha *= (float) Mth.clamp(reachLeft(mote.x, mote.y, mote.z) / EDGE_THIN, 0, 1);
        if (alpha <= 0.01F)
            return;

        // A square facing the camera, turned by its spin
        var centre = new Vector3f(x, y, z);
        var toCamera = new Vector3f(centre).negate();
        if (toCamera.lengthSquared() < 1e-4F)
            return;
        toCamera.normalize();
        var right = new Vector3f(toCamera).cross(0, 1, 0);
        if (right.lengthSquared() < 1e-4F)
            right.set(1, 0, 0);
        right.normalize();
        var up = new Vector3f(right).cross(toCamera).normalize();
        var cos = Mth.cos(mote.spin) * mote.size;
        var sin = Mth.sin(mote.spin) * mote.size;
        var a = new Vector3f(right).mul(cos).add(new Vector3f(up).mul(sin));
        var b = new Vector3f(up).mul(cos).sub(new Vector3f(right).mul(sin));
        var color = ARGB.color(Math.round(255 * alpha), RGB);
        buffer.addVertex(pose, centre.x - a.x - b.x, centre.y - a.y - b.y, centre.z - a.z - b.z).setColor(color);
        buffer.addVertex(pose, centre.x + a.x - b.x, centre.y + a.y - b.y, centre.z + a.z - b.z).setColor(color);
        buffer.addVertex(pose, centre.x + a.x + b.x, centre.y + a.y + b.y, centre.z + a.z + b.z).setColor(color);
        buffer.addVertex(pose, centre.x - a.x + b.x, centre.y - a.y + b.y, centre.z - a.z + b.z).setColor(color);
    }
}
