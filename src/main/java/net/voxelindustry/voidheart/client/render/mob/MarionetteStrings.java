package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.MarionetteRenderState;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.marionette.Marionette;
import org.joml.Vector3f;

/**
 * A Marionette's strings: pale ivory-gold threads, one ribbon each turned to the camera, from the limb up toward the control bar and fading into the dark as
 * they rise. A snapped string's upper end whips up out of sight while the stub left on the limb drops and swings.
 * <p>
 * Drawn with {@link VoidHeartRenderTypes#MARKER}: blended rather than added, so the thread keeps its pale colour against a lit backdrop and a dark one alike,
 * depth tested but never writing depth, so strings crossing each other or a translucent block don't cut holes. Nothing else lies on them. At most four strings of
 * {@value #SEGMENTS} quads each per puppet, built each frame: a full Grand Theatre room of twenty puppets is a few hundred quads.
 */
final class MarionetteStrings
{
    private static final int COLOR = 0xE8DBAE;
    private static final float ALPHA = 0.95F;
    private static final int SEGMENTS = 6;
    /** Half the thread's width close up, a thirty-second of a block in all. */
    private static final float HALF_WIDTH = 1 / 64F;
    /** Widened with distance so a far thread stays about a pixel wide rather than breaking up. */
    private static final float HALF_WIDTH_PER_BLOCK = 0.0007F;
    /** Where along a string it parts when cut, as a share of its length from the limb. */
    private static final float CUT_AT = 0.35F;
    private static final float WHIP_RISE = 1.8F;
    private static final float WHIP_DRIFT = 0.3F;
    private static final float STUB_LENGTH = 0.55F;
    private static final float STUB_FALL_TICKS = 4;
    private static final float STUB_SWING = 0.4F;
    private static final float STUB_SETTLE_TICKS = 40;
    private static final float DEATH_FADE_TICKS = 10;

    private MarionetteStrings()
    {
    }

    static void submit(MarionetteRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        float fade = state.deathTime > 0 && !state.collapsed ? Math.max(0, 1 - state.deathTime / DEATH_FADE_TICKS) : 1;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            var ribbon = new Ribbon(pose, buffer, eye);
            for (int i = 0; i < state.kind.strings(); i++)
            {
                var anchor = state.anchors[i];
                var rise = state.stringRise[i];
                float full = Math.max(state.fullRise[i], 1.0E-3F);
                if (!state.isCut(i))
                {
                    if (fade > 0)
                        thread(ribbon, anchor, rise, full, 0, 1, 0, fade);
                    continue;
                }

                float age = state.cutAge[i];
                if (age < Marionette.SNAP_TICKS)
                {
                    float t = age / Marionette.SNAP_TICKS;
                    thread(ribbon, anchor, rise, full, CUT_AT, 1, t * t * WHIP_RISE + t * WHIP_DRIFT, 1 - t);
                }
                if (!state.collapsed || state.deathTime < DEATH_FADE_TICKS)
                    stub(ribbon, anchor, state, i, age);
            }
        });
    }

    /**
     * The stretch of a string from {@code from} to {@code to} of its length, lifted by {@code lift}, faded as high as it reaches.
     */
    private static void thread(Ribbon ribbon, Vector3f anchor, Vector3f rise, float full, float from, float to, float lift, float fade)
    {
        var previous = new Vector3f();
        var next = new Vector3f();
        float previousAlpha = 0;
        for (int s = 0; s <= SEGMENTS; s++)
        {
            float along = Mth.lerp(s / (float) SEGMENTS, from, to);
            next.set(rise).mul(along).add(anchor).add(0, lift, 0);
            // Fades by how high it has risen over the limb, as if into the dark over the stage
            float alpha = Mth.clamp(1 - (rise.y * along) / full, 0, 1) * ALPHA * fade;
            if (s > 0)
                ribbon.segment(previous, previousAlpha, next, alpha);
            previous.set(next);
            previousAlpha = alpha;
        }
    }

    /**
     * What stays tied to the limb of a cut string: it drops from pointing up to hanging down, then sways a little less each tick.
     */
    private static void stub(Ribbon ribbon, Vector3f anchor, MarionetteRenderState state, int index, float age)
    {
        float fall = Mth.clamp(age / STUB_FALL_TICKS, 0, 1) * Mth.PI;
        float settle = Math.max(0.3F, (float) Math.exp(-age / STUB_SETTLE_TICKS));
        float swing = Mth.sin(state.ageInTicks * 0.25F + index * 1.9F) * STUB_SWING * settle;
        float yaw = state.bodyRot * Mth.DEG_TO_RAD;
        // Swings across the puppet's own front
        float sideX = -Mth.cos(yaw);
        float sideZ = -Mth.sin(yaw);

        var middle = hang(anchor, fall + swing, STUB_LENGTH / 2, sideX, sideZ);
        var end = hang(middle, fall + swing * 1.6F, STUB_LENGTH / 2, sideX, sideZ);
        float alpha = ALPHA * (state.collapsed ? Math.max(0, 1 - state.deathTime / DEATH_FADE_TICKS) : 1);
        ribbon.segment(anchor, alpha, middle, alpha);
        ribbon.segment(middle, alpha, end, alpha * 0.8F);
    }

    private static Vector3f hang(Vector3f from, float angle, float length, float sideX, float sideZ)
    {
        float out = Mth.sin(angle) * length;
        return new Vector3f(from.x + sideX * out, from.y + Mth.cos(angle) * length, from.z + sideZ * out);
    }

    /**
     * Flat quads along a line, each turned about its own length to face the eye.
     */
    private record Ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye)
    {
        void segment(Vector3f a, float alphaA, Vector3f b, float alphaB)
        {
            if (alphaA <= 0 && alphaB <= 0)
                return;
            var along = new Vector3f(b).sub(a);
            var middle = new Vector3f(a).add(b).mul(0.5F);
            var toEye = new Vector3f(eye).sub(middle);
            float half = HALF_WIDTH + toEye.length() * HALF_WIDTH_PER_BLOCK;
            var side = along.cross(toEye, new Vector3f());
            if (side.lengthSquared() < 1.0E-10F)
                return;
            side.normalize(half);

            int colorA = ARGB.color(Math.round(alphaA * 255), COLOR);
            int colorB = ARGB.color(Math.round(alphaB * 255), COLOR);
            buffer.addVertex(pose, a.x - side.x, a.y - side.y, a.z - side.z).setColor(colorA);
            buffer.addVertex(pose, a.x + side.x, a.y + side.y, a.z + side.z).setColor(colorA);
            buffer.addVertex(pose, b.x + side.x, b.y + side.y, b.z + side.z).setColor(colorB);
            buffer.addVertex(pose, b.x - side.x, b.y - side.y, b.z - side.z).setColor(colorB);
        }
    }
}
