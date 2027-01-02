package net.voxelindustry.voidheart.client.render.conquest.daylight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.scene.ConquestCue;
import net.voxelindustry.voidheart.client.scene.SceneFrame.ShownConquest;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.joml.Matrix4f;

/** Draws the seam of daylight in something a research scene sets Firstlight in, as far as it is lit. */
public final class DaylightStage
{
    private DaylightStage()
    {
    }

    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, ShownConquest now)
    {
        var cue = (ConquestCue.Daylight) now.cue();
        float held = now.level(cue.held());
        if (held <= 0)
            return;
        var at = cue.at();
        var place = new Matrix4f();
        var seam = switch (cue.set())
        {
            case DRUM, PERCH ->
            {
                place.translation(0.5F, 0, 0.5F).rotateY(-Mth.HALF_PI * StationGeometry.turns(cue.faces()));
                yield cue.set() == Betterment.DRUM ? Seam.DRUM : Seam.PERCH;
            }
            case CORE ->
            {
                place.translation(0.5F, 0.5F, 0.5F);
                yield Seam.core(cue.faces());
            }
            case LENS -> Seam.table(OculusFootprint.of(BlockPos.betweenClosedStream(at, at.offset(cue.side() - 1, 0, cue.side() - 1)).map(BlockPos::immutable).toList()));
        };
        poseStack.pushPose();
        poseStack.translate(at.getX(), at.getY(), at.getZ());
        SeamLight.submit(poseStack, collector, seam, place, cue.set(), held, now.ticks(), 0);
        poseStack.popPose();
    }
}
