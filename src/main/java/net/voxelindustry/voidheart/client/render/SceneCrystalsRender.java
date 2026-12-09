package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.client.render.crystal.CrystalCradleRender;
import net.voxelindustry.voidheart.client.render.energy.pearl.CoalescingLensRender;
import net.voxelindustry.voidheart.client.render.energy.pearl.HangingPearlRender;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.research.KnowledgeMath;
import net.voxelindustry.voidheart.common.energy.pearl.PearlBalance;
import net.voxelindustry.voidheart.common.energy.pearl.PearlTremor;
import org.joml.Vector3f;

import java.util.List;

/**
 * Lends a scene the renderers the world draws crystal with: a pearl on its chain with its rings and the streams poured into them, the lens it presses
 * through, a cradle's bed and bundle, and Knowledge Columns, whose block model is empty. Each is handed a state written from the scene's time, made anew for every one and every
 * frame, as {@link SceneActorsRender} does, so the render types, layering and cost are those of the world's renderers.
 */
final class SceneCrystalsRender
{
    /** How far back along the way to the viewer the camera is put for what faces it, in scene blocks: far enough that every billboard turns as one. */
    private static final float VIEWER_DISTANCE = 64;

    /** Ticks back a ring still ripples with a burst, as {@link HangingPearlRender} reads them. */
    private static final int RING_SETTLE  = 10;
    private static final int AFTERIMAGES  = 3;

    // As KnowledgeColumnRender's wave
    private static final int   WAVE_PERIOD_TICKS = 140;
    private static final float WAVELENGTH_BLOCKS = 6;

    private final HangingPearlRender   pearl   = new HangingPearlRender(null);
    private final CrystalCradleRender  cradle  = new CrystalCradleRender(null);
    private final KnowledgeColumnRender columns = new KnowledgeColumnRender(null);

    /**
     * @param toViewer the way to the stage's camera, in scene blocks
     */
    void submit(PoseStack poseStack, SubmitNodeCollector collector, SceneFrame frame, Vector3f toViewer, float worldTime)
    {
        var viewer = new Vector3f(toViewer).mul(VIEWER_DISTANCE);
        for (var shown : frame.cradles())
        {
            poseStack.pushPose();
            poseStack.translate(shown.pos().getX(), shown.pos().getY(), shown.pos().getZ());
            var state = CrystalCradleRender.scene(shown.pos(), shown.kind(), shown.held(), shown.grown(), shown.draining(), shown.source(), shown.pool(),
                    worldTime, relative(viewer, shown.pos()));
            cradle.submit(state, poseStack, collector, null);
            poseStack.popPose();
        }

        for (var shown : frame.pearls())
        {
            poseStack.pushPose();
            poseStack.translate(shown.pos().getX(), shown.pos().getY(), shown.pos().getZ());
            pearl.submit(pearl(shown, frame.pearls(), viewer, worldTime), poseStack, collector, null);
            poseStack.popPose();
        }

        for (var lens : frame.lenses())
        {
            poseStack.pushPose();
            poseStack.translate(lens.pearl().getX(), lens.pearl().getY(), lens.pearl().getZ());
            CoalescingLensRender.submit(new CoalescingLensRender.Input(HangingPearlRender.center(1), lens.below(), lens.rgb(), worldTime,
                    LightCoordsUtil.FULL_BRIGHT, lens.vessel()), poseStack, collector);
            poseStack.popPose();
        }

        // The wave runs out from the middle of the columns, as KnowledgeColumnTile finds it for a cluster: a scene stands its columns as one
        double centerX = 0;
        double centerZ = 0;
        int standing = 0;
        for (var block : frame.blocks())
        {
            if (!(block.state().getBlock() instanceof KnowledgeColumnBlock))
                continue;
            int mask = KnowledgeColumnBlock.maskOf(block.state());
            for (int quarter = 0; quarter < 4; quarter++)
            {
                if ((mask & 1 << quarter) == 0)
                    continue;
                centerX += block.pos().getX() + KnowledgeMath.columnCenterX(quarter);
                centerZ += block.pos().getZ() + KnowledgeMath.columnCenterZ(quarter);
                standing++;
            }
        }
        if (standing > 0)
        {
            centerX /= standing;
            centerZ /= standing;
        }

        for (var block : frame.blocks())
        {
            if (!(block.state().getBlock() instanceof KnowledgeColumnBlock))
                continue;
            poseStack.pushPose();
            poseStack.translate(block.pos().getX(), block.pos().getY(), block.pos().getZ());
            columns.submit(column(block, worldTime, centerX, centerZ), poseStack, collector, null);
            poseStack.popPose();
        }
    }

    private static Vector3f relative(Vector3f viewer, BlockPos pos)
    {
        return new Vector3f(viewer).sub(pos.getX(), pos.getY(), pos.getZ());
    }

    private static HangingPearlRender.State pearl(SceneFrame.ShownPearl shown, List<SceneFrame.ShownPearl> all, Vector3f viewer, double time)
    {
        var state = new HangingPearlRender.State();
        state.blockPos = shown.pos();
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        state.share = shown.share();
        state.time = time;
        state.tick = (long) time;
        state.seed = shown.seed();
        state.fed = shown.fed();
        // As in the world: a pearl not yet ripe and not fed dims its seams while it waits
        state.starved = !shown.fed() && shown.share() < 1;
        state.camera = relative(viewer, shown.pos());

        var moment = PearlTremor.at(shown.seed(), shown.choirSeed(), shown.sync(), time);
        state.tremor = moment.intensity();
        for (int age = 1; age <= AFTERIMAGES; age++)
            state.afterTremors[age - 1] = PearlTremor.at(shown.seed(), shown.choirSeed(), shown.sync(), time - age).intensity();

        state.superfluid = shown.units();
        state.draw = shown.draw();
        if (shown.drawTo() != null)
            state.drawTo = new Vector3f((float) shown.drawTo().x - shown.pos().getX(), (float) shown.drawTo().y - shown.pos().getY(),
                    (float) shown.drawTo().z - shown.pos().getZ());
        for (var pour : shown.pours())
        {
            var offset = new Vector3f(pour.cradle().getX() - shown.pos().getX(), pour.cradle().getY() - shown.pos().getY(), pour.cradle().getZ() - shown.pos().getZ());
            state.pours.add(new HangingPearlRender.Pour(offset, pour.shown(), pour.forming()));
        }
        if (state.superfluid > 0 || state.draw >= 0 || !state.pours.isEmpty())
        {
            for (int age = 0; age < RING_SETTLE; age++)
            {
                float past = PearlTremor.at(shown.seed(), shown.choirSeed(), shown.sync(), time - age).intensity();
                state.ringTremor = Math.max(state.ringTremor, past * (1 - (float) age / RING_SETTLE));
            }
        }

        // A thread to each pearl of its choir shuddering with it, drawn by the lower of the two so it is drawn once, as in the world
        if (moment.shared() && moment.intensity() > 0)
        {
            var own = HangingPearlRender.center(shown.share());
            for (var other : all)
            {
                if (other == shown || other.choirSeed() != shown.choirSeed() || other.pos().asLong() < shown.pos().asLong()
                    || other.pos().distSqr(shown.pos()) > PearlBalance.REACH * PearlBalance.REACH)
                    continue;
                var theirs = PearlTremor.at(other.seed(), other.choirSeed(), other.sync(), time);
                if (!theirs.shared() || theirs.intensity() <= 0)
                    continue;
                var end = HangingPearlRender.center(other.share()).add(other.pos().getX() - shown.pos().getX(), other.pos().getY() - shown.pos().getY(),
                        other.pos().getZ() - shown.pos().getZ());
                state.threads.add(new Vector3f(own));
                state.threads.add(end);
                state.threadStrengths.add(Math.min(moment.intensity(), theirs.intensity()));
            }
        }
        return state;
    }

    /** Linked and risen, each of its columns at the height it rests at, the wave running across them. */
    private static KnowledgeColumnRender.State column(SceneFrame.ShownBlock block, float worldTime, double centerX, double centerZ)
    {
        var state = new KnowledgeColumnRender.State();
        var pos = block.pos();
        state.blockPos = pos;
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        state.mask = KnowledgeColumnBlock.maskOf(block.state());
        state.boundlessMask = KnowledgeColumnBlock.boundlessMaskOf(block.state());
        state.variety = pos.hashCode();
        state.linked = true;
        float time = worldTime % WAVE_PERIOD_TICKS;
        for (int quarter = 0; quarter < state.rises.length; quarter++)
        {
            double dx = pos.getX() + KnowledgeMath.columnCenterX(quarter) - centerX;
            double dz = pos.getZ() + KnowledgeMath.columnCenterZ(quarter) - centerZ;
            float wave = KnowledgeColumnBlock.COLUMN_WAVE_HEIGHT * (float) KnowledgeMath.columnWave(time, Math.sqrt(dx * dx + dz * dz), WAVE_PERIOD_TICKS,
                    WAVELENGTH_BLOCKS);
            state.rises[quarter] = block.appear() * (KnowledgeColumnBlock.restingRise(pos, quarter) + wave);
        }
        return state;
    }
}
