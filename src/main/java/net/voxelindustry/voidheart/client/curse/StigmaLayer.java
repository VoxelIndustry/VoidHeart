package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The thing riding a bearer's back, drawn on their model so it follows their body: a gaunt grey child clinging behind them, its long fingers over
 * their shoulders and down their chest, its eyeless head on a long neck over one shoulder. Being part of the model, the bearer never sees it from their
 * own eyes, only in third person and on their inventory's figure.
 * <p>
 * Everything is laid out in the body's pixels, y down and the front toward -z, and kept out of the column the bearer's head turns in, above y 0 and
 * within 4 of the middle.
 */
public class StigmaLayer extends RenderLayer<AvatarRenderState, PlayerModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/curse_stigma.png");
    private static final RenderType TYPE    = RenderTypes.entitySolid(TEXTURE);

    private static final int SHEET_W = 32;
    private static final int SHEET_H = 16;

    private static final int[] SKIN    = { 0, 0, 4, 4 };
    private static final int[] LIT     = { 4, 0, 4, 4 };
    private static final int[] SHADE   = { 8, 0, 4, 4 };
    private static final int[] NAIL    = { 0, 4, 4, 4 };
    private static final int[] KNUCKLE = { 4, 4, 4, 4 };
    private static final int[] SKULL   = { 0, 8, 8, 8 };
    private static final int[] FACE    = { 8, 4, 8, 12 };
    private static final int[] SPINE   = { 16, 0, 8, 8 };
    private static final int[] RIBS    = { 24, 0, 8, 8 };

    // Its torso, pressed to the bearer's back: a bony chest over a narrow waist
    private static final float CHEST_HALF   = 2.5F;
    private static final float CHEST_TOP    = 0.8F;
    private static final float CHEST_BOTTOM = 5.6F;
    private static final float CHEST_FAR    = 5.0F;
    private static final float WAIST_HALF   = 1.8F;
    private static final float WAIST_BOTTOM = 8.8F;
    private static final float WAIST_FAR    = 4.4F;
    private static final float TORSO_NEAR   = 2.15F;

    // Its head, over one shoulder and clear of the bearer's
    private static final Vector3f NECK_ROOT  = new Vector3f(1.2F, 1.2F, 3.6F);
    private static final Vector3f HEAD_PIVOT = new Vector3f(7.2F, -0.9F, 2.0F);
    private static final float    NECK_THICK = 1.4F;
    private static final float    HEAD_HALF  = 2.3F;
    private static final float    HEAD_TALL  = 6.0F;
    private static final float    HEAD_DEEP  = 2.3F;

    // Each arm, mirrored by side: from its shoulder up to a bony elbow jutting over the bearer's shoulder, the forearm over it and the hand down over the
    // front, its fingers splayed down the chest and its thumb toward the armpit
    private static final Vector3f SHOULDER      = new Vector3f(2.4F, 1.4F, 3.8F);
    private static final Vector3f ELBOW         = new Vector3f(5.8F, -2.4F, 3.8F);
    private static final Vector3f WRIST         = new Vector3f(5.0F, -0.8F, -1.2F);
    private static final Vector3f KNUCKLES      = new Vector3f(4.0F, 0.6F, -2.6F);
    private static final Vector3f THUMB_TIP     = new Vector3f(4.7F, 2.8F, -2.5F);
    private static final Vector3f WRIST_GONE    = new Vector3f(3.4F, 3.0F, 5.4F);
    private static final Vector3f KNUCKLES_GONE = new Vector3f(3.0F, 5.0F, 6.0F);
    private static final float    ARM_THICK     = 1.1F;
    private static final float    HAND_THICK    = 1.4F;
    private static final float    FINGER_THICK  = 0.65F;
    private static final float    FINGER_GAP    = 0.75F;
    private static final float    FINGER_JOINT  = 3.0F;
    // How far each finger leans in toward the middle of the chest, more for the inner ones
    private static final float    FINGER_SPLAY  = 0.3F;
    private static final float    NAIL_LENGTH   = 0.9F;
    // How far the fingers lift off the chest as it shifts its grip, and how far they curl as it lets go
    private static final float    FINGER_LIFT   = 2.4F;
    private static final float    FINGER_CURL   = 2.0F;

    // Its legs, knees out like a frog's and feet braced on the bearer's back
    private static final Vector3f HIP       = new Vector3f(1.5F, 8.4F, 3.8F);
    private static final Vector3f KNEE      = new Vector3f(4.4F, 9.6F, 5.6F);
    private static final Vector3f FOOT      = new Vector3f(3.0F, 12.0F, 2.6F);
    private static final float    LEG_THICK = 1.0F;

    // How far its body hitches up as it shifts, and how far it slides down the back as it lets go
    private static final float HITCH       = 1.0F;
    private static final float SLIDE_DOWN  = 9.0F;
    private static final float SLIDE_BACK  = 1.5F;
    // Its hands come off within the first part of the slide
    private static final float LET_GO_RATE = 2.5F;

    public StigmaLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent)
    {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot)
    {
        if (state.isInvisible)
            return;
        var rider = StigmaPresences.of(state.id);
        if (rider == null)
            return;

        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = rider.time(partial);
        float remaining = StigmaTimeline.remaining(time, rider.duration());
        if (remaining <= 0)
            return;

        // Read everything now: the geometry is built later in the frame
        var look = new Look(StigmaTimeline.side(rider.seed()), rider.headYaw(partial), rider.headPitch(partial), StigmaTimeline.shift(rider.seed(), time),
                StigmaTimeline.slide(time, rider.duration()), remaining);

        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        poseStack.scale(1 / 16F, 1 / 16F, 1 / 16F);
        collector.submitCustomGeometry(poseStack, TYPE, (entry, buffer) -> rider(entry, buffer, look, lightCoords));
        poseStack.popPose();
    }

    /**
     * What one frame of the rider needs, read before the frame is built.
     */
    private record Look(int side, float headYaw, float headPitch, float shift, float slide, float remaining)
    {
    }

    private static void rider(PoseStack.Pose entry, VertexConsumer buffer, Look look, int light)
    {
        var stack = new PoseStack();
        stack.last().pose().set(entry.pose());
        stack.last().normal().set(entry.normal());

        stack.translate(0, look.slide() * SLIDE_DOWN - look.shift() * HITCH, look.slide() * SLIDE_BACK);
        if (look.remaining() < 1)
        {
            float midY = (CHEST_TOP + WAIST_BOTTOM) / 2;
            float midZ = (TORSO_NEAR + CHEST_FAR) / 2;
            stack.translate(0, midY, midZ);
            stack.scale(look.remaining(), look.remaining(), look.remaining());
            stack.translate(0, -midY, -midZ);
        }

        box(stack, buffer, -CHEST_HALF, CHEST_TOP, TORSO_NEAR, CHEST_HALF, CHEST_BOTTOM, CHEST_FAR, SHADE, SPINE, RIBS, LIT, SHADE, light);
        box(stack, buffer, -WAIST_HALF, CHEST_BOTTOM - 0.05F, TORSO_NEAR, WAIST_HALF, WAIST_BOTTOM, WAIST_FAR, SHADE, SPINE, SKIN, SKIN, SHADE, light);

        float letGo = Math.clamp(look.slide() * LET_GO_RATE, 0, 1);
        for (int side = -1; side <= 1; side += 2)
        {
            arm(stack, buffer, side, look.shift(), letGo, light);
            limb(stack, buffer, mirror(HIP, side), mirror(KNEE, side), LEG_THICK, SKIN, light);
            limb(stack, buffer, mirror(KNEE, side), mirror(FOOT, side), LEG_THICK * 0.85F, SKIN, light);
        }

        var pivot = mirror(HEAD_PIVOT, look.side());
        limb(stack, buffer, mirror(NECK_ROOT, look.side()), pivot, NECK_THICK, SKIN, light);
        stack.pushPose();
        stack.translate(pivot.x, pivot.y, pivot.z);
        stack.rotate(new Quaternionf().rotationZYX(0, look.headYaw() * Mth.DEG_TO_RAD, look.headPitch() * Mth.DEG_TO_RAD));
        box(stack, buffer, -HEAD_HALF, -HEAD_TALL, -HEAD_DEEP, HEAD_HALF, 0, HEAD_DEEP, FACE, SKULL, SKULL, SKULL, SHADE, light);
        stack.popPose();
    }

    /**
     * One arm: shoulder to elbow, elbow over the bearer's shoulder to the wrist, the hand down over the front, and three long fingers down the chest.
     * Shifting its grip lifts the fingers off; letting go draws the hand back behind and lets the fingers hang.
     */
    private static void arm(PoseStack stack, VertexConsumer buffer, int side, float shift, float letGo, int light)
    {
        var shoulder = mirror(SHOULDER, side);
        var elbow = mirror(ELBOW, side);
        var wrist = mirror(WRIST, side).lerp(mirror(WRIST_GONE, side), letGo);
        var knuckles = mirror(KNUCKLES, side).lerp(mirror(KNUCKLES_GONE, side), letGo);
        limb(stack, buffer, shoulder, elbow, ARM_THICK, SKIN, light);
        limb(stack, buffer, elbow, wrist, ARM_THICK * 0.9F, SKIN, light);
        limb(stack, buffer, wrist, knuckles, HAND_THICK, KNUCKLE, light);

        // Holding on, the fingers lie splayed down the chest; let go, they hang curled behind
        float lift = shift * FINGER_LIFT;
        for (int finger = 0; finger < 3; finger++)
        {
            float splay = -side * finger * FINGER_SPLAY;
            var base = new Vector3f(knuckles).add(-side * finger * FINGER_GAP, 0.1F * finger, 0);
            var joint = new Vector3f(base).add(splay, FINGER_JOINT - lift * 0.4F, -lift * 0.5F - letGo * FINGER_CURL * 0.3F);
            var tip = new Vector3f(joint).add(splay, FINGER_JOINT - lift * 0.6F, -lift - letGo * FINGER_CURL);
            limb(stack, buffer, base, joint, FINGER_THICK, KNUCKLE, light);
            limb(stack, buffer, joint, tip, FINGER_THICK * 0.85F, SKIN, light);
            var nail = new Vector3f(tip).sub(joint).normalize(NAIL_LENGTH).add(tip);
            limb(stack, buffer, tip, nail, FINGER_THICK * 0.75F, NAIL, light);
        }
        var thumbTip = mirror(THUMB_TIP, side).lerp(new Vector3f(knuckles).add(0, 1.5F, 0), letGo).add(0, -lift * 0.3F, -lift * 0.4F);
        limb(stack, buffer, knuckles, thumbTip, FINGER_THICK, KNUCKLE, light);
    }

    private static Vector3f mirror(Vector3f point, int side)
    {
        return new Vector3f(point.x * side, point.y, point.z);
    }

    /**
     * A square bar from one point to another, its sides in one swatch.
     */
    private static void limb(PoseStack stack, VertexConsumer buffer, Vector3f from, Vector3f to, float thick, int[] swatch, int light)
    {
        var along = new Vector3f(to).sub(from);
        float length = along.length();
        if (length < 1.0E-3F)
            return;
        stack.pushPose();
        stack.translate(from.x, from.y, from.z);
        stack.rotate(Axis.YP, (float) Math.atan2(along.x, along.z));
        stack.rotate(Axis.XP, (float) -Math.asin(Math.clamp(along.y / length, -1, 1)));
        float half = thick / 2;
        // A little past each end so that joints close
        box(stack, buffer, -half, -half, -half * 0.6F, half, half, length + half * 0.6F, swatch, swatch, swatch, swatch, swatch, light);
        stack.popPose();
    }

    /**
     * A box in the model's frame, y down and the front toward -z, each face listed counter-clockwise seen from outside and read with its top toward -y.
     */
    private static void box(PoseStack pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int[] front, int[] back,
                            int[] sides, int[] top, int[] bottom, int light)
    {
        var entry = pose.last();
        face(entry, buffer, front, light, 0, 0, -1, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0);
        face(entry, buffer, back, light, 0, 0, 1, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1);
        face(entry, buffer, top, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(entry, buffer, bottom, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        face(entry, buffer, sides, light, -1, 0, 0, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1);
        face(entry, buffer, sides, light, 1, 0, 0, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0);
    }

    private static void face(PoseStack.Pose entry, VertexConsumer buffer, int[] swatch, int light, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz)
    {
        float u0 = swatch[0] / (float) SHEET_W;
        float v0 = swatch[1] / (float) SHEET_H;
        float u1 = (swatch[0] + swatch[2]) / (float) SHEET_W;
        float v1 = (swatch[1] + swatch[3]) / (float) SHEET_H;
        vertex(entry, buffer, ax, ay, az, u0, v1, light, nx, ny, nz);
        vertex(entry, buffer, bx, by, bz, u1, v1, light, nx, ny, nz);
        vertex(entry, buffer, cx, cy, cz, u1, v0, light, nx, ny, nz);
        vertex(entry, buffer, dx, dy, dz, u0, v0, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose entry, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float nx, float ny,
                               float nz)
    {
        buffer.addVertex(entry, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(entry, nx, ny, nz);
    }
}
