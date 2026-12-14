package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.energy.FacingStrips;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import org.joml.Vector3f;

/**
 * A relay link cut by a block set in its way: a rose strand that sputters out of the relay and runs up against the block, surges of essence piling
 * into it, and crackles where it strikes, with a ring flat on the block's face, so a player sees which line fails and what cuts it.
 */
public final class SeveredLinkRender
{
    public static final int COLOR      = 0xFF3C55;
    private static final int CORE_COLOR = 0xFFC8C8;

    private static final float SEGMENT          = 0.25F;
    private static final float CORE_HALF_WIDTH  = 0.022F;
    private static final float GLOW_HALF_WIDTH  = 0.07F;
    private static final float CORE_ALPHA       = 0.75F;
    private static final float GLOW_ALPHA       = 0.22F;
    /** Sideways shake of the strand, in blocks, rerolled every {@link #FLICKER_TICKS}. */
    private static final float JITTER           = 0.035F;
    private static final int   FLICKER_TICKS    = 2;
    /** Share of segments dark at any moment, so the strand reads as sputtering rather than flowing. */
    private static final float DROPOUT          = 0.22F;
    /** Ticks a surge takes to run from the relay to the cut, and its length in blocks. */
    private static final float SURGE_TICKS      = 24;
    private static final float SURGE_LENGTH     = 0.6F;
    private static final float SURGE_GAIN       = 1.4F;

    // Where it strikes the block
    private static final int   SPARKS           = 5;
    private static final float SPARK_LENGTH     = 0.4F;
    private static final float SPARK_HALF_WIDTH = 0.016F;
    private static final float FLARE_RADIUS     = 0.24F;
    private static final float FLARE_ALPHA      = 0.7F;
    private static final float RING_RADIUS      = 0.3F;
    private static final float RING_HALF_WIDTH  = 0.018F;
    private static final float RING_ALPHA       = 0.8F;
    private static final int   RING_SIDES       = 12;
    /** How far off the block's face the ring and flare stand, toward the relay. */
    private static final float FACE_OFFSET      = 0.02F;
    private static final float PULSE_RATE       = 0.25F;

    private SeveredLinkRender()
    {
    }

    /**
     * @param source where the strand leaves the relay, relative to the relay's corner
     * @param cut    where it meets the block in its way, relative to the relay's corner
     * @param camera the camera, relative to the relay's corner
     * @param seed   tells links of one relay apart, so they don't sputter in step
     */
    public static void render(PoseStack.Pose pose, VertexConsumer buffer, Vec3 source, Vec3 cut, Vector3f camera, float time, long seed)
    {
        var length = (float) source.distanceTo(cut);
        if (length < 0.05F)
            return;
        var direction = cut.subtract(source).scale(1 / length);
        var side = FacingStrips.perpendicular(new Vector3f((float) direction.x, (float) direction.y, (float) direction.z));
        var up = new Vector3f((float) direction.x, (float) direction.y, (float) direction.z).cross(side).normalize();
        long frame = Mth.floor(time / FLICKER_TICKS);

        var segments = Math.max(1, Mth.ceil(length / SEGMENT));
        var surge = (time % SURGE_TICKS) / SURGE_TICKS * length;
        var previous = point(source, direction, 0, side, up, 0, 0);
        for (var i = 1; i <= segments; i++)
        {
            var along = length * i / segments;
            // The ends hold still on the relay and the cut, the strand between them shakes
            var shake = i == segments ? 0 : JITTER;
            var next = point(source, direction, along, side, up, shake * (GlowDraw.hash(seed, frame, i) * 2 - 1), shake * (GlowDraw.hash(seed, frame, i + 1000) * 2 - 1));
            if (GlowDraw.hash(seed, frame, i + 2000) >= DROPOUT)
            {
                var middle = along - length * 0.5F / segments;
                var gain = 1 + SURGE_GAIN * Math.max(0, 1 - Math.abs(middle - surge) / SURGE_LENGTH);
                // Brighter toward the cut, where the essence piles up against the block
                var build = 0.55F + 0.45F * along / length;
                FacingStrips.ribbon(pose, buffer, camera, previous, next, GLOW_HALF_WIDTH, GlowDraw.color(COLOR, GLOW_ALPHA * build * gain));
                FacingStrips.ribbon(pose, buffer, camera, previous, next, CORE_HALF_WIDTH, GlowDraw.color(GlowDraw.lerp(COLOR, CORE_COLOR, gain - 1), Math.min(1, CORE_ALPHA * build * gain)));
            }
            previous = next;
        }

        var face = cut.subtract(direction.scale(FACE_OFFSET));
        var center = new Vector3f((float) face.x, (float) face.y, (float) face.z);
        var pulse = 0.65F + 0.35F * Mth.sin(time * PULSE_RATE + (seed & 0xFF));

        // A ring on the block's face, across the line, marking what cuts it
        for (var i = 0; i < RING_SIDES; i++)
        {
            var a = ringPoint(center, side, up, Mth.TWO_PI * i / RING_SIDES, RING_RADIUS * pulse);
            var b = ringPoint(center, side, up, Mth.TWO_PI * (i + 1) / RING_SIDES, RING_RADIUS * pulse);
            FacingStrips.ribbon(pose, buffer, camera, a, b, RING_HALF_WIDTH, GlowDraw.color(COLOR, RING_ALPHA * pulse));
        }
        // A flare where it strikes, and sparks thrown back off the face, rerolled each flicker
        flare(pose, buffer, camera, center, side, up, FLARE_RADIUS * pulse, GlowDraw.color(COLOR, FLARE_ALPHA * pulse));
        var back = new Vector3f((float) -direction.x, (float) -direction.y, (float) -direction.z);
        for (var i = 0; i < SPARKS; i++)
        {
            var angle = Mth.TWO_PI * GlowDraw.hash(seed, frame, i + 3000);
            var spread = 0.4F + 0.9F * GlowDraw.hash(seed, frame, i + 4000);
            var reach = SPARK_LENGTH * (0.4F + 0.6F * GlowDraw.hash(seed, frame, i + 5000));
            var out = new Vector3f(side).mul(Mth.cos(angle) * spread).add(new Vector3f(up).mul(Mth.sin(angle) * spread)).add(back).normalize(reach);
            var bend = new Vector3f(center).add(new Vector3f(out).mul(0.5F)).add(new Vector3f(up).mul((GlowDraw.hash(seed, frame, i + 6000) - 0.5F) * reach * 0.5F));
            var tip = new Vector3f(center).add(out);
            FacingStrips.ribbon(pose, buffer, camera, center, bend, SPARK_HALF_WIDTH, GlowDraw.color(CORE_COLOR, 0.9F), GlowDraw.color(COLOR, 0.7F));
            FacingStrips.ribbon(pose, buffer, camera, bend, tip, SPARK_HALF_WIDTH, GlowDraw.color(COLOR, 0.7F), GlowDraw.color(COLOR, 0));
        }
    }

    private static Vector3f point(Vec3 source, Vec3 direction, float along, Vector3f side, Vector3f up, float sideways, float upward)
    {
        return new Vector3f((float) (source.x + direction.x * along), (float) (source.y + direction.y * along), (float) (source.z + direction.z * along))
                .add(new Vector3f(side).mul(sideways)).add(new Vector3f(up).mul(upward));
    }

    private static Vector3f ringPoint(Vector3f center, Vector3f side, Vector3f up, float angle, float radius)
    {
        return new Vector3f(center).add(new Vector3f(side).mul(Mth.cos(angle) * radius)).add(new Vector3f(up).mul(Mth.sin(angle) * radius));
    }

    /**
     * Two crossed strips fading from the middle, lying in the block's face.
     */
    private static void flare(PoseStack.Pose pose, VertexConsumer buffer, Vector3f camera, Vector3f center, Vector3f side, Vector3f up, float radius, int color)
    {
        var clear = color & 0xFFFFFF;
        for (var axis : new Vector3f[] {side, up})
        {
            var reach = new Vector3f(axis).mul(radius);
            FacingStrips.ribbon(pose, buffer, camera, center, new Vector3f(center).add(reach), radius * 0.35F, color, clear);
            FacingStrips.ribbon(pose, buffer, camera, center, new Vector3f(center).sub(reach), radius * 0.35F, color, clear);
        }
    }
}
