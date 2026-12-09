package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.CantorRenderState;
import net.voxelindustry.voidheart.common.content.cathedral.CantorChant;
import org.joml.Vector3f;

/**
 * The Cantor's threads of incense: one pale, smoky ribbon to each Fallen tied to it, turned to the camera, from the hymnal it sings from to the answerer's
 * chest. Each wavers like smoke in still air, thickest in clots that drift outward from the Cantor as its call carries, brightens while it holds its note,
 * and flares warm gold when it carries a share of a blow.
 * <p>
 * Drawn with {@link VoidHeartRenderTypes#MARKER}, as a Marionette's strings are: blended, so the pale smoke keeps its colour against the dark nave and lit
 * glass alike, depth tested without writing depth, so threads crossing each other or a window don't cut holes. Nothing else lies on them. At most
 * {@value CantorChant#MOST_TIED} threads of {@value #SEGMENTS} quads each, built each frame.
 */
final class CantorThreads
{
    private static final int SMOKE = 0xD8D0BE;
    private static final int FLARE = 0xF4D488;
    private static final float ALPHA = 0.5F;
    private static final float ALPHA_HELD = 0.8F;
    private static final int SEGMENTS = 14;
    /** Half the thread's width close up, a sixteenth of a block in all. */
    private static final float HALF_WIDTH = 1 / 32F;
    /** Widened with distance so a far thread stays about a pixel wide rather than breaking up. */
    private static final float HALF_WIDTH_PER_BLOCK = 0.0008F;
    /** Where the thread leaves the Cantor: over its hymnal, before it. */
    private static final float START_UP = 1.78F;
    private static final float START_FORWARD = 0.45F;
    private static final float WAVER = 0.09F;
    private static final float WAVER_RATE = 0.12F;
    private static final float CLOT_RATE = 0.35F;
    private static final float CLOT_SPACING = 1.4F;
    /** How much of the thread's alpha the clots take away between them. */
    private static final float CLOT_DEPTH = 0.45F;

    private CantorThreads()
    {
    }

    static void submit(CantorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        float yaw = state.bodyYaw * Mth.DEG_TO_RAD;
        var start = new Vector3f(-Mth.sin(yaw) * START_FORWARD, START_UP, Mth.cos(yaw) * START_FORWARD);
        float held = state.stage == CantorChant.Stage.HELD ? 1 : 0;
        float alpha = Mth.lerp(Math.max(held, state.flash), ALPHA, ALPHA_HELD);
        int color = ARGB.srgbLerp(state.flash, 0xFF000000 | SMOKE, 0xFF000000 | FLARE) & 0xFFFFFF;
        float age = state.ageInTicks;

        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (int t = 0; t < state.threads.size(); t++)
                thread(pose, buffer, eye, start, state.threads.get(t), age + t * 17, alpha, color);
        });
    }

    private static void thread(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f start, Vector3f end, float age, float alpha, int color)
    {
        float length = start.distance(end);
        var previous = new Vector3f();
        var next = new Vector3f();
        float previousAlpha = 0;
        for (int s = 0; s <= SEGMENTS; s++)
        {
            float along = s / (float) SEGMENTS;
            next.set(start).lerp(end, along);
            // Wavers most halfway, held still where it is tied at either end
            float hold = Mth.sin(along * Mth.PI);
            next.add(Mth.sin(age * WAVER_RATE + along * 5.1F) * WAVER * hold, Mth.sin(age * WAVER_RATE * 0.7F + along * 3.7F) * WAVER * hold,
                    Mth.cos(age * WAVER_RATE * 0.9F + along * 4.3F) * WAVER * hold);
            // Clots of smoke drift outward along it, from the Cantor to its answerer
            float clot = 0.5F + 0.5F * Mth.sin(along * length / CLOT_SPACING * Mth.TWO_PI - age * CLOT_RATE);
            float a = alpha * (1 - CLOT_DEPTH * clot) * Mth.clamp(Math.min(along, 1 - along) * 8, 0.35F, 1);
            if (s > 0)
                segment(pose, buffer, eye, previous, previousAlpha, next, a, color);
            previous.set(next);
            previousAlpha = a;
        }
    }

    /** A flat quad along the line, turned about its own length to face the eye. */
    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f a, float alphaA, Vector3f b, float alphaB, int color)
    {
        var along = new Vector3f(b).sub(a);
        var middle = new Vector3f(a).add(b).mul(0.5F);
        var toEye = new Vector3f(eye).sub(middle);
        float half = HALF_WIDTH + toEye.length() * HALF_WIDTH_PER_BLOCK;
        var side = along.cross(toEye, new Vector3f());
        if (side.lengthSquared() < 1.0E-10F)
            return;
        side.normalize(half);

        int colorA = ARGB.color(Math.round(alphaA * 255), color);
        int colorB = ARGB.color(Math.round(alphaB * 255), color);
        buffer.addVertex(pose, a.x - side.x, a.y - side.y, a.z - side.z).setColor(colorA);
        buffer.addVertex(pose, a.x + side.x, a.y + side.y, a.z + side.z).setColor(colorA);
        buffer.addVertex(pose, b.x + side.x, b.y + side.y, b.z + side.z).setColor(colorB);
        buffer.addVertex(pose, b.x - side.x, b.y - side.y, b.z - side.z).setColor(colorB);
    }
}
