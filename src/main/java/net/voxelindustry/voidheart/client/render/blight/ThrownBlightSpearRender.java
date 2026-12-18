package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.blight.BlightBalance;
import net.voxelindustry.voidheart.common.content.blight.SpearHole;
import net.voxelindustry.voidheart.common.content.blight.ThrownBlightSpear;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

/**
 * The thrown spear blight: its own item model laid along its flight, as a trident is, and the hole it opens, see {@link HoleLook}.
 */
public class ThrownBlightSpearRender extends EntityRenderer<ThrownBlightSpear, ThrownBlightSpearRender.State>
{
    /** The model's size against the block it fills, so it is about as long as it is in the hand. */
    private static final float SCALE = 1.6F;
    /** Turns the in-hand sprite, drawn head up and to the left, so its head lies along +X, the way an arrow's model points as it flies. */
    private static final float SPRITE_TURN = -135;
    /** How far under a collapsing hole the ground is looked for, for the ring its burst runs out over. */
    private static final double RING_GROUND_REACH = 3;
    /** How far out the burst's ring reaches, for culling. */
    private static final double RING_REACH = 6;

    private final ItemModelResolver itemModelResolver;
    /** Made once each is first drawn: renderers are built before items have their components. */
    private @Nullable ItemStack     stack;
    private @Nullable ItemStack     warpStack;

    public static class State extends EntityRenderState
    {
        final ItemStackRenderState item = new ItemStackRenderState();
        float                      yRot;
        float                      xRot;
        /** Ticks since its hole opened, or below zero before it has. */
        float                      holeAge = -1;
        /** From the spear to its hole's middle. */
        Vec3                       toHole  = Vec3.ZERO;
        int                        seed;
        SpearHole.Size             size    = SpearHole.VOID;
        /** Ticks since its thrower fell through, or below zero before they have. */
        float                      collapseAge = -1;
        /** From the spear to the middle of the ground under its hole, for the ring its burst leaves. */
        Vec3                       toGround = Vec3.ZERO;
    }

    public ThrownBlightSpearRender(EntityRendererProvider.Context context)
    {
        super(context);
        itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ThrownBlightSpear spear, State state, float partialTicks)
    {
        super.extractRenderState(spear, state, partialTicks);
        state.yRot = spear.getYRot(partialTicks);
        state.xRot = spear.getXRot(partialTicks);
        if (stack == null)
        {
            stack = new ItemStack(VoidHeartItems.VOID_BLIGHT_SPEAR);
            warpStack = new ItemStack(VoidHeartItems.WARP_BLIGHT_SPEAR);
        }
        itemModelResolver.updateForNonLiving(state.item, spear.isWarp() ? warpStack : stack, ItemDisplayContext.NONE, spear);
        state.size = spear.size();
        state.collapseAge = spear.isCollapsing() ? spear.collapseAge(partialTicks) : -1;
        state.holeAge = spear.isHoleOpen() || state.collapseAge >= 0 ? spear.drawnAge(partialTicks) : -1;
        state.toHole = spear.holeCenter().subtract(spear.getPosition(partialTicks));
        if (state.collapseAge >= BlightBalance.FALL_THROUGH_COLLAPSE_TICKS)
        {
            var center = spear.holeCenter();
            var hit = spear.level().clip(new ClipContext(center, center.subtract(0, RING_GROUND_REACH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    CollisionContext.empty()));
            // With no ground near, the ring runs out level with where the hole's bottom was
            double ground = hit.getType() == HitResult.Type.MISS ? center.y - spear.size().radius() : hit.getLocation().y;
            state.toGround = new Vec3(state.toHole.x, ground - spear.getPosition(partialTicks).y, state.toHole.z);
        }
        state.seed = spear.getId();
    }

    @Override
    protected AABB getBoundingBoxForCulling(ThrownBlightSpear spear, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(spear, partialTicks).inflate(1.5);
        if (spear.isCollapsing())
            return box.minmax(new AABB(spear.holeCenter(), spear.holeCenter()).inflate(RING_REACH));
        return spear.isHoleOpen() ? box.minmax(new AABB(spear.holeCenter(), spear.holeCenter()).inflate(spear.size().pullRange())) : box;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        // Once its thrower fell through, the spear is in their hand and only the hole's end is left here
        if (state.collapseAge < 0)
        {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, state.yRot - 90);
            poseStack.rotateDegrees(Axis.ZP, state.xRot + SPRITE_TURN);
            poseStack.scale(SCALE, SCALE, SCALE);
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }

        var toCamera = camera.pos.subtract(state.x, state.y, state.z);
        if (state.collapseAge >= BlightBalance.FALL_THROUGH_COLLAPSE_TICKS)
            FallThroughLook.ring(poseStack, collector, state.toGround, state.collapseAge - BlightBalance.FALL_THROUGH_COLLAPSE_TICKS, state.seed);
        else if (state.holeAge >= 0)
            HoleLook.submit(poseStack, collector, camera.orientation, state.toHole, toCamera, state.size, state.holeAge, state.seed,
                    state.collapseAge >= 0 ? SpearHole.collapsing(state.collapseAge) : 1);
        super.submit(state, poseStack, collector, camera);
    }
}
