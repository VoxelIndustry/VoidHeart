package net.voxelindustry.voidheart.client.render.palatine.wreck;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.KernacianDragoonModel;
import net.voxelindustry.voidheart.client.model.mob.StoneHandsModel;
import net.voxelindustry.voidheart.client.render.atelier.MessWreckModel;
import net.voxelindustry.voidheart.client.render.palatine.StoneHandsRender;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckBlock;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckTile;
import net.voxelindustry.voidheart.common.world.palatine.RamHull;
import net.voxelindustry.voidheart.common.world.palatine.Wreck;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws a machine felled in the palatine halls from the block in its middle, still, unlit and opaque: a Dragoon, a Mess of one of three builds or the tank,
 * some 40, 100 and 200 boxes, the tank's worked out once. As the halls take it back it goes down into the floor.
 */
public class WreckRender implements BlockEntityRenderer<WreckTile, WreckRender.State>
{
    static final Identifier  SHEET   = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/kernacian_wreck.png");
    private static final RenderType MACHINE = RenderTypes.entityCutout(SHEET);
    private static final RenderType DRAGOON = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_dragoon.png"));
    private static final RenderType HANDS   = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/handmaiden.png"));

    /** A Dragoon's size on its feet, and what is left of its colour with its furnace out. */
    private static final float DRAGOON_SCALE = 0.95F;
    private static final int   DRAGOON_DEAD  = 0xFFA6A2A8;
    private static final float MESS_SCALE = 1.05F;
    /** How far either way one is turned from the way its block faces, in degrees; the tank and what stands behind something never are. */
    private static final float ASKEW  = 11;
    private static final float STANDS = 1.5F;
    /** The hands holding a Dragoon down, frozen as the field came up: how far up out of the floor, round how wide a body, and their size. */
    private static final float HELD_REACH = 13, HELD_HALF = 9, HELD_SCALE = 0.95F;
    /** How far down the halls take it, in blocks, more than it stands high. */
    private static final float UNDER_LOW = 2, UNDER_MESS = 5.5F, UNDER_RAM = 11;
    private static final int   VIEW = 192;

    public static class State extends BlockEntityRenderState
    {
        Wreck.Kind kind = Wreck.Kind.DRAGOON_PRONE;
        float yaw, sunk;
        int   light;
        final DragoonWreckModel.State dragoon = new DragoonWreckModel.State(), legs = new DragoonWreckModel.State();
        final MessWreckModel.State mess = new MessWreckModel.State();
        final StoneHandsRender.State hands = new StoneHandsRender.State();
    }

    private final DragoonWreckModel dragoon;
    private final MessWreckModel bulwark, sapper, bombard;
    private final StoneHandsModel hands;

    public WreckRender(BlockEntityRendererProvider.Context context)
    {
        dragoon = new DragoonWreckModel(context.bakeLayer(KernacianDragoonModel.LAYER));
        bulwark = new MessWreckModel(context.bakeLayer(MessWreckModel.BULWARK), MessWreckModel.Build.BULWARK);
        sapper = new MessWreckModel(context.bakeLayer(MessWreckModel.SAPPER), MessWreckModel.Build.SAPPER);
        bombard = new MessWreckModel(context.bakeLayer(MessWreckModel.BOMBARD), MessWreckModel.Build.BOMBARD);
        hands = new StoneHandsModel(context.bakeLayer(StoneHandsModel.LAYER));
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(WreckTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var block = tile.getBlockState();
        var pos = tile.getBlockPos();
        long seed = Mth.getSeed(pos);
        float askew = (seed >>> 16 & 0xFF) / 127.5F - 1;
        state.kind = block.getValue(WreckBlock.KIND);
        state.yaw = block.getValue(WreckBlock.FACING).toYRot();
        if (state.kind.dragoon())
            state.yaw += askew * ASKEW;
        state.dragoon.kind = state.legs.kind = state.kind;
        state.legs.legs = true;
        state.dragoon.askew = state.legs.askew = state.mess.askew = (seed >>> 24 & 0xFF) / 127.5F - 1;
        var level = tile.getLevel();
        state.sunk = level == null ? 0 : tile.sunk(level.getGameTime(), partialTicks);
        // From over it, since its own blocks keep the light out
        int up = state.kind == Wreck.Kind.RAM ? RamHull.TOP + 1 : state.kind.mess() ? 4 : 1;
        state.light = level == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(level, pos.above(up));
        state.hands.out = state.hands.grip = 1;
        state.hands.half = HELD_HALF;
        state.hands.reach = HELD_REACH;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F, -state.sunk * (state.kind == Wreck.Kind.RAM ? UNDER_RAM : state.kind.mess() ? UNDER_MESS : UNDER_LOW), 0.5F);
        if (state.kind == Wreck.Kind.RAM)
        {
            poseStack.rotateDegrees(Axis.YP, -state.yaw);
            int light = state.light;
            collector.submitCustomGeometry(poseStack, MACHINE, (pose, buffer) -> RamShape.SHAPE.draw(pose, buffer, light));
            poseStack.popPose();
            return;
        }
        poseStack.rotateDegrees(Axis.YP, 180 - state.yaw);
        if (state.kind == Wreck.Kind.DRAGOON_PRESSED)
            hands(state, poseStack, collector);
        float scale = state.kind.mess() ? MESS_SCALE : DRAGOON_SCALE;
        poseStack.scale(-scale, -scale, scale);
        poseStack.translate(0, -STANDS, 0);
        switch (state.kind)
        {
            case BULWARK, SAPPER, BOMBARD -> collector.submitModel(state.kind == Wreck.Kind.BULWARK ? bulwark : state.kind == Wreck.Kind.SAPPER ? sapper : bombard,
                    state.mess, poseStack, MACHINE, state.light, OverlayTexture.NO_OVERLAY, -1, null, 0);
            default ->
            {
                collector.submitModel(dragoon, state.dragoon, poseStack, DRAGOON, state.light, OverlayTexture.NO_OVERLAY, DRAGOON_DEAD, null, 0);
                if (state.kind == Wreck.Kind.DRAGOON_HALVED)
                    collector.submitModel(dragoon, state.legs, poseStack, DRAGOON, state.light, OverlayTexture.NO_OVERLAY, DRAGOON_DEAD, null, 0);
            }
        }
        poseStack.popPose();
    }

    /** The hands come up out of the floor as they come out of a wall, so the floor is turned to where the wall would be. */
    private void hands(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.XP, 90);
        poseStack.scale(-HELD_SCALE, -HELD_SCALE, HELD_SCALE);
        collector.submitModel(hands, state.hands, poseStack, HANDS, state.light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW;
    }
}
