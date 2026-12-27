package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.altar.AltarRiftRender;
import net.voxelindustry.voidheart.client.render.altar.AltarRingRender;
import net.voxelindustry.voidheart.client.render.state.VoidAltarRenderState;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.client.util.MathUtil;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.jspecify.annotations.Nullable;

public class VoidAltarRender implements BlockEntityRenderer<VoidAltarTile, VoidAltarRenderState>
{
    public static        long lastTouchedMillis;
    private static final long HINT_DURATION_MILLIS = 10_000;

    // The rite's essence rises from the altar's top into the catalyst as it is drunk, like the column of a Ravenous Storage
    private static final float DRINK_BOTTOM    = 1;
    private static final float DRINK_EMPTY_TOP = 1.04F;
    private static final float DRINK_FULL_TOP  = 1.42F;
    private static final float DRINK_WIDTH     = 0.8F;

    private final ItemModelResolver itemModelResolver;
    private final RandomSource      pillarRandom = RandomSource.create();

    public VoidAltarRender(BlockEntityRendererProvider.Context context)
    {
        itemModelResolver = context.itemModelResolver();
    }

    @Override
    public VoidAltarRenderState createRenderState()
    {
        return new VoidAltarRenderState();
    }

    @Override
    public void extractRenderState(VoidAltarTile altar, VoidAltarRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(altar, state, partialTicks, cameraPosition, breakProgress);

        var level = altar.getLevel();
        int seed = (int) altar.getBlockPos().asLong();
        state.worldTime = GameClock.looping(level.getGameTime(), partialTicks);
        state.rise = OfficiantFoldRender.rise(altar.getBlockPos());
        itemModelResolver.updateForTopItem(state.item, altar.getStack(), ItemDisplayContext.GROUND, level, null, seed);

        state.missingPillarOffsets.clear();
        state.pillarParts.clear();
        if (!altar.getStack().isEmpty() || Util.getMillis() - lastTouchedMillis < HINT_DURATION_MILLIS)
        {
            PillarPlacementRender.collectMissingPillars(altar, state.missingPillarOffsets);
            if (!state.missingPillarOffsets.isEmpty())
            {
                pillarRandom.setSeed(seed);
                Minecraft.getInstance().getModelManager().getBlockStateModelSet()
                        .get(VoidHeartBlocks.VOID_PILLAR.defaultBlockState())
                        .collectParts(pillarRandom, state.pillarParts);
            }
        }

        var aspect = altar.drinkAspect();
        state.drinking = altar.isCrafting() && aspect != null;
        state.drinkFill = state.drinking ? altar.drinkFill() : 0;
        state.drinkColor = aspect == null ? 0 : VoidBeamRender.aspectColor(aspect);
        state.thirst = state.drinking ? altar.thirstLabel() : null;
        state.seed = seed;

        AltarRiftRender.extract(altar, state, partialTicks, cameraPosition, Minecraft.getInstance().gameRenderer.mainCamera().rotation());

        AltarRingRender.extract(altar, state, partialTicks);

        var output = altar.getClientRecipeOutput();
        state.outputCount = output.getCount();
        state.choices = altar.getClientChoices();
        itemModelResolver.updateForTopItem(state.output, output, ItemDisplayContext.GUI, level, null, seed);

        state.toConsume.clear();
        var toConsume = altar.getClientRecipeToConsume();
        // The first stack is the catalyst, already floating above the altar
        for (int i = 1; i < toConsume.size(); i++)
        {
            if (toConsume.get(i).isEmpty())
                continue;
            var stackState = new ItemStackRenderState();
            itemModelResolver.updateForTopItem(stackState, toConsume.get(i), ItemDisplayContext.GUI, level, null, seed + i);
            state.toConsume.add(stackState);
        }
    }

    /**
     * The rift and the ring stand well over the altar, and are seen when it isn't.
     */
    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public void submit(VoidAltarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        PillarPlacementRender.submitPillarsPreview(state, poseStack, collector);

        CraftingOverlayRender.submitCraftingOverlay(state, poseStack, collector, camera);

        AltarRiftRender.submitRift(state, poseStack, collector, camera.orientation);
        AltarRiftRender.submitWorld(state, poseStack, collector);
        AltarRingRender.submit(state, poseStack, collector, camera);

        if (state.drinking && state.drinkFill > 0)
            collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(VoidBeamRender.VEIL_TEXTURE, true),
                    (pose, buffer) -> RavenousStorageRender.essence(pose, buffer, DRINK_BOTTOM, Mth.lerp(state.drinkFill, DRINK_EMPTY_TOP, DRINK_FULL_TOP),
                            DRINK_FULL_TOP, state.drinkFill, state.drinkColor, state.worldTime, state.seed, 0.5F, DRINK_WIDTH));

        if (state.item.isEmpty() || state.rise <= 0)
            return;

        poseStack.pushPose();

        double offset = Math.abs(Math.sin(state.worldTime / 8.0) / 24.0) + 2 / 16D;

        poseStack.translate(0.5, 1 + offset, 0.5);
        if (state.rise < 1)
            OfficiantFoldRender.applyRise(poseStack, state.rise);
        poseStack.rotate(MathUtil.quatFromAngleDegrees(state.worldTime, MathUtil.NEGATIVE_Y));

        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);

        poseStack.popPose();
    }
}
