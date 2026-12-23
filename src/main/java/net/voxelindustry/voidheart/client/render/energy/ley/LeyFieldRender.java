package net.voxelindustry.voidheart.client.render.energy.ley;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;

/**
 * Everything ley draws across the land rather than on its blocks: spur seams and their motes, ward motes, settling motes and grower glints, all additive
 * glow; and the dashed rings, blended so they keep their hue.
 */
final class LeyFieldRender
{
    private LeyFieldRender()
    {
    }

    static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null)
        {
            clear();
            return;
        }
        long time = level.getGameTime();
        LeySeams.tick(level, time);
        LeyWardMotes.tick(level, time);
        LeyBursts.tick(time);
        LeyRings.tick(minecraft, time);
        LeyInk.tick(level, time);
    }

    static void clear()
    {
        LeySeams.clear();
        LeyWardMotes.clear();
        LeyBursts.clear();
        LeyRings.clear();
        LeyInk.clear();
    }

    static void collectSubmits(LevelRenderContext context)
    {
        if (Minecraft.getInstance().level == null)
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;
        float time = GameClock.looping(levelState.gameTime, partialTicks);
        double now = GameClock.exact(levelState.gameTime, partialTicks);

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            LeySeams.draw(pose, buffer, camera, time, partialTicks);
            LeyWardMotes.draw(pose, buffer, camera, now);
            LeyBursts.draw(pose, buffer, camera, now, partialTicks);
        });
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            LeyRings.draw(pose, buffer, camera, time);
            LeyInk.draw(pose, buffer, camera, time);
        });
    }
}
