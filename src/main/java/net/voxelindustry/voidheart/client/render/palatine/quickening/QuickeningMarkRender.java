package net.voxelindustry.voidheart.client.render.palatine.quickening;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.palatine.quickening.QuickShape.Matter;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningMark;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningForms.MARK_TICKS;

/** A mark on the floor closing in on its middle, then the splinter that falls on it or the hand that comes up out of it. A few boxes each. */
public class QuickeningMarkRender extends EntityRenderer<QuickeningMark, QuickeningMarkRender.State>
{
    private static final float FROM = 26, FALLS = 7, SPLINTER = 4.2F, STUCK = 1.1F, HAND = 2.7F, RISES = 4;

    public static class State extends EntityRenderState
    {
        boolean hand;
        float radius, turn;
    }

    public QuickeningMarkRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(QuickeningMark mark, State state, float partialTicks)
    {
        super.extractRenderState(mark, state, partialTicks);
        state.hand = mark.isHand();
        state.radius = (float) mark.radius();
        state.turn = mark.getYRot();
    }

    @Override
    protected AABB getBoundingBoxForCulling(QuickeningMark mark, float partialTicks)
    {
        return super.getBoundingBoxForCulling(mark, partialTicks).inflate(3, 1, 3).expandTowards(0, FROM, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        float time = state.ageInTicks, since = time - MARK_TICKS;
        if (since < 4)
        {
            float shown = Mth.clamp(time / 4, 0, 1) * Mth.clamp(1 - since / 4, 0, 1), closing = Mth.clamp(time / MARK_TICKS, 0, 1);
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                PixelRing.draw(pose, buffer, 0, 0, 0, state.radius, shown * 0.85F);
                PixelRing.draw(pose, buffer, 0, 0, 0, state.radius * (1 - closing), shown * 0.55F);
            });
        }
        float leaves = 1 - Mth.clamp((since - QuickeningMark.STAYS_TICKS) / QuickeningMark.GOES_TICKS, 0, 1);
        if (leaves <= 0 || since < (state.hand ? 0 : -FALLS))
            return;
        var eye = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z)).rotateY((float) -Math.toRadians(state.turn));
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(state.turn));
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.QUICKENING, (pose, buffer) ->
        {
            var shape = new QuickShape(pose, buffer, eye);
            if (state.hand)
                hand(shape, since, leaves);
            else
                splinter(shape, since, leaves);
        });
        poseStack.popPose();
    }

    private static void splinter(QuickShape shape, float since, float leaves)
    {
        float high = since < 0 ? FROM * -since / FALLS : 0;
        float white = since < 0 ? 0 : Mth.clamp(1 - since / 4, 0, 1) * 0.4F;
        shape.as(Matter.CRYSTAL, 0, 1, white, leaves);
        var point = new Vector3f(0, high - STUCK, 0);
        var waist = new Vector3f(0.12F, high + SPLINTER * 0.45F, 0.08F);
        shape.bar(point, waist, 0.03F, 0.5F);
        shape.bar(waist, new Vector3f(0.35F, high + SPLINTER, 0.2F), 0.5F, 0.05F);
        // Smaller ones thrown up round it as it lands
        if (since < 0)
            return;
        float up = Mth.clamp(since / 2, 0, 1);
        for (int n = 0; n < 5; n++)
        {
            float angle = n * 1.2566F + 0.4F, out = 0.45F + n % 2 * 0.2F, tall = (0.8F + n % 3 * 0.35F) * up;
            float x = Mth.cos(angle), z = Mth.sin(angle);
            shape.bar(new Vector3f(x * out, -0.1F, z * out), new Vector3f(x * (out + tall * 0.6F), tall, z * (out + tall * 0.6F)), 0.17F, 0.03F);
        }
    }

    private static void hand(QuickShape shape, float since, float leaves)
    {
        float up = Mth.clamp(since / RISES, 0, 1);
        float shut = Mth.clamp((since - RISES) / 3, 0, 1), high = HAND * up;
        shape.as(Matter.BODY, 0, 1, Mth.clamp(1 - since / 4, 0, 1) * 0.4F, leaves);
        var palm = new Vector3f(0, high * 0.55F, 0);
        shape.bar(new Vector3f(0.1F, -0.2F, 0), palm, 0.26F, 0.3F);
        shape.piece(palm, new Vector3f(0, high * 0.55F + 0.5F, 0), 0.5F, 0.2F, 0.55F, 0.2F, new Vector3f(1, 0, 0));
        for (int n = 0; n < 5; n++)
        {
            // Four fingers across its palm and a thumb, closing over whoever stood there
            boolean thumb = n == 4;
            float x = thumb ? 0.6F : -0.42F + n * 0.28F, from = high * 0.55F + (thumb ? 0.2F : 0.5F);
            float open = thumb ? 0.5F : (n - 1.5F) * 0.16F, bend = Mth.lerp(shut, 0.1F, 0.6F);
            var root = new Vector3f(x, from, 0);
            var knuckle = new Vector3f(x + open, from + 0.55F * up, bend * 0.6F);
            shape.bar(root, knuckle, 0.12F, 0.1F);
            shape.bar(knuckle, new Vector3f(x + open * 1.1F, from + Mth.lerp(shut, 1.15F, 0.75F) * up, bend * 1.7F), 0.1F, 0.03F);
        }
    }
}
