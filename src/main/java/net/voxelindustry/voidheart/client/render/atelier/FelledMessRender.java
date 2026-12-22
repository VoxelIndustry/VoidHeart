package net.voxelindustry.voidheart.client.render.atelier;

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
import net.voxelindustry.voidheart.common.content.shores.FelledMessBlock;
import net.voxelindustry.voidheart.common.content.shores.FelledMessTile;
import net.voxelindustry.voidheart.common.world.shores.FelledMess;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws an automaton felled in the sealed throne's citadel, still and unlit, and the weapon it let go beside it. Everything of it is opaque and lit by the
 * room; a hulk is drawn larger, its back sunk into the hollow it broke. Some eighty boxes each, a dozen or so in a citadel.
 */
public class FelledMessRender implements BlockEntityRenderer<FelledMessTile, FelledMessRender.State>
{
    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/felled_mess.png"));

    /** How much larger than a Mess a hulk is, and how far its spine is sunk behind its wall's face, in blocks. */
    private static final float HULK_SCALE = 1.6F, HULK_SUNK = 0.65F;
    /** Its feet's height under the model's middle, in blocks. */
    private static final float STANDS = 1.5F;
    /** How far either way one on a floor is turned from the way its block faces, in degrees, so no two lie square to the hall alike. */
    private static final float ASKEW = 9;
    private static final int   VIEW  = 128;
    private static final int   WEAPONS = 4, SWORD = 0, OTHER_SWORD = 1, HAMMER = 2, ARBALEST = 3;

    /** A weapon lying by it: which, how far to its right, up and behind it in blocks, how it is turned, and how it leans, 0 stood on its end and 90 flat. */
    private record Loose(int weapon, float right, float up, float behind, float turned, float leaning)
    {
    }

    public static class State extends BlockEntityRenderState
    {
        final FelledMessModel.State model = new FelledMessModel.State();
        float yaw;
        int   light;
    }

    private final FelledMessModel mess, hulk;
    /** A model whose weapons are drawn on their own, laid out from their grips. */
    private final KernacianMessModel weapons;

    public FelledMessRender(BlockEntityRendererProvider.Context context)
    {
        mess = new FelledMessModel(context.bakeLayer(KernacianMessModel.LAYER));
        hulk = new FelledMessModel(context.bakeLayer(FelledMessModel.HULK));
        weapons = new KernacianMessModel(context.bakeLayer(KernacianMessModel.LAYER));
        for (int arm = 0; arm < WEAPONS; arm++)
        {
            var weapon = weapons.weapon(arm);
            weapon.x = weapon.y = weapon.z = 0;
            weapon.xRot = weapon.yRot = weapon.zRot = 0;
        }
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(FelledMessTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var block = tile.getBlockState();
        var facing = block.getValue(FelledMessBlock.FACING);
        var pose = block.getValue(FelledMessBlock.POSE);
        state.model.pose = pose;
        state.yaw = facing.toYRot();
        var pos = tile.getBlockPos();
        if (!pose.hulk())
            state.yaw += ((Mth.getSeed(pos) >>> 16 & 0xFF) / 127.5F - 1) * ASKEW;
        // A hulk takes the light before its chest rather than in the wall
        var lit = pose.hulk() ? pos.relative(facing, 2).above(3) : pos.above();
        state.light = tile.getLevel() == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(tile.getLevel(), lit);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        boolean large = state.model.pose.hulk();
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.rotateDegrees(Axis.YP, 180 - state.yaw);
        for (var loose : loose(state.model.pose))
        {
            poseStack.pushPose();
            poseStack.translate(loose.right, loose.up, loose.behind);
            poseStack.rotateDegrees(Axis.YP, loose.turned);
            poseStack.rotateDegrees(Axis.XP, -loose.leaning);
            poseStack.scale(-1, -1, 1);
            collector.submitModelPart(weapons.weapon(loose.weapon), poseStack, TYPE, state.light, OverlayTexture.NO_OVERLAY, null);
            poseStack.popPose();
        }
        if (large)
        {
            poseStack.translate(0, 0, HULK_SUNK - 0.5F);
            poseStack.scale(HULK_SCALE, HULK_SCALE, HULK_SCALE);
        }
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -STANDS, 0);
        collector.submitModel(large ? hulk : mess, state.model, poseStack, TYPE, state.light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        poseStack.popPose();
    }

    private static final Loose[] BY_KNEELING = { new Loose(SWORD, -1.1F, 2.05F, -1.2F, 20, 14), new Loose(HAMMER, 1.3F, 0.24F, 0.6F, 65, 90) };
    private static final Loose[] BY_PRONE    = { new Loose(OTHER_SWORD, 1.2F, 0.06F, -1.4F, 15, 90) };
    private static final Loose[] BY_SUPINE   = { new Loose(ARBALEST, -1.5F, 0.12F, 0.4F, -30, 90) };
    private static final Loose[] BY_TORSO    = { new Loose(SWORD, -1.2F, 0.06F, -1, 100, 90) };
    private static final Loose[] NONE        = {};

    private static Loose[] loose(FelledMess.Pose pose)
    {
        return switch (pose)
        {
            case KNEELING -> BY_KNEELING;
            case PRONE -> BY_PRONE;
            case SUPINE -> BY_SUPINE;
            case TORSO -> BY_TORSO;
            case HUNG, WRENCHED -> NONE;
        };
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
