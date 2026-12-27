package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryGeometry;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import org.joml.Vector3f;

/**
 * Draws a research scene's nursery as the world draws one, see {@link MouthView}. A scene is worked out from its tick alone while what a mouth shows follows
 * its star from tick to tick, so the last stretch of it is followed again each frame, longer than anything a mouth plays out takes.
 * <p>
 * Per frame: a couple of hundred steps of plain arithmetic for one nursery, then what the world draws of one.
 */
public final class StarStageRender
{
    private static final int REPLAYED = 240;
    /** How far back the eye is put, in blocks: a stage has no perspective, so far enough that every ray under the glass runs alike. */
    private static final float EYE_AWAY = 400;

    private StarStageRender()
    {
    }

    /** @param toViewer the way to the stage's camera, in scene blocks */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, SceneFrame.ShownNursery shown, Vector3f toViewer)
    {
        var seen = new StarMouthRender.Shown();
        int now = Mth.floor(shown.ticks());
        // On whole ticks, where a scene's moments fall, so that what follows one is as old in every frame
        for (int at = Math.max(shown.from(), now - REPLAYED); at <= now; at++)
            follow(seen, shown, at);
        follow(seen, shown, shown.ticks());

        var view = new MouthView(seen, shown.look(shown.ticks()), null, shown.ticks(), new Vec3(toViewer).scale(EYE_AWAY), shown.sinceFlare(), 1);
        var lance = shown.nursery().lance();
        poseStack.pushPose();
        poseStack.translate(lance.getX() + 0.5F, lance.getY() - NurseryLayout.HEIGHT + NurseryGeometry.SURFACE / 16F, lance.getZ() + 0.5F);
        view.under(poseStack, collector, true);
        view.over(poseStack, collector);
        poseStack.popPose();
    }

    private static void follow(StarMouthRender.Shown seen, SceneFrame.ShownNursery shown, float at)
    {
        seen.follow(shown.look(at), shown.beams(at), corner -> shown.pouring(corner, at), corner -> shown.width(corner, at), at);
    }
}
