package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.blight.Harvest;
import net.voxelindustry.voidheart.common.content.blight.HarvestWraith;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Gathering's hold on its foe: while any wraith called to it still waits or dives, two or three hands of wraith ink reach up out of the stain round its
 * feet and close on its legs below the knee, and once the last has passed they open and sink back. Each hand is straight bones bent at an elbow, a palm,
 * three fingers clawed in pale bone and a thumb, all boxes a whole number of pixels across, drawn in the same ink as the wraiths, see
 * {@code wraith_husk.fsh}: pale along their edges and fraying from the ground up, more as they rise and sink. What lies under the ground is hidden by it,
 * so they rise out of it and sink back into it.
 */
public final class GatheringHands
{
    private static final RenderType TYPE = VoidHeartRenderTypes.wraithHusk(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/gathering_hand.png"));

    private static final float PX = 1 / 16F;

    /** Ticks the hands take to rise out of the ground, the fingers to close once they are halfway up, to open after the last pass, and to sink. */
    private static final float RISE_TICKS  = 4;
    private static final float GRIP_TICKS  = 3;
    private static final float OPEN_TICKS  = 3;
    private static final float SINK_TICKS  = 5;
    /** Ticks with no wraith called before the hands let go, so a gap between two turns never opens them. */
    private static final float GRACE_TICKS = 2;
    /** How far under the ground they start and end, in pixels. */
    private static final float DEPTH_PX    = 16;
    /** How much more they fray while all but under the ground, and how tall the ink frays over, from the ground up, in blocks. */
    private static final float BURIED_FRAY = 0.3F;
    private static final float FRAY_OVER   = 0.2F;
    /** How much their rims flare, as a wraith's do when called, so their edges stand out of the stain. */
    private static final float FLARE       = 0.35F;
    /** How far the claws turn to pale bone, so each finger ends in a pale point and three read apart rather than one paw. */
    private static final float CLAW_PALE   = 1.0F;

    /** How many hands, at least and at most, and how far each turns from being evenly spread round the foe, in turns either way. */
    private static final int   HANDS_MIN    = 2;
    private static final int   HANDS_MAX    = 3;
    private static final float ANGLE_JITTER = 0.08F;
    /** Where the wrist is: out from the foe's side, and up, at most a share of the foe's height so it stays below the knee, give or take. */
    private static final float WRIST_OUT_PX    = 2;
    private static final float WRIST_UP_PX     = 3;
    private static final float WRIST_MOST      = 0.3F;
    private static final float WRIST_JITTER_PX = 1;
    /** The elbow, just over the ground, and the shoulder, under it. */
    private static final float ELBOW_OUT_PX     = 8;
    private static final float ELBOW_UP_PX      = 3;
    private static final float SHOULDER_OUT_PX  = 10;
    private static final float SHOULDER_DOWN_PX = 9;
    /** How thick the arm's bones are. */
    private static final float ARM_PX           = 3;

    /** The palm, leaning in over the leg. */
    private static final float PALM_WIDTH_PX  = 5;
    private static final float PALM_LENGTH_PX = 4;
    private static final float PALM_THICK_PX  = 2;
    private static final float PALM_TILT      = 35 * Mth.DEG_TO_RAD;
    /** Three fingers of two joints and a claw, a pixel and a half apart at the knuckles and fanning out, curling round the leg as they close. */
    private static final float FINGER_GAP_PX    = 2.5F;
    private static final float FINGER_FIRST_PX  = 4;
    private static final float FINGER_SECOND_PX = 3;
    private static final float CLAW_PX          = 2;
    private static final float FINGER_SPREAD    = 18 * Mth.DEG_TO_RAD;
    private static final float CURL_OPEN        = 10 * Mth.DEG_TO_RAD;
    private static final float CURL_CLOSED      = 30 * Mth.DEG_TO_RAD;
    private static final float CLAW_HOOK        = 45 * Mth.DEG_TO_RAD;
    /** The thumb, off the palm's side, swinging in as the hand closes. */
    private static final float THUMB_FIRST_PX  = 3;
    private static final float THUMB_SECOND_PX = 2;
    private static final float THUMB_OPEN      = 55 * Mth.DEG_TO_RAD;
    private static final float THUMB_CLOSED    = 20 * Mth.DEG_TO_RAD;
    /** How much the closed fingers tremble as they hold, and how fast. */
    private static final float TREMBLE       = 5 * Mth.DEG_TO_RAD;
    private static final float TREMBLE_SPEED = 0.9F;

    private static final Map<Integer, Grip> GRIPS = new HashMap<>();

    private static final class Grip
    {
        private final double born;
        private final long   seed;
        private       double heldUntil;
        private       Vec3   at;
        private       float  width;
        private       float  height;

        private Grip(double born, long seed)
        {
            this.born = born;
            this.seed = seed;
        }
    }

    private GatheringHands()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft ->
        {
            var level = minecraft.level;
            if (level == null)
            {
                GRIPS.clear();
                return;
            }
            double now = BlightSeepRender.clock(0);
            for (var entity : level.entitiesForRendering())
            {
                if (!(entity instanceof HarvestWraith wraith) || wraith.stoopFoeId() < 0 || wraith.phase() != Harvest.Phase.FIGHTING)
                    continue;
                int foe = wraith.stoopFoeId();
                GRIPS.computeIfAbsent(foe, id -> new Grip(now, (long) id * 0x9E3779B97F4A7C15L)).heldUntil = now;
            }
            GRIPS.values().removeIf(grip -> now > grip.heldUntil + GRACE_TICKS + OPEN_TICKS + SINK_TICKS);
        });
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (GRIPS.isEmpty() || level == null)
            return;
        var levelState = context.levelState();
        float partial = levelState.worldPartialTicks;
        double now = BlightSeepRender.clock(partial);
        var camera = levelState.cameraRenderState.pos;
        for (var entry : GRIPS.entrySet())
        {
            var grip = entry.getValue();
            if (level.getEntity(entry.getKey()) instanceof LivingEntity foe)
            {
                grip.at = foe.getPosition(partial);
                grip.width = foe.getBbWidth();
                grip.height = foe.getBbHeight();
            }
        }
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (var grip : GRIPS.values())
            {
                if (grip.at != null)
                    hands(pose, buffer, grip, grip.at.subtract(camera), now);
            }
        });
    }

    private static void hands(PoseStack.Pose pose, VertexConsumer buffer, Grip grip, Vec3 feet, double now)
    {
        var random = new java.util.Random(grip.seed);
        int count = HANDS_MIN + random.nextInt(HANDS_MAX - HANDS_MIN + 1);
        float turn = random.nextFloat();

        double age = now - grip.born;
        double released = now - grip.heldUntil - GRACE_TICKS;
        float rise = ease((float) (age / RISE_TICKS));
        float grasp = Mth.clamp((float) ((age - RISE_TICKS / 2) / GRIP_TICKS), 0, 1);
        float open = released > 0 ? Mth.clamp((float) (released / OPEN_TICKS), 0, 1) : 0;
        float sink = released > OPEN_TICKS ? ease((float) ((released - OPEN_TICKS) / SINK_TICKS)) : 0;
        float closed = grasp * (1 - open);
        float lift = -(1 - rise + sink) * DEPTH_PX * PX;
        // The ink's fray in the tint's red and where the ground is and how tall it frays over in the overlay, as the wraiths carry them
        var ink = new Ink(ARGB.color(255, (int) (Mth.clamp((1 - rise + sink) * BURIED_FRAY, 0, 1) * 255), (int) (FLARE * 255), 255),
                Mth.clamp((int) Math.round(feet.y * 64) + 32768, 0, 0xFFFF) | Math.round(FRAY_OVER * 64) << 16);

        float side = grip.width / 2;
        float wristUp = Math.min(WRIST_UP_PX * PX, grip.height * WRIST_MOST);
        var origin = new Vector3f((float) feet.x, (float) feet.y + lift, (float) feet.z);
        for (var hand = 0; hand < count; hand++)
        {
            float angle = (turn + (hand + (random.nextFloat() - 0.5F) * 2 * ANGLE_JITTER) / count) * Mth.TWO_PI;
            float wrist = wristUp + (random.nextFloat() - 0.5F) * 2 * WRIST_JITTER_PX * PX;
            float tremble = Mth.sin((float) now * TREMBLE_SPEED + hand * 2.1F + turn * 9) * TREMBLE * closed;
            hand(pose, buffer, ink, origin, angle, side, wrist, closed, tremble, hand * 5 + (int) (turn * 16));
        }
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }

    /** One hand: its arm out of the ground to the elbow and in to the wrist, then the palm over the leg and the fingers closing round it. */
    private record Ink(int tint, int body)
    {
        /** The same ink turned this far to pale bone. */
        Ink pale(float pale)
        {
            return new Ink(ARGB.color(ARGB.alpha(tint), ARGB.red(tint), ARGB.green(tint), (int) ((1 - pale) * 255)), body);
        }
    }

    private static void hand(PoseStack.Pose pose, VertexConsumer buffer, Ink ink, Vector3f origin, float angle, float side, float wristUp, float closed, float tremble,
                             int texel)
    {
        var out = new Vector3f(Mth.cos(angle), 0, Mth.sin(angle));
        var across = new Vector3f(-out.z, 0, out.x);
        var up = new Vector3f(0, 1, 0);

        var shoulder = at(origin, out, side + SHOULDER_OUT_PX * PX, -SHOULDER_DOWN_PX * PX);
        var elbow = at(origin, out, side + ELBOW_OUT_PX * PX, ELBOW_UP_PX * PX);
        var wrist = at(origin, out, side + WRIST_OUT_PX * PX, wristUp);
        bone(pose, buffer, ink, shoulder, elbow, across, ARM_PX, ARM_PX, texel);
        bone(pose, buffer, ink, elbow, wrist, across, ARM_PX, ARM_PX, texel + 3);

        // Up and in over the leg; turning about the hand's across axis turns up toward the leg
        var palmAlong = turned(up, across, PALM_TILT);
        var palmTop = new Vector3f(palmAlong).mul(PALM_LENGTH_PX * PX).add(wrist);
        bone(pose, buffer, ink, wrist, palmTop, across, PALM_WIDTH_PX, PALM_THICK_PX, texel + 7);

        float curl = Mth.lerp(closed, CURL_OPEN, CURL_CLOSED) + tremble;
        var claws = ink.pale(CLAW_PALE);
        for (var finger = -1; finger <= 1; finger++)
        {
            var base = new Vector3f(across).mul(finger * FINGER_GAP_PX * PX).add(palmTop);
            var spread = turned(palmAlong, new Vector3f(palmAlong).cross(across).normalize(), finger * FINGER_SPREAD);
            var first = turned(spread, across, curl);
            var knuckle = new Vector3f(first).mul(FINGER_FIRST_PX * PX).add(base);
            bone(pose, buffer, ink, base, knuckle, across, 1, 1, texel + 9 + finger);
            var second = turned(spread, across, curl * 2);
            var tip = new Vector3f(second).mul(FINGER_SECOND_PX * PX).add(knuckle);
            bone(pose, buffer, ink, knuckle, tip, across, 1, 1, texel + 11 + finger);
            var claw = turned(spread, across, curl * 2 + CLAW_HOOK);
            bone(pose, buffer, claws, tip, new Vector3f(claw).mul(CLAW_PX * PX).add(tip), across, 1, 1, texel + 13 + finger);
        }

        // Off the palm's side near the wrist, swinging in across the leg as the hand closes
        var thumbBase = new Vector3f(across).mul(-(PALM_WIDTH_PX / 2 + 0.5F) * PX).add(new Vector3f(palmAlong).mul(PX)).add(wrist);
        var thumbAway = Mth.lerp(closed, THUMB_OPEN, THUMB_CLOSED);
        var thumbDir = new Vector3f(palmAlong).mul(Mth.cos(thumbAway)).add(new Vector3f(across).mul(-Mth.sin(thumbAway)));
        var thumbFirst = turned(thumbDir, across, curl * 0.5F);
        var thumbJoint = new Vector3f(thumbFirst).mul(THUMB_FIRST_PX * PX).add(thumbBase);
        bone(pose, buffer, ink, thumbBase, thumbJoint, across, 1, 1, texel + 15);
        var thumbSecond = turned(thumbDir, across, curl);
        bone(pose, buffer, ink, thumbJoint, new Vector3f(thumbSecond).mul(THUMB_SECOND_PX * PX).add(thumbJoint), across, 1, 1, texel + 17);
    }

    private static Vector3f at(Vector3f origin, Vector3f out, float outward, float up)
    {
        return new Vector3f(out).mul(outward).add(origin).add(0, up, 0);
    }

    /** The direction turned about an axis by the angle, right-handed. */
    private static Vector3f turned(Vector3f direction, Vector3f axis, float angle)
    {
        return new Vector3f(direction).rotateAxis(angle, axis.x, axis.y, axis.z);
    }

    /**
     * A bone from one point to another, a box this many pixels wide across the hand and this many thick, its faces listed counter-clockwise seen from
     * outside and textured a pixel to a pixel from a place in the sheet picked by its number.
     */
    private static void bone(PoseStack.Pose pose, VertexConsumer buffer, Ink ink, Vector3f from, Vector3f to, Vector3f across, float widthPx, float thickPx, int texel)
    {
        var along = new Vector3f(to).sub(from);
        float length = along.length();
        if (length < 1.0E-4F)
            return;
        along.div(length);
        var thick = new Vector3f(across).cross(along).normalize();
        var wide = new Vector3f(along).cross(thick).normalize();
        float halfW = widthPx * PX / 2, halfT = thickPx * PX / 2;

        Vector3f[] corner = new Vector3f[8];
        for (var i = 0; i < 8; i++)
        {
            float x = (i & 1) == 0 ? -halfW : halfW;
            float y = (i & 2) == 0 ? 0 : length;
            float z = (i & 4) == 0 ? -halfT : halfT;
            corner[i] = new Vector3f(from).add(new Vector3f(wide).mul(x)).add(new Vector3f(along).mul(y)).add(new Vector3f(thick).mul(z));
        }
        float lengthPx = Math.max(1, Math.round(length / PX));
        // Corners by bit: 1 is +wide, 2 is +along, 4 is +thick, so wide, along and thick are right-handed
        face(pose, buffer, ink, corner[4], corner[5], corner[7], corner[6], thick, widthPx, lengthPx, texel);
        face(pose, buffer, ink, corner[1], corner[0], corner[2], corner[3], new Vector3f(thick).negate(), widthPx, lengthPx, texel + 1);
        face(pose, buffer, ink, corner[5], corner[1], corner[3], corner[7], wide, thickPx, lengthPx, texel + 2);
        face(pose, buffer, ink, corner[0], corner[4], corner[6], corner[2], new Vector3f(wide).negate(), thickPx, lengthPx, texel + 3);
        face(pose, buffer, ink, corner[6], corner[7], corner[3], corner[2], along, widthPx, thickPx, texel + 4);
        face(pose, buffer, ink, corner[0], corner[1], corner[5], corner[4], new Vector3f(along).negate(), widthPx, thickPx, texel + 5);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Ink ink, Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f normal, float widthPx, float heightPx,
                             int texel)
    {
        float u0 = Math.floorMod(texel * 5, 13) / 16F, v0 = Math.floorMod(texel * 3, 11) / 16F;
        float u1 = u0 + Math.min(widthPx, 3) / 16F, v1 = v0 + Math.min(heightPx, 5) / 16F;
        vertex(pose, buffer, ink, a, u0, v1, normal);
        vertex(pose, buffer, ink, b, u1, v1, normal);
        vertex(pose, buffer, ink, c, u1, v0, normal);
        vertex(pose, buffer, ink, d, u0, v0, normal);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Ink ink, Vector3f at, float u, float v, Vector3f normal)
    {
        buffer.addVertex(pose, at.x, at.y, at.z)
                .setColor(ink.tint())
                .setUv(u, v)
                .setOverlay(ink.body())
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }
}
