package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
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
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.VigilFigureModel;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.SealedApparatusTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The sealed pilgrim bound on its throne: the apparatus's frame and the figure held apart in it, facing the hall, its hood dark and every rune broken to
 * soot pulled off the robe. All of it takes the hall's own light.
 */
public class SealedApparatusRender implements BlockEntityRenderer<SealedApparatusTile, SealedApparatusRender.State>
{
    private static final Identifier FRAME_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/sealed_apparatus.png");
    private static final RenderType FRAME_TYPE    = RenderTypes.entityCutout(FRAME_TEXTURE);
    private static final RenderType BODY_TYPE     = RenderTypes.entityCutout(PilgrimRender.TEXTURE);
    private static final RenderType SOOT_TYPE     = RenderTypes.entityTranslucent(PilgrimRender.GLOW);

    private static final float PHASE           = 0.7F;
    // In the figure's units: how far before the robe the runes are pulled, how much wider their columns spread, and how far they drift
    private static final float RUNE_PULL       = 2.5F;
    private static final float RUNE_SPREAD     = 1.4F;
    private static final float RUNE_DRIFT      = 0.25F;
    private static final float RUNE_DRIFT_RATE = 0.03F;
    /** Runes over the waist's top ride up with the chest, those under the skirt's top down with it. */
    private static final float CHEST_BELOW     = 10;
    private static final float SKIRT_ABOVE     = 21;
    /** The hall's light is read about the figure's middle rather than at the foot on the seat. */
    private static final int   LIGHT_ABOVE     = 2;
    private static final int   VIEW            = 96;

    public static class State extends BlockEntityRenderState
    {
        final VigilFigureModel.Pose    pose  = new VigilFigureModel.Pose();
        final VigilFigureModel.State   body  = new VigilFigureModel.State(pose, VigilFigureModel.Pass.BODY);
        final VigilFigureModel.State[] runes = new VigilFigureModel.State[PilgrimRunes.RUNES];
        int light;

        State()
        {
            pose.apart = 1;
            pose.phase = PHASE;
            for (int slot = 0; slot < runes.length; slot++)
            {
                var rune = new VigilFigureModel.Pose();
                rune.rune = slot;
                rune.runeScale = PilgrimRender.RUNE_SIZE;
                runes[slot] = new VigilFigureModel.State(rune, VigilFigureModel.Pass.RUNE);
            }
        }
    }

    private final VigilFigureModel figure;
    private final ModelPart        frame;

    public SealedApparatusRender(BlockEntityRendererProvider.Context context)
    {
        figure = new VigilFigureModel(context.bakeLayer(VigilFigureModel.LAYER));
        frame = context.bakeLayer(SealedApparatusModel.LAYER);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(SealedApparatusTile tile, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        float time = level == null ? 0 : GameClock.looping(level.getGameTime(), partialTicks);
        state.pose.time = time;
        state.light = level == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(level, tile.getBlockPos().above(LIGHT_ABOVE));
        for (int slot = 0; slot < state.runes.length; slot++)
        {
            float[] at = PilgrimRender.runeSlot(slot);
            float lift = at[1] < CHEST_BELOW ? -VigilFigureModel.APART_CHEST : at[1] > SKIRT_ABOVE ? VigilFigureModel.APART_SKIRT : 0;
            float t = time * RUNE_DRIFT_RATE + slot * 1.9F;
            var rune = state.runes[slot].pose();
            rune.runeX = at[0] * RUNE_SPREAD + Mth.sin(t) * RUNE_DRIFT;
            rune.runeY = at[1] + lift + Mth.cos(t * 0.8F) * RUNE_DRIFT;
            rune.runeZ = at[2] - RUNE_PULL + Mth.sin(t * 0.6F + slot) * RUNE_DRIFT;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);

        poseStack.pushPose();
        poseStack.scale(-1, -1, 1);
        collector.submitModelPart(frame, poseStack, FRAME_TYPE, state.light, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();

        // Faced toward the hall as a pilgrim's renderer faces one turned south
        poseStack.translate(0, SealedApparatusModel.HOVER, 0);
        poseStack.rotateDegrees(Axis.YP, 180);
        poseStack.scale(PilgrimRender.SCALE, PilgrimRender.SCALE, PilgrimRender.SCALE);
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -VigilFigureModel.HEM_Y / 16, 0);
        collector.submitModel(figure, state.body, poseStack, BODY_TYPE, state.light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        int soot = ARGB.color(Math.round(PilgrimRender.SOOT_ALPHA * 255), PilgrimRender.SOOT);
        var later = collector.order(1);
        for (var rune : state.runes)
            later.submitModel(figure, rune, poseStack, SOOT_TYPE, state.light, OverlayTexture.NO_OVERLAY, soot, null, 0);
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
