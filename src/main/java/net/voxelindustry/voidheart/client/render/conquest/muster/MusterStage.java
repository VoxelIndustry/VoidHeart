package net.voxelindustry.voidheart.client.render.conquest.muster;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.scene.ConquestCue;
import net.voxelindustry.voidheart.client.scene.SceneFrame.ShownConquest;
import net.voxelindustry.voidheart.common.content.conquest.muster.Departure;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.Trail;

/** Draws what moves on a research scene's Skull Perch, and the skulls cast on one, with the renderers that draw real ones. */
public final class MusterStage
{
    private static final int SEED = 7;

    private MusterStage()
    {
    }

    public static void perch(PoseStack poseStack, SubmitNodeCollector collector, ShownConquest now, ConquestCue.Perch cue)
    {
        var state = new PerchRender.State();
        state.lightCoords = state.overLight = LightCoordsUtil.FULL_BRIGHT;
        PerchRender.stand(state, cue.front(), Mth.ceil(now.level(cue.bones())), Mth.ceil(now.level(cue.leads())));
        float left = now.since(cue.skull().departs()), cast = now.level(cue.skull().pieces());
        state.off = left >= 0 ? Departure.bared(left) : 1 - Mth.smoothstep(Math.clamp(cast - MusterBalance.HOODED, 0, 1));
        state.age = now.ticks();
        poseStack.pushPose();
        poseStack.translate(cue.foot().getX(), cue.foot().getY(), cue.foot().getZ());
        PerchRender.draw(state, poseStack, collector);
        poseStack.popPose();
    }

    public static void skull(PoseStack poseStack, SubmitNodeCollector collector, ShownConquest now, ConquestCue.Skull cue)
    {
        var shown = now.creature(cue.goes());
        int pieces = Mth.floor(now.level(cue.pieces()));
        if (shown == null || pieces == 0)
            return;
        float left = now.since(cue.departs());
        boolean stuck = cue.stuck().stream().anyMatch(held -> now.since(held.from()) >= 0 && now.since(held.to()) < 0);
        var state = new CommandingSkullRender.State();
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        state.pieces = pieces;
        state.seed = SEED;
        state.card = cue.card();
        state.lit = left >= Departure.HOOD;
        state.hooded = !state.lit && pieces >= MusterBalance.HOODED;
        state.yaw = shown.yaw();
        state.time = now.ticks();
        state.glow = Math.clamp((left - Departure.HOOD) / (Departure.EYES - Departure.HOOD), 0, 1) * (stuck ? CommandingSkullRender.gutters(state.time) : 1);
        state.going.set(0, 0, Math.min(1, shown.walkSpeed()) * (float) Trail.PACE);
        poseStack.pushPose();
        poseStack.translate(shown.pos().x, shown.pos().y, shown.pos().z);
        CommandingSkullRender.draw(state, poseStack, collector);
        poseStack.popPose();
    }
}
