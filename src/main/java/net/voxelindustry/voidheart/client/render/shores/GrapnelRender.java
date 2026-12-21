package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.dredge.Grapnel;
import net.voxelindustry.voidheart.common.content.shores.dredge.GrapnelItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A cast grapnel: its hook alone, without the coil of line its item shows, and the line from the thrower's hand to it, sagging as a fishing line does.
 * The line is drawn as vanilla's fishing line is, through its lines render type, in the dark of tarred rope.
 */
public class GrapnelRender extends EntityRenderer<Grapnel, GrapnelRender.State>
{
    private static final Identifier HOOK_MODEL = Identifier.fromNamespaceAndPath(MODID, "grapnel_hook");
    private static final float      HOOK_SCALE = 0.75F;
    private static final int        LINE_COLOR = 0xFF2E261C;
    private static final int        STEPS      = 16;

    private final ItemModelResolver itemModelResolver;
    /** The hook drawn, made on first draw: a renderer is built on a resource reload, before items' components are bound. */
    private @Nullable ItemStack     hook;

    public GrapnelRender(EntityRendererProvider.Context context)
    {
        super(context);
        itemModelResolver = context.getItemModelResolver();
    }

    public static class State extends EntityRenderState
    {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public Vec3 lineOriginOffset = Vec3.ZERO;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRender(Grapnel entity, Frustum culler, double camX, double camY, double camZ, float partialTicks)
    {
        return entity.thrower() != null;
    }

    @Override
    protected boolean affectedByCulling(Grapnel entity)
    {
        return false;
    }

    @Override
    public void extractRenderState(Grapnel entity, State state, float partialTicks)
    {
        super.extractRenderState(entity, state, partialTicks);
        if (hook == null)
        {
            hook = new ItemStack(VoidHeartItems.GRAPNEL);
            hook.set(DataComponents.ITEM_MODEL, HOOK_MODEL);
        }
        itemModelResolver.updateForNonLiving(state.item, hook, ItemDisplayContext.GROUND, entity);
        var thrower = entity.thrower();
        if (thrower == null)
        {
            state.lineOriginOffset = Vec3.ZERO;
            return;
        }
        float swing = Mth.sin(Mth.sqrt(thrower.getSwingAnimation(partialTicks)) * (float) Math.PI);
        state.lineOriginOffset = handPos(thrower, swing, partialTicks).subtract(entity.getPosition(partialTicks).add(0, 0.25, 0));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.pushPose();
        poseStack.scale(HOOK_SCALE, HOOK_SCALE, HOOK_SCALE);
        poseStack.rotate(camera.orientation);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        float xa = (float) state.lineOriginOffset.x;
        float ya = (float) state.lineOriginOffset.y;
        float za = (float) state.lineOriginOffset.z;
        float width = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, buffer) ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                float a0 = i / (float) STEPS;
                float a1 = (i + 1) / (float) STEPS;
                lineVertex(xa, ya, za, buffer, pose, a0, a1, width);
                lineVertex(xa, ya, za, buffer, pose, a1, a0, width);
            }
        });
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void lineVertex(float xa, float ya, float za, VertexConsumer buffer, PoseStack.Pose pose, float at, float next, float width)
    {
        float x = xa * at;
        float y = ya * (at * at + at) * 0.5F + 0.25F;
        float z = za * at;
        float nx = xa * next - x;
        float ny = ya * (next * next + next) * 0.5F + 0.25F - y;
        float nz = za * next - z;
        float length = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        buffer.addVertex(pose, x, y, z).setColor(LINE_COLOR).setNormal(pose, nx / length, ny / length, nz / length).setLineWidth(width);
    }

    /** Where the line leaves the thrower's hand, as vanilla finds a fishing rod's tip. */
    private Vec3 handPos(Player thrower, float swing, float partialTicks)
    {
        boolean mainHand = thrower.getMainHandItem().getItem() instanceof GrapnelItem;
        var arm = mainHand ? thrower.getMainArm() : thrower.getMainArm().getOpposite();
        int invert = arm == HumanoidArm.RIGHT ? 1 : -1;
        if (entityRenderDispatcher.options.getCameraType().isFirstPerson() && thrower == Minecraft.getInstance().player)
        {
            float fov = entityRenderDispatcher.options.fov().get().intValue();
            double bobbing = 960.0 / fov;
            var view = entityRenderDispatcher.camera.getNearPlane(fov).getPointOnPlane(invert * 0.525F, -0.1F).scale(bobbing).yRot(swing * 0.5F)
                    .xRot(-swing * 0.7F);
            return thrower.getEyePosition(partialTicks).add(view);
        }
        float yRot = Mth.lerp(partialTicks, thrower.yBodyRotO, thrower.yBodyRot) * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yRot);
        double cos = Mth.cos(yRot);
        float scale = thrower.getScale();
        double right = invert * 0.35 * scale;
        double forward = 0.8 * scale;
        float crouch = thrower.isCrouching() ? -0.1875F : 0.0F;
        return thrower.getEyePosition(partialTicks).add(-cos * right - sin * forward, crouch - 0.45 * scale, -sin * right + cos * forward);
    }
}
