package net.voxelindustry.voidheart.client.render.palatine.quickening;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.palatine.PalatineBreathClient;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.palatine.SoftGlow;
import net.voxelindustry.voidheart.client.render.palatine.quickening.QuickShape.Matter;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart.State;
import net.voxelindustry.voidheart.common.content.palatine.quickening.Quickening;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningForms;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningMove;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningPhase;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.client.render.palatine.quickening.QuickShape.curve;
import static net.voxelindustry.voidheart.client.render.palatine.quickening.QuickShape.mix;
import static net.voxelindustry.voidheart.client.render.palatine.quickening.QuickShape.round;

/**
 * What grows at the Seat's foot: two halves of a black crystal hung over the dais, a figure of the void curled up between them that shows once they open, and
 * its limbs, reaching out of it to the floor, soft at first with veins beating in them, then plated in crystal. Whole, the crystal bursts and it stands up.
 * Per frame: 10 columns, about 14 pieces of the figure, up to about 25 pieces a limb, and while its tail closes in up to 200 pieces of its rings.
 */
public class QuickeningRender extends EntityRenderer<Quickening, QuickeningRender.Shown>
{
    /** How far it is drawn from its middle. */
    private static final double REACH = 48;
    private static final int    PARTS = QuickPart.values().length;

    // Its crystal: columns to a half, how far out they stand, how low and how high they run, and how far a half swings
    private static final int   COLUMNS = 5;
    private static final float COLUMNS_OUT = 2.7F, LOWEST = -0.8F, WAIST = 5.5F, HIGHEST = 19, SWING = 62, HINGE = -2.6F;

    /** How much higher its limbs hang from it once it stands, and how far aside its arms draw from before its open crystal, in degrees. */
    private static final float LIFT = 11, PARTS_BY = 30;

    // Its limbs: how long they take to reach the floor, to set and to go
    private static final float REACHES = 50, SETS = 14, GOES = 16;
    private static final int   PALE = 0xFFE9DDFF;

    public static class Shown extends EntityRenderState
    {
        QuickeningPhase phase = QuickeningPhase.SLEEP;
        float phaseTime, open, burst, risen, presence, hurt, floor, yaw;
        @Nullable QuickeningMove move;
        float moveTime;
        boolean hardMove;
        /** Where the claw's mark is or the blade starts from, in degrees to its right, and how far out the mark is. */
        float aimAt, aimFar;
        /** How far each limb has reached, how full it has grown, how much of it is crystal and how much is there. */
        final float[] reach = new float[PARTS], full = new float[PARTS], hard = new float[PARTS], there = new float[PARTS], flash = new float[PARTS];
    }

    public QuickeningRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public Shown createRenderState()
    {
        return new Shown();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Quickening quickening, float partialTicks)
    {
        return super.getBoundingBoxForCulling(quickening, partialTicks).inflate(REACH, 16, REACH);
    }

    @Override
    public void extractRenderState(Quickening quickening, Shown state, float partialTicks)
    {
        super.extractRenderState(quickening, state, partialTicks);
        state.phase = quickening.phase();
        state.phaseTime = quickening.phaseTime(partialTicks);
        state.presence = quickening.presence(partialTicks);
        state.hurt = quickening.hurtTime > 0 ? quickening.hurtTime / 10F : 0;
        state.yaw = quickening.getYRot();
        state.open = switch (state.phase)
        {
            case GAPE, FINISHED -> Mth.smoothstep(Mth.clamp(state.phaseTime / 14, 0, 1));
            default -> quickening.phaseBefore() == QuickeningPhase.GAPE ? 1 - Mth.smoothstep(Mth.clamp(state.phaseTime / 14, 0, 1)) : 0;
        };
        if (quickening.deathTime > 0)
            state.open = Math.max(state.open, 1);
        state.burst = state.phase == QuickeningPhase.FINISHED ? Mth.clamp((state.phaseTime - 16) / 30, 0, 1) : 0;
        state.risen = state.phase == QuickeningPhase.FINISHED ? Mth.smoothstep(Mth.clamp((state.phaseTime - 14) / 60, 0, 1)) : 0;
        state.floor = (float) (floor(quickening) - quickening.getPosition(partialTicks).y);
        state.move = quickening.move();
        state.moveTime = quickening.moveTime(partialTicks);
        state.hardMove = quickening.isHardMove();
        var aim = quickening.aim();
        if (state.move == QuickeningMove.SWEEP)
            state.aimAt = (float) aim.x;
        else if (state.move == QuickeningMove.CLAW)
        {
            state.aimFar = (float) Math.hypot(aim.x - state.x, aim.z - state.z);
            state.aimAt = (float) (Math.toDegrees(Math.atan2(-(aim.x - state.x), aim.z - state.z)) - state.yaw);
        }
        double phase = PalatineBreathClient.cameraPhase(state.x, state.z, partialTicks);
        for (var part : QuickPart.values())
        {
            int n = part.ordinal();
            var is = quickening.limb(part);
            float time = quickening.limbTime(part, partialTicks);
            state.flash[n] = 0;
            switch (is)
            {
                case SOFT ->
                {
                    state.reach[n] = Mth.smoothstep(Mth.clamp(time / REACHES, 0, 1));
                    state.full[n] = Mth.clamp(0.45F + time / 700, 0.45F, 1);
                    // Crystal creeps down it as the wave that sets it comes near
                    state.hard[n] = Double.isNaN(phase) ? 0 : (float) Mth.clamp((phase - 0.72) / 0.28, 0, 1) * 0.6F * Mth.clamp((time - REACHES) / 40, 0, 1);
                    state.there[n] = 1;
                }
                case HARD ->
                {
                    boolean grew = quickening.limbBefore(part) == State.SOFT;
                    state.reach[n] = grew ? 1 : Mth.smoothstep(Mth.clamp(time / 20, 0, 1));
                    state.full[n] = 1;
                    state.hard[n] = Mth.clamp(0.6F + time / SETS * 0.4F, 0, 1);
                    state.there[n] = 1;
                    state.flash[n] = Mth.clamp(1 - time / SETS, 0, 1);
                }
                case ABSENT ->
                {
                    boolean went = quickening.limbBefore(part) != State.ABSENT && time < GOES;
                    state.reach[n] = went ? 1 - Mth.square(time / GOES) * 0.7F : 0;
                    state.there[n] = went ? 1 - time / GOES : 0;
                    state.full[n] = 0.8F;
                    state.hard[n] = 0;
                    state.flash[n] = went ? Mth.clamp(1 - time / 5, 0, 1) : 0;
                }
            }
        }
    }

    /** The height of the floor its limbs stand on. */
    private static double floor(Quickening quickening)
    {
        if (SeatFoot.holds(quickening.getX(), quickening.getY(), quickening.getZ()))
            return SeatFoot.FLOOR;
        var from = quickening.position().add(0, 1, 0);
        return quickening.level().clip(new ClipContext(from, from.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, quickening)).getLocation().y;
    }

    @Override
    public void submit(Shown state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z)).rotateY((float) Math.toRadians(state.yaw));
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.QUICKENING, (pose, buffer) ->
        {
            var shape = new QuickShape(pose, buffer, eye);
            crystal(state, shape);
            figure(state, shape);
            claw(state, shape);
            wings(state, shape);
            arms(state, shape);
            tail(state, shape);
            glaive(state, shape);
        });
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) -> marks(state, pose, buffer));
        poseStack.popPose();

        // The heart's light, once its crystal is open or it is about to be
        float glow = Math.max(state.open, state.phase == QuickeningPhase.SLEEP ? 0.12F + 0.08F * Mth.sin(state.ageInTicks * 0.09F) : 0) * state.presence * (1 - 0.6F * state.risen);
        if (glow <= 0.01F)
            return;
        var heart = heart(state);
        double turn = Math.toRadians(-state.yaw), cos = Math.cos(turn), sin = Math.sin(turn);
        double x = heart.x * cos + heart.z * sin, z = heart.z * cos - heart.x * sin;
        double dx = state.x + x - camera.pos.x, dy = state.y + heart.y - camera.pos.y, dz = state.z + z - camera.pos.z;
        float beat = 0.8F + 0.2F * Mth.sin(state.ageInTicks * 0.35F);
        poseStack.pushPose();
        poseStack.translate(x - dx, heart.y - dy, z - dz);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
                SoftGlow.draw(pose, buffer, dx, dy, dz, new float[] { 0, 1.2F, 3, 6 }, new float[] { 0.55F * glow * beat, 0.3F * glow * beat, 0.09F * glow, 0 }, PALE));
        poseStack.popPose();
    }

    // Its crystal

    private static void crystal(Shown state, QuickShape shape)
    {
        float presence = state.presence * (1 - state.burst);
        if (presence <= 0)
            return;
        float wake = state.phase == QuickeningPhase.HANG ? Mth.clamp(1 - state.phaseTime / 12, 0, 1) * 0.5F : 0;
        shape.as(Matter.CRYSTAL, 0, 1, Math.max(state.hurt * 0.25F, wake), presence);
        for (int side = -1; side <= 1; side += 2)
        {
            float swing = (float) Math.toRadians(SWING * state.open) * side;
            for (int n = 0; n < COLUMNS; n++)
            {
                double at = side * (17 + n * 36.5);
                float odd = Mth.sin(n * 2.7F + side * 1.3F), wide = 0.92F + 0.16F * odd;
                float low = LOWEST + 1.1F * Mth.abs(Mth.sin(n * 1.9F + side)), high = HIGHEST - n * 0.9F + 1.6F * odd;
                float out = COLUMNS_OUT + 0.15F * odd;
                var foot = round(at + side * 4, out * 0.5, low);
                var waist = round(at, out, WAIST + odd * 0.8F);
                var neck = round(at - side * 2, out * 0.92, high * 0.72F);
                var tip = round(at - side * 6, out * 0.45, high);
                for (var place : new Vector3f[] { foot, waist, neck, tip })
                {
                    swung(place, swing);
                    if (state.burst > 0)
                    {
                        var away = new Vector3f(place.x, 0, place.z).normalize(state.burst * (9 + 4 * odd));
                        place.add(away).add(0, state.burst * (3 + 3 * odd) - 6 * state.burst * state.burst, 0);
                    }
                }
                shape.bar(foot, waist, 0.12F, wide);
                shape.bar(waist, neck, wide, wide * 0.8F);
                shape.bar(neck, tip, wide * 0.8F, 0.06F);
            }
        }
    }

    /** Swings a place about the hinge down its back. */
    private static void swung(Vector3f place, float angle)
    {
        place.z -= HINGE;
        place.rotateY(-angle);
        place.z += HINGE;
    }

    // What is in it

    private static Vector3f heart(Shown state)
    {
        return new Vector3f(0, Mth.lerp(state.risen, 7.4F, 23.5F), Mth.lerp(state.risen, 1.5F, 2.4F));
    }

    /** Curled up with its head bowed over its knees, or standing as it has risen. */
    private static void figure(Shown state, QuickShape shape)
    {
        if (state.open <= 0 && state.burst <= 0)
            return;
        float up = state.risen;
        float feet = Math.max(state.floor, -8);
        shape.as(Matter.BODY, 0, 1, state.hurt * 0.35F, state.presence);
        var hips = mix(new Vector3f(0, 3.4F, -0.9F), new Vector3f(0, 14, -0.6F), up);
        var chest = mix(new Vector3f(0, 7.4F, -0.4F), new Vector3f(0, 23.5F, 0), up);
        var neck = mix(new Vector3f(0, 9, 0.7F), new Vector3f(0, 28.4F, 0.5F), up);
        var brow = mix(new Vector3f(0, 8.6F, 2.5F), new Vector3f(0, 29.6F, 3.6F), up);
        var across = new Vector3f(1, 0, 0);
        float grown = 1 + 1.1F * up;
        shape.piece(hips, chest, 1 * grown, 0.75F * grown, 1.55F * grown, 0.95F * grown, across);
        shape.piece(chest, neck, 1.55F * grown, 0.95F * grown, 0.65F * grown, 0.6F * grown, across);
        // A long skull, narrow at its nape and its chin
        var crown = mix(neck, brow, 0.55F).add(0, 0.55F * grown, 0);
        shape.piece(neck, crown, 0.45F * grown, 0.45F * grown, 0.85F * grown, 0.8F * grown, across);
        shape.piece(crown, brow, 0.85F * grown, 0.8F * grown, 0.38F * grown, 0.4F * grown, across);
        for (int side = -1; side <= 1; side += 2)
        {
            var hip = new Vector3f(side * 0.6F * grown, hips.y, hips.z);
            var knee = mix(new Vector3f(side * 1.15F, 6, 2.3F), new Vector3f(side * 2.6F, (14 + feet) / 2 + 1, 1.6F), up);
            var foot = mix(new Vector3f(side * 0.9F, 2.2F, 2), new Vector3f(side * 2.8F, feet, 0), up);
            shape.bar(hip, knee, 0.6F * grown, 0.5F * grown);
            shape.bar(knee, foot, 0.5F * grown, 0.28F * grown);
            var shoulder = new Vector3f(side * 1.6F * grown, chest.y + 0.5F * grown, chest.z);
            var elbow = mix(new Vector3f(side * 2.1F, 5.2F, 1.2F), new Vector3f(side * 7.5F, 18, -0.6F), up);
            var hand = mix(new Vector3f(side * 0.3F, 5.1F, 3.1F), new Vector3f(side * 9, 11, 3), up);
            shape.bar(shoulder, elbow, 0.45F * grown, 0.38F * grown);
            shape.bar(elbow, hand, 0.38F * grown, 0.2F * grown);
        }
        float beat = 0.8F + 0.2F * Mth.sin(state.ageInTicks * 0.35F);
        shape.as(Matter.BODY, 0, 0, beat, state.presence);
        var heart = heart(state);
        for (int way = -1; way <= 1; way += 2)
            shape.piece(heart, new Vector3f(heart).add(0, way * 0.85F, 0), 0.4F, 0.4F, 0.06F, 0.06F, new Vector3f(1, 0, 1));
        // Its eyes open only once it is whole
        float eyes = Mth.clamp((state.phaseTime - 60) / 6, 0, 1) * (state.phase == QuickeningPhase.FINISHED ? 1 : 0);
        if (eyes <= 0)
            return;
        for (int side = -1; side <= 1; side += 2)
        {
            // Slanted down toward each other, on the front of its brow
            var eye = new Vector3f(side * 0.95F, 30.1F, 3.3F);
            shape.piece(new Vector3f(eye).add(-side * 0.55F, -0.22F, 0.35F), new Vector3f(eye).add(side * 0.5F, 0.2F, 0), 0.24F * eyes, 0.3F, 0.1F * eyes, 0.3F, new Vector3f(0, 1, 0));
        }
    }

    // Its limbs

    private static float sway(Shown state, float seed, float much)
    {
        return Mth.sin(state.ageInTicks * 0.055F + seed) * much;
    }

    /** Draws a limb down a curve as far as it has reached, plated as far as it is crystal. */
    private static void limb(Shown state, QuickPart part, QuickShape shape, Vector3f root, Vector3f one, Vector3f two, Vector3f tip, int pieces, float thick, float thin)
    {
        int n = part.ordinal();
        float reach = state.reach[n], there = state.there[n] * state.presence, full = 0.55F + 0.45F * state.full[n];
        if (reach <= 0 || there <= 0)
            return;
        float hard = state.hard[n], soft = 1 - Mth.clamp(hard * 1.4F, 0, 1), white = Math.max(state.flash[n] * 0.7F, 0);
        var from = root;
        for (int piece = 0; piece < pieces; piece++)
        {
            float a = piece / (float) pieces, b = (piece + 1) / (float) pieces;
            var to = curve(root, one, two, tip, b * reach);
            float wideA = Mth.lerp(a, thick, thin) * full, wideB = Mth.lerp(b, thick, thin) * full;
            shape.as(Matter.BODY, soft, 1, white, there);
            shape.bar(from, to, wideA, wideB);
            // Plates from its root down, each a little proud of it and short of the joints
            float plated = Mth.clamp(hard * (pieces + 1) - piece, 0, 1);
            if (plated > 0.02F)
            {
                shape.as(Matter.CRYSTAL, 0, 1, white, there);
                shape.bar(mix(from, to, 0.12F), mix(from, to, 0.12F + 0.74F * plated), wideA * 1.34F, wideB * 1.22F);
            }
            from = to;
        }
    }

    private static boolean shows(Shown state, QuickPart part)
    {
        return state.reach[part.ordinal()] > 0 && state.there[part.ordinal()] > 0 && state.presence > 0;
    }

    /** What the ends of a limb are made of. */
    private static void ends(Shown state, QuickPart part, QuickShape shape)
    {
        int n = part.ordinal();
        shape.as(state.hard[n] > 0.7F ? Matter.CRYSTAL : Matter.BODY, 1 - state.hard[n], 1, state.flash[n] * 0.7F, state.there[n] * state.presence);
    }

    private static void claw(Shown state, QuickShape shape)
    {
        if (!shows(state, QuickPart.CLAW))
            return;
        double at = QuickPart.CLAW.bearing();
        float far = (float) QuickPart.OUT, high = state.floor + 0.5F + Math.abs(sway(state, 1, 0.3F)), spread = 0.7F, up = 0;
        if (state.move == QuickeningMove.CLAW)
        {
            float time = state.moveTime, back = Mth.smoothstep(Mth.clamp((time - (state.hardMove ? QuickeningForms.RAKE_TO : QuickeningForms.LIFT)) / 14, 0, 1));
            float toMark = Mth.smoothstep(Mth.clamp((time - QuickeningForms.AIMED) / 9, 0, 1)) * (1 - back);
            float raised = Mth.smoothstep(Mth.clamp(time / 14, 0, 1)), falls = Mth.clamp((time - QuickeningForms.SLAM + 4) / 4, 0, 1);
            up = raised * (1 - falls * falls);
            double raked = state.hardMove && time > QuickeningForms.LIFT ? QuickeningForms.raked(time) : 0;
            at = Mth.lerp(toMark, at, at + Mth.wrapDegrees(state.aimAt + raked - at));
            far = Mth.lerp(toMark, far, state.aimFar);
            high = state.floor + 0.5F + 17 * up + (state.hardMove && time > QuickeningForms.LIFT - 6 && time < QuickeningForms.RAKE_FROM ? 1.2F : 0);
            spread = 0.7F + 0.5F * up;
        }
        var palm = round(at, far, high);
        var root = round(QuickPart.CLAW.bearing(), 2.2, 9.5 + LIFT * state.risen);
        limb(state, QuickPart.CLAW, shape, root, round(at, far * 0.2, 16 + far * 0.15F + up * 6 + LIFT * state.risen), round(at, far * 0.85, high + 11 + up * 3), new Vector3f(palm).add(0, 1.1F, 0), 7, 1.25F, 0.75F);
        if (state.reach[QuickPart.CLAW.ordinal()] < 0.95F)
            return;
        ends(state, QuickPart.CLAW, shape);
        for (int n = 0; n < 5; n++)
        {
            double turn = at + (n - 2) * 34;
            var outward = round(turn, 1, 0);
            var knuckle = new Vector3f(palm).fma(1.6F * spread + 0.4F, outward).add(0, 1.5F, 0);
            var tip = new Vector3f(palm).fma(3.1F * spread + 0.5F, outward).add(0, -0.45F - up * 1.4F, 0);
            shape.bar(new Vector3f(palm).add(0, 1, 0), knuckle, 0.5F, 0.42F);
            shape.bar(knuckle, tip, 0.42F, 0.04F);
        }
    }

    private static void wings(Shown state, QuickShape shape)
    {
        if (!shows(state, QuickPart.WINGS))
            return;
        // Folded down to the floor behind it, or drawn back and beating
        float spread = 0, beat = 0;
        if (state.move == QuickeningMove.GALE)
        {
            float until = state.hardMove ? QuickeningForms.GALE_HARD : QuickeningForms.GALE_SOFT;
            spread = Mth.smoothstep(Mth.clamp(state.moveTime / 26, 0, 1)) * (1 - Mth.smoothstep(Mth.clamp((state.moveTime - until) / 12, 0, 1)));
            beat = state.moveTime < QuickeningForms.GALE_FROM ? -Mth.clamp((state.moveTime - 16) / 16, 0, 1) : Mth.sin((state.moveTime - QuickeningForms.GALE_FROM) * 0.5F - 1.2F) * spread;
        }
        spread = Math.max(spread, state.risen);
        int part = QuickPart.WINGS.ordinal();
        float reach = state.reach[part], breathes = sway(state, 3, 0.35F);
        for (int side = -1; side <= 1; side += 2)
        {
            float lift = LIFT * state.risen;
            var root = new Vector3f(side * 1.1F, 11.5F + lift, -2.3F);
            var wrist = mix(new Vector3f(side * (4.6F + breathes), 16.5F + lift, -7), new Vector3f(side * 14, 20 + beat * 3 + lift, -2 + beat * 5), spread);
            var elbow = mix(new Vector3f(side * 3.4F, 19 + lift, -3.5F), new Vector3f(side * 7, 17 + beat + lift, -4), spread);
            limb(state, QuickPart.WINGS, shape, root, elbow, elbow, wrist, 4, 0.8F, 0.5F);
            if (reach < 0.4F)
                continue;
            float hung = Mth.clamp((reach - 0.4F) / 0.6F, 0, 1);
            ends(state, QuickPart.WINGS, shape);
            for (int feather = 0; feather < 7; feather++)
            {
                float along = 0.3F + feather / 6F * 0.7F;
                var from = curve(root, elbow, elbow, wrist, along);
                var folded = new Vector3f(side * (0.8F + feather * 0.45F + breathes * along), state.floor + 0.2F + (6 - feather) * 0.9F, -8.2F - feather * 0.85F);
                double fan = Math.toRadians(-62 + feather * 19);
                float length = 9 + feather * 1.3F;
                var wide = new Vector3f(from).add((float) (side * Math.cos(fan) * length * 0.75F), (float) (Math.sin(fan) * length) - 1.5F, -1.5F + beat * 6);
                var to = mix(from, mix(folded, wide, spread), hung);
                var middle = mix(from, to, 0.55F).add(side * 0.4F, 0.6F, -0.4F);
                var flat = new Vector3f(side, 0, Mth.lerp(spread, -1.6F, 0.2F));
                shape.piece(from, middle, 0.35F, 0.14F, 0.85F, 0.16F, flat);
                shape.piece(middle, to, 0.85F, 0.16F, 0.05F, 0.05F, flat);
            }
        }
    }

    private static void arms(Shown state, QuickShape shape)
    {
        if (!shows(state, QuickPart.ARMS))
            return;
        float sunk = 0;
        if (state.move == QuickeningMove.HANDS)
        {
            float ticks = QuickeningMove.HANDS.ticks(state.hardMove);
            sunk = Mth.smoothstep(Mth.clamp((state.moveTime - 2) / 8, 0, 1)) * (1 - Mth.smoothstep(Mth.clamp((state.moveTime - ticks + 12) / 10, 0, 1)));
        }
        for (int n = 0; n < 6; n++)
        {
            float to = (n - 2.5F) * 9.5F + (n < 3 ? -1 : 1) * PARTS_BY * state.open, seed = n * 1.7F;
            float out = (float) QuickPart.OUT + (n % 2 == 0 ? 0.9F : -1) + sway(state, seed, 0.3F);
            float low = state.floor + 0.35F - sunk * 3.2F;
            var root = round(to * 0.6, 2.4, 4.5F + n % 3 * 1.6F + LIFT * state.risen);
            var hand = round(to, out, low);
            float bow = 5 + n % 3 * 1.4F + sway(state, seed + 1, 0.5F);
            limb(state, QuickPart.ARMS, shape, root, round(to * 1.2, 6, 7 + bow + LIFT * state.risen), round(to * 1.1, out - 1.5, low + bow), hand, 5, 0.6F, 0.36F);
            if (state.reach[QuickPart.ARMS.ordinal()] < 0.95F)
                continue;
            ends(state, QuickPart.ARMS, shape);
            for (int finger = -2; finger <= 2; finger++)
            {
                var tip = round(to, out, low).add(round(to + finger * 26, 1.25, -0.25));
                var knuckle = round(to, out, low).add(round(to + finger * 26, 0.65, 0.35));
                shape.bar(hand, knuckle, 0.22F, 0.16F);
                shape.bar(knuckle, tip, 0.16F, 0.03F);
            }
        }
    }

    private static void tail(Shown state, QuickShape shape)
    {
        if (!shows(state, QuickPart.COILS))
            return;
        double at = QuickPart.COILS.bearing();
        float sunk = 0;
        if (state.move == QuickeningMove.COIL)
        {
            float ticks = QuickeningMove.COIL.ticks(state.hardMove);
            sunk = Mth.smoothstep(Mth.clamp((state.moveTime - 3) / 14, 0, 1)) * (1 - Mth.smoothstep(Mth.clamp((state.moveTime - ticks + 12) / 12, 0, 1)));
            rings(state, shape);
        }
        // Down out of the crystal and round on the floor to its end
        float low = state.floor + 0.9F - sunk * 3.4F;
        limb(state, QuickPart.COILS, shape, round(at, 1.8, 2.5 + LIFT * state.risen), round(at - 8, 7, 7 - sunk * 3 + LIFT * 0.5 * state.risen), round(at - 4, 9, low), round(at, 13, low), 5, 1.35F, 1.05F);
        if (state.reach[QuickPart.COILS.ordinal()] < 0.95F)
            return;
        var from = round(at, 13, low);
        for (int n = 0; n < 6; n++)
        {
            float a = 1 - n / 6F, b = 1 - (n + 1) / 6F;
            double turn = at + (n + 1) * 10 + sway(state, n * 0.8F, 1.6F);
            var to = round(turn, 13 + Mth.sin(n * 1.1F) * 1.8F, low - (1 - b) * 0.55F);
            shape.as(Matter.BODY, 1 - state.hard[QuickPart.COILS.ordinal()], 1, state.flash[QuickPart.COILS.ordinal()] * 0.7F, state.there[QuickPart.COILS.ordinal()] * state.presence);
            shape.bar(from, to, 0.25F + 0.8F * a, 0.1F + 0.8F * b);
            if (state.hard[QuickPart.COILS.ordinal()] > 0.7F)
            {
                ends(state, QuickPart.COILS, shape);
                shape.bar(mix(from, to, 0.15F), mix(from, to, 0.8F), 0.32F + 1.05F * a, 0.2F + 1.0F * b);
            }
            from = to;
        }
    }

    /** The tail closing in under the floor, its back breaking it in a ring low enough to jump. */
    private static void rings(Shown state, QuickShape shape)
    {
        var matter = state.hardMove ? Matter.CRYSTAL : Matter.BODY;
        for (double far : QuickeningForms.coils(state.moveTime, state.hardMove))
        {
            float comes = (float) Mth.clamp((QuickeningForms.COIL_FAR - far) / 2, 0, 1) * (float) Mth.clamp((far - QuickeningForms.COIL_NEAR) / 2, 0, 1);
            int pieces = Math.max(10, (int) Math.round(far * 2 * Math.PI / 2.2));
            shape.as(matter, 0, 1, 0.12F, comes * state.presence);
            for (int n = 0; n < pieces; n++)
            {
                double turn = n * 360.0 / pieces, step = 360.0 / pieces;
                var place = round(turn, far, 0);
                float floor = state.floor + (Math.max(Math.abs(place.x), Math.abs(place.z)) < SeatFoot.DAIS + 0.5 ? SeatFoot.DAIS_TALL : 0);
                float hump = 0.5F + 0.18F * Mth.sin(n * 2.1F), tall = floor - 0.25F + hump * 0.5F;
                shape.piece(round(turn - step * 0.44, far, tall), round(turn + step * 0.44, far, tall), hump, 0.5F, hump, 0.5F, new Vector3f(0, 1, 0));
                // Spines along its back
                if (n % 3 == 0)
                    shape.bar(round(turn, far, tall + hump * 0.6F), round(turn, far + 0.45, tall + hump + 0.35F), 0.18F, 0.03F);
            }
        }
    }

    private static void glaive(Shown state, QuickShape shape)
    {
        if (!shows(state, QuickPart.GLAIVE))
            return;
        double at = QuickPart.GLAIVE.bearing();
        float level = 0;
        double turn = at;
        if (state.move == QuickeningMove.SWEEP)
        {
            float time = state.moveTime, end = QuickeningForms.SWEEP_FROM + QuickeningForms.SWEEP_TICKS;
            level = Mth.smoothstep(Mth.clamp((time - 4) / 18, 0, 1)) * (1 - Mth.smoothstep(Mth.clamp((time - end) / 12, 0, 1)));
            float drawn = Mth.smoothstep(Mth.clamp(time / 16, 0, 1));
            turn = at + Mth.wrapDegrees(state.aimAt - at) * drawn + QuickeningForms.swept(time);
        }
        float low = state.floor + 0.7F;
        // Resting point down on the floor before it, or laid level over it from its hand out
        var grip = mix(round(turn, 7.5, state.floor + 13), round(turn, 3, low + 1), level);
        var point = mix(round(turn, QuickPart.OUT, state.floor), round(turn, QuickeningForms.SWEEP_FAR, low), level);
        limb(state, QuickPart.GLAIVE, shape, round(at, 2, 10.5 + LIFT * state.risen), mix(round(at, 5, 16 + LIFT * state.risen), round(turn, 2, 11), level), mix(round(turn, 7, 17), round(turn, 4, 7), level), grip, 5, 0.95F, 0.6F);
        if (state.reach[QuickPart.GLAIVE.ordinal()] < 0.6F)
            return;
        blade(state, shape, grip, point, state.reach[QuickPart.GLAIVE.ordinal()]);
        if (state.move == QuickeningMove.SWEEP && state.hardMove && level > 0)
            blade(state, shape, round(turn + 180, 3, low + 1), mix(round(turn + 180, 4, low + 1), round(turn + 180, QuickeningForms.SWEEP_FAR, low), level), 1);
    }

    private static void blade(Shown state, QuickShape shape, Vector3f grip, Vector3f point, float reach)
    {
        float out = Mth.clamp((reach - 0.6F) / 0.4F, 0, 1);
        boolean sweeps = state.move == QuickeningMove.SWEEP && state.moveTime > QuickeningForms.SWEEP_FROM && state.moveTime < QuickeningForms.SWEEP_FROM + QuickeningForms.SWEEP_TICKS;
        int n = QuickPart.GLAIVE.ordinal();
        shape.as(state.hard[n] > 0.7F ? Matter.CRYSTAL : Matter.BODY, (1 - state.hard[n]) * 0.6F, 1, sweeps ? 0.25F : state.flash[n] * 0.7F, state.there[n] * state.presence);
        var up = new Vector3f(0, 1, 0);
        if (Math.abs(new Vector3f(point).sub(grip).normalize().y) > 0.7F)
            up.set(new Vector3f(point).sub(grip).mul(1, 0, 1)).normalize();
        var middle = mix(grip, point, 0.3F * out);
        shape.piece(grip, middle, 0.4F, 0.3F, 1.15F, 0.26F, up);
        shape.piece(middle, mix(grip, point, 0.75F * out), 1.15F, 0.26F, 0.85F, 0.2F, up);
        shape.piece(mix(grip, point, 0.75F * out), mix(grip, point, out), 0.85F, 0.2F, 0.04F, 0.05F, up);
    }

    // What it tells on the floor

    private static void marks(Shown state, PoseStack.Pose pose, VertexConsumer buffer)
    {
        if (state.move == QuickeningMove.CLAW && state.moveTime >= QuickeningForms.AIMED + 1 && state.moveTime < QuickeningForms.SLAM + 4)
        {
            float into = Mth.clamp((state.moveTime - QuickeningForms.AIMED) / (QuickeningForms.SLAM - QuickeningForms.AIMED), 0, 1);
            float shown = Mth.clamp((state.moveTime - QuickeningForms.AIMED) / 3, 0, 1) * Mth.clamp((QuickeningForms.SLAM + 4 - state.moveTime) / 4, 0, 1);
            var mark = round(state.aimAt, state.aimFar, floorAt(state, round(state.aimAt, state.aimFar, 0)));
            PixelRing.draw(pose, buffer, mark.x, mark.y, mark.z, (float) QuickeningForms.SLAM_RADIUS, shown * 0.9F);
            PixelRing.draw(pose, buffer, mark.x, mark.y, mark.z, (float) QuickeningForms.SLAM_RADIUS * (1 - into), shown * 0.6F);
        }
        if (state.move != QuickeningMove.SWEEP)
            return;
        // What the blade has just gone over, fading behind it, and before it goes a line where it starts
        float time = state.moveTime, warns = Mth.clamp(time / 10, 0, 1) * (time < QuickeningForms.SWEEP_FROM ? 1 : 0);
        double swept = QuickeningForms.swept(time);
        for (int blade = 0; blade < (state.hardMove ? 2 : 1); blade++)
        {
            double from = state.aimAt + blade * 180;
            if (warns > 0)
                sector(state, pose, buffer, from, from + 1.4, warns * 0.5F, warns * 0.5F);
            else if (swept < 360)
            {
                double back = Math.min(36, swept);
                for (int n = 0; n < 6; n++)
                    sector(state, pose, buffer, from + swept - back * (n + 1) / 6, from + swept - back * n / 6, 0.11F * (1 - (n + 1) / 6F), 0.11F * (1 - n / 6F));
            }
        }
    }

    private static float floorAt(Shown state, Vector3f at)
    {
        return state.floor + (Math.max(Math.abs(at.x), Math.abs(at.z)) < SeatFoot.DAIS + 0.5 ? SeatFoot.DAIS_TALL : 0);
    }

    private static void sector(Shown state, PoseStack.Pose pose, VertexConsumer buffer, double from, double to, float first, float last)
    {
        float high = state.floor + 0.05F, near = SeatFoot.DAIS + 1.5F, far = (float) QuickeningForms.SWEEP_FAR;
        int a = ARGB.color(Math.round(first * 255), PixelRing.PALE), b = ARGB.color(Math.round(last * 255), PixelRing.PALE);
        corner(pose, buffer, round(from, near, high), a);
        corner(pose, buffer, round(from, far, high), a);
        corner(pose, buffer, round(to, far, high), b);
        corner(pose, buffer, round(to, near, high), b);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, int color)
    {
        buffer.addVertex(pose, at.x, at.y, at.z).setColor(color);
    }
}
