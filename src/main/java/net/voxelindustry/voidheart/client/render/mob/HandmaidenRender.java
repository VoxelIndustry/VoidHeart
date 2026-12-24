package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.HandmaidenModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.HandmaidenRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Handmaiden;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenArms;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenSeat;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Handmaiden, laid about the stain it comes out of on whatever face that is, each hand turned by where it is and what it is at: flat on the stone, open
 * toward somebody, shut round them, or held out palm up. At work, violet threads run between the fingers of its upper two pairs, drawn as the Cantor's are
 * with {@link VoidHeartRenderTypes#MARKER}, 8 of {@value #THREAD_PIECES} pieces each at the most.
 */
public class HandmaidenRender extends MobRenderer<Handmaiden, HandmaidenRenderState, HandmaidenModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/handmaiden.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/handmaiden_glow.png");
    private static final RenderType FADING  = RenderTypes.entityCutoutDissolve(TEXTURE, PallbearerRender.KEEPER_FADE);
    private static final double     PAST    = 6;

    private static final int   THREAD = 0xA98AF0;
    private static final float THREAD_ALPHA = 0.85F;
    private static final int   THREADS = 4, THREAD_PIECES = 8;
    private static final float THREAD_HALF = 0.03F, THREAD_HALF_PER_BLOCK = 0.0009F;
    // Where a finger ends from the middle of its hand, and how far they lie apart, in blocks
    private static final double TIP = 2.6, APART = 0.36;

    public HandmaidenRender(EntityRendererProvider.Context context)
    {
        super(context, new HandmaidenModel(context.bakeLayer(HandmaidenModel.LAYER)), 0);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> state.presence > 0.6F));
    }

    @Override
    public HandmaidenRenderState createRenderState()
    {
        return new HandmaidenRenderState();
    }

    @Override
    public void extractRenderState(Handmaiden handmaiden, HandmaidenRenderState state, float partialTicks)
    {
        super.extractRenderState(handmaiden, state, partialTicks);
        var seat = handmaiden.seat();
        state.seat = seat;
        state.stain = seat.middle().subtract(handmaiden.getPosition(partialTicks));
        state.presence = handmaiden.presence(partialTicks);
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        state.bared = handmaiden.bared(partialTicks);
        state.poise = handmaiden.poise(partialTicks);
        state.grasp = handmaiden.grasp(partialTicks);
        state.beg = handmaiden.beg(partialTicks);
        state.busy = handmaiden.busy(partialTicks);
        state.whole = true;
        for (int hand = 0; hand < HandmaidenBalance.HANDS; hand++)
        {
            var part = handmaiden.part(hand);
            if (part == null)
            {
                state.whole = false;
                return;
            }
            state.hands[hand] = seat.local(part.getPosition(partialTicks).add(0, HandmaidenBalance.HAND / 2, 0));
        }
        var held = handmaiden.held();
        var on = held == null ? null : seat.local(held.getPosition(partialTicks).add(0, held.getBbHeight() / 2, 0));
        for (int hand = 0; hand < HandmaidenBalance.HANDS; hand++)
            turn(state, hand, on);
    }

    /** Which way a hand's fingers point and its palm faces. */
    private static void turn(HandmaidenRenderState state, int hand, @Nullable Vec3 held)
    {
        var at = state.hands[hand];
        var shoulder = HandmaidenArms.shoulder(hand, Mth.smoothstep(state.bared));
        var fore = at.subtract(HandmaidenArms.elbow(shoulder, at, HandmaidenArms.pole(hand, at))).normalize();
        var radial = new Vec3(at.x, at.y, 0);
        radial = radial.lengthSqr() < 0.01 ? new Vec3(HandmaidenArms.side(hand), 0, 0) : radial.normalize();
        // Off the stone, a hand goes on the way its arm points
        double off = Mth.clamp((at.z - 0.8) / 2, 0, 1);
        var fingers = radial.lerp(fore, off * 0.8);
        var palm = new Vec3(0, 0, -1).lerp(new Vec3(0, -1, 0), off * 0.5);
        if (state.poise > 0)
        {
            fingers = fingers.lerp(new Vec3(HandmaidenArms.side(hand), 1 - HandmaidenArms.row(hand), 0.9).normalize(), state.poise);
            palm = palm.lerp(fore, state.poise);
        }
        if (state.beg > 0)
        {
            fingers = fingers.lerp(fore, state.beg);
            palm = palm.lerp(new Vec3(0, 1, 0.1), state.beg);
        }
        boolean holds = held != null && HandmaidenArms.row(hand) < 2;
        if (state.grasp > 0 && holds)
        {
            fingers = fingers.lerp(new Vec3(-HandmaidenArms.side(hand) * 0.35, -0.2, 1).normalize(), state.grasp);
            palm = palm.lerp(held.subtract(at).normalize(), state.grasp);
        }
        state.fingers[hand] = fingers.lengthSqr() < 1e-4 ? radial : fingers.normalize();
        state.palms[hand] = palm.lengthSqr() < 1e-4 ? new Vec3(0, 0, -1) : palm.normalize();
    }

    @Override
    public void submit(HandmaidenRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.whole || state.presence <= 0)
            return;
        super.submit(state, poseStack, collector, camera);
        if (!state.isInvisible && state.busy > 0.05F && state.presence > 0.9F && state.seat != null)
            threads(state, state.seat, poseStack, collector, camera);
    }

    private static void threads(HandmaidenRenderState state, HandmaidenSeat seat, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (int left = 0; left < 4; left += 2)
                for (int n = 0; n < THREADS; n++)
                    thread(pose, buffer, eye, tip(state, seat, left, n), tip(state, seat, left + 1, THREADS - 1 - n), seat.out(), state, n + left * 3);
        });
    }

    private static Vector3f tip(HandmaidenRenderState state, HandmaidenSeat seat, int hand, int finger)
    {
        var along = state.fingers[hand];
        var aside = along.cross(state.palms[hand]).normalize();
        var at = state.hands[hand].add(along.scale(TIP)).add(aside.scale((finger - 1.5) * APART)).add(state.palms[hand].scale(0.4 * state.busy - 0.3));
        return state.stain.add(seat.way(at.x, at.y, Math.max(0.12, at.z))).toVector3f();
    }

    private static void thread(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f from, Vector3f to, Vec3 out, HandmaidenRenderState state, int salt)
    {
        var last = new Vector3f();
        var next = new Vector3f();
        int lastColor = 0;
        for (int piece = 0; piece <= THREAD_PIECES; piece++)
        {
            float along = piece / (float) THREAD_PIECES, hold = Mth.sin(along * Mth.PI);
            next.set(from).lerp(to, along);
            // Plucked, it shivers off the stone and settles
            float pluck = 0.12F + 0.1F * Mth.sin(state.ageInTicks * 0.9F + salt * 1.7F);
            next.add((float) out.x * pluck * hold, (float) out.y * pluck * hold - 0.1F * hold, (float) out.z * pluck * hold);
            // A bead of light runs along each
            float bead = Mth.clamp(1 - Math.abs(Mth.frac(along - state.ageInTicks * 0.03F + salt * 0.37F) - 0.5F) * 6, 0, 1);
            int color = ARGB.color(Math.round(255 * THREAD_ALPHA * state.busy * (0.45F + 0.55F * bead)), ARGB.srgbLerp(bead * 0.6F, 0xFF000000 | THREAD, 0xFFFFFFFF) & 0xFFFFFF);
            if (piece > 0)
                piece(pose, buffer, eye, last, lastColor, next, color);
            last.set(next);
            lastColor = color;
        }
    }

    /** A flat quad along it, turned about its own length to face the eye. */
    private static void piece(PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, Vector3f a, int colorA, Vector3f b, int colorB)
    {
        var toEye = new Vector3f(eye).sub(new Vector3f(a).add(b).mul(0.5F));
        float half = THREAD_HALF + toEye.length() * THREAD_HALF_PER_BLOCK;
        var side = new Vector3f(b).sub(a).cross(toEye);
        if (side.lengthSquared() < 1.0E-10F)
            return;
        side.normalize(half);
        buffer.addVertex(pose, a.x - side.x, a.y - side.y, a.z - side.z).setColor(colorA);
        buffer.addVertex(pose, a.x + side.x, a.y + side.y, a.z + side.z).setColor(colorA);
        buffer.addVertex(pose, b.x + side.x, b.y + side.y, b.z + side.z).setColor(colorB);
        buffer.addVertex(pose, b.x - side.x, b.y - side.y, b.z - side.z).setColor(colorB);
    }

    /** Lays the model's front out of the face it comes from, whichever that is. */
    @Override
    protected void setupRotations(HandmaidenRenderState state, PoseStack poseStack, float bodyRot, float entityScale)
    {
        if (state.seat == null)
            return;
        poseStack.translate(state.stain.x, state.stain.y, state.stain.z);
        poseStack.rotate(new Quaternionf().setFromNormalized(new Matrix3f(state.seat.right().scale(-1).toVector3f(), state.seat.upward().toVector3f(), state.seat.out().scale(-1).toVector3f())));
    }

    @Override
    protected void scale(HandmaidenRenderState state, PoseStack poseStack)
    {
        poseStack.scale(HandmaidenModel.SCALE, HandmaidenModel.SCALE, HandmaidenModel.SCALE);
    }

    @Override
    protected @Nullable RenderType getRenderType(HandmaidenRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(HandmaidenRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Handmaiden handmaiden, float partialTicks)
    {
        var middle = handmaiden.seat().middle();
        return new AABB(middle, middle).inflate(HandmaidenBalance.REACH + PAST);
    }

    @Override
    public Identifier getTextureLocation(HandmaidenRenderState state)
    {
        return TEXTURE;
    }
}
