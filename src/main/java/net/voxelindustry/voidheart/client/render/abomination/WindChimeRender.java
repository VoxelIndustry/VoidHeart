package net.voxelindustry.voidheart.client.render.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.abomination.chime.ChimeVoice;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Hangs a wind chime's ring and tubes from its crook: the ring turning, slowly at rest and fast while its guardians fight, struck tubes swinging out and
 * settling, the tubes leaning out as it spins and the clapper swaying among them.
 * <p>
 * Entity cutout: the tubes are solid metal, write depth and overlap nothing of their own. A dozen boxes a chime, one model shared by all.
 */
public class WindChimeRender implements BlockEntityRenderer<WindChimeTile, WindChimeRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/wind_chime.png");

    /** The crook's tip, where the chain hangs from: over the face, in the upper half. */
    private static final float TIP_Y   = 1 + 9 / 16F;
    private static final float TIP_OUT = 4 / 16F;

    /** A struck tube swings out this far, in radians, and settles over about this many ticks. */
    private static final float SWING_AMP   = 0.35F;
    private static final float SWING_DECAY = 14;
    private static final float SWING_RATE  = 0.55F;
    private static final float SWING_FOR   = 80;
    /** Spun as fast as it goes, the tubes lean out this far. */
    private static final float MOST_LEAN   = 0.3F;
    private static final float CLAPPER_SWAY = 0.08F;

    private final WindChimeModel model = new WindChimeModel();

    public static class State extends BlockEntityRenderState
    {
        public final WindChimeModel.State chime = new WindChimeModel.State();
        public       Direction            facing = Direction.NORTH;
    }

    public WindChimeRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(WindChimeTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        if (level != null)
            state.lightCoords = LightCoordsUtil.getLightCoords(level, tile.getBlockPos().above());
        state.facing = tile.getBlockState().getValue(WindChimeBlock.FACING);
        float age = level == null ? 0 : GameClock.looping(level.getGameTime(), partialTicks);
        var sinceStruck = new float[ChimeVoice.TUBES];
        for (int tube = 0; tube < ChimeVoice.TUBES; tube++)
            sinceStruck[tube] = tile.sinceStruck(tube, partialTicks);
        pose(state.chime, tile.angle(partialTicks), tile.spin(), sinceStruck, age);
    }

    /** The ring turned to this angle in degrees at this spin, each tube swinging from when it was last struck. */
    public static void pose(WindChimeModel.State chime, float angle, float spin, float[] sinceStruck, float age)
    {
        chime.ringYaw = angle * Mth.DEG_TO_RAD;
        float spun = Math.clamp((spin - WindChimeTile.QUIET_SPIN) / (WindChimeTile.ALARM_SPIN - WindChimeTile.QUIET_SPIN), 0, 1);
        chime.lean = spun * spun * MOST_LEAN;
        float latest = Float.MAX_VALUE;
        for (int tube = 0; tube < ChimeVoice.TUBES; tube++)
        {
            float since = sinceStruck[tube];
            latest = Math.min(latest, since);
            chime.swing[tube] = since < SWING_FOR ? SWING_AMP * (float) Math.exp(-since / SWING_DECAY) * Mth.sin(since * SWING_RATE) : 0;
            chime.swing[tube] += Mth.sin(age * 0.05F + tube * 1.7F) * 0.025F;
        }
        // The clapper answers the last tube struck, a beat behind
        chime.clapper = (latest < SWING_FOR ? SWING_AMP * 0.5F * (float) Math.exp(-latest / SWING_DECAY) * Mth.sin((latest - 3) * SWING_RATE) : 0)
                        + Mth.sin(age * 0.04F) * CLAPPER_SWAY;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        poseStack.translate(0, TIP_Y, -TIP_OUT);
        // Built with y down, as an entity's model is
        poseStack.scale(-1, -1, 1);
        collector.submitModel(model, state.chime, poseStack, model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, 0);
        poseStack.popPose();
    }
}
