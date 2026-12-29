package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BarrenGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Draws a research scene's Monstrance and the graft on it as the world draws them: each a stand-in made once in the client's level, never added to it, which
 * is told how it stands at the scene's time before it is drawn.
 */
public final class MonstranceStageRender
{
    /** Clear of the stand-ins of a scene's creatures, and negative as theirs are, so they never meet a real entity's. */
    private static final int   FLOWER_ID = -5000, GRAFT_ID = -5001;
    /** For how long a graft shakes from a blow, in ticks. */
    private static final int   SHAKES = 10;
    /** What a graft in a scene has left of its health after each blow. */
    private static final float KEEPS  = 0.8F;

    private final CameraRenderState camera = new CameraRenderState();
    private @Nullable ClientLevel   level;
    private @Nullable Monstrance    flower;
    private @Nullable BarrenGraft   graft;

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, List<SceneFrame.ShownFlower> flowers, int light)
    {
        var now = Minecraft.getInstance().level;
        if (flowers.isEmpty() || now == null)
            return;
        if (level != now)
        {
            level = now;
            flower = new Monstrance(InvasionContent.MONSTRANCE, now);
            flower.setId(FLOWER_ID);
            graft = new BarrenGraft(InvasionContent.BARREN_GRAFT, now);
            graft.setId(GRAFT_ID);
        }
        for (var shown : flowers)
            submit(poseStack, collector, shown, light);
    }

    private void submit(PoseStack poseStack, SubmitNodeCollector collector, SceneFrame.ShownFlower shown, int light)
    {
        var script = shown.flower();
        // A scene's moments fall on whole ticks, so its age and what it withers by are the same way into one
        int ticks = Mth.floor(shown.age());
        flower.stage(new Monstrance.Staged(script.size(), script.yaw(), List.of(script.strain()), script.petals(), ticks, shown.dull(), shown.open(), shown.knit(), shown.fed(), shown.spun(),
                shown.withers() < 0 ? -1 : Mth.floor(shown.withers())));
        double x = script.foot().getX() + 0.5, y = script.foot().getY(), z = script.foot().getZ() + 0.5;
        submit(poseStack, collector, flower, shown.age() - ticks, x, y, z, light);
        if (!shown.grafted())
            return;
        int hurt = shown.struck() < 0 ? 0 : Math.max(0, SHAKES - Mth.floor(shown.struck()));
        graft.stage(flower, script.side(), hurt, shown.struck() < 0 ? 1 : KEEPS);
        submit(poseStack, collector, graft, shown.age() - ticks, x, y + BarrenGraft.UP, z, light);
    }

    private void submit(PoseStack poseStack, SubmitNodeCollector collector, Entity standIn, float partialTicks, double x, double y, double z, int light)
    {
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        var state = dispatcher.extractEntity(standIn, partialTicks);
        state.lightCoords = light;
        state.nameTag = null;
        state.shadowRadius = 0;
        state.shadowPieces.clear();
        dispatcher.submit(state, camera, x, y, z, poseStack, collector);
    }
}
