package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.state.FloatingItemRenderState;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalBlock;
import net.voxelindustry.voidheart.common.content.rune.RunePedestalTile;
import org.jspecify.annotations.Nullable;

/**
 * The tool floating over a Rune Pedestal, and a thin ring lying flat around the pedestal's cap that fills clockwise from the north with the charge of its
 * rune, in the colour of its element. The family of the armillary's dial: MARKER keeps the hue on bright ground and draws no depth, and the lit and unlit
 * parts of the ring never overlap, so nothing fights. The ring hangs in the air just outside the cap, clear of the block's model. At most 49 quads per
 * pedestal holding a runed tool, the segment the fill ends in drawn as two.
 */
public class RunePedestalRender extends FloatingItemRender<RunePedestalTile>
{
    private static final int TRACK_RGB = 0x2A2036;

    private static final float TRACK_ALPHA = 0.7F;
    private static final float LIT_ALPHA   = 0.9F;

    /** Just over the cap, nine pixels up, and outside its five pixel half width. */
    private static final float HEIGHT        = 9.5F / 16;
    private static final float RING_OUTER    = 0.43F;
    private static final float RING_INNER    = 0.39F;
    private static final int   RING_SEGMENTS = 48;

    /**
     * While it pours the lit arc breathes; full, it holds steady. Its phase is taken from the game time modulo a whole period, since the game time as a
     * float loses the partial tick in an old world.
     */
    private static final int   BREATH_PERIOD = 25;
    private static final float BREATH_LOW    = 0.6F;

    public RunePedestalRender(BlockEntityRendererProvider.Context context)
    {
        super(context, RunePedestalTile::getHeld, RunePedestalBlock.FLOAT_HEIGHT);
    }

    @Override
    public FloatingItemRenderState createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(RunePedestalTile tile, FloatingItemRenderState state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var ring = (State) state;
        var held = tile.getHeld();
        var element = RuneHolders.element(held);
        ring.shown = element != null && RunePedestalTile.fillOf(held) >= 0;
        if (!ring.shown)
            return;
        ring.fill = Mth.clamp(tile.fill(partialTicks), 0, 1);
        ring.rgb = RuneCasting.rgb(element);
        ring.pouring = tile.isPouring();
        ring.breathPhase = GameClock.looping(tile.getLevel().getGameTime(), partialTicks, BREATH_PERIOD) / BREATH_PERIOD;
    }

    @Override
    public void submit(FloatingItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        var ring = (State) state;
        if (!ring.shown)
            return;

        float breath = ring.pouring ? Mth.lerp(0.5F + 0.5F * Mth.sin(ring.breathPhase * Mth.TWO_PI), BREATH_LOW, 1) : 1;
        int lit = color(ring.rgb, LIT_ALPHA * breath);
        int track = color(TRACK_RGB, TRACK_ALPHA);
        float fill = ring.fill;

        poseStack.pushPose();
        poseStack.translate(0.5F, HEIGHT, 0.5F);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) -> ring(pose, buffer, fill, lit, track));
        poseStack.popPose();
    }

    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, float fill, int lit, int track)
    {
        for (int segment = 0; segment < RING_SEGMENTS; segment++)
        {
            float start = segment / (float) RING_SEGMENTS;
            float end = (segment + 1) / (float) RING_SEGMENTS;
            if (fill >= end)
                arc(pose, buffer, start, end, lit);
            else if (fill <= start)
                arc(pose, buffer, start, end, track);
            else
            {
                arc(pose, buffer, start, fill, lit);
                arc(pose, buffer, fill, end, track);
            }
        }
    }

    /** Clockwise from the north seen from above, the angles as fractions of a turn. Its quads face down, which MARKER's lack of culling makes harmless. */
    private static void arc(PoseStack.Pose pose, VertexConsumer buffer, float from, float to, int color)
    {
        float xFrom = Mth.sin(from * Mth.TWO_PI);
        float zFrom = -Mth.cos(from * Mth.TWO_PI);
        float xTo = Mth.sin(to * Mth.TWO_PI);
        float zTo = -Mth.cos(to * Mth.TWO_PI);
        buffer.addVertex(pose, xFrom * RING_OUTER, 0, zFrom * RING_OUTER).setColor(color);
        buffer.addVertex(pose, xTo * RING_OUTER, 0, zTo * RING_OUTER).setColor(color);
        buffer.addVertex(pose, xTo * RING_INNER, 0, zTo * RING_INNER).setColor(color);
        buffer.addVertex(pose, xFrom * RING_INNER, 0, zFrom * RING_INNER).setColor(color);
    }

    private static int color(int rgb, float alpha)
    {
        return ARGB.color(Math.round(Mth.clamp(alpha, 0, 1) * 255), rgb);
    }

    private static final class State extends FloatingItemRenderState
    {
        boolean shown;
        float   fill;
        int     rgb;
        boolean pouring;
        float   breathPhase;
    }
}
