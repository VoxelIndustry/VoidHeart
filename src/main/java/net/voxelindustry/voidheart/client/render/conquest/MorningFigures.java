package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;

/** What stands in the daylight a world's champion brings back: the light off them and the dust adrift in it. The land's own change is in the shader. */
final class MorningFigures
{
    private static final double SEEN_FROM   = 20;
    private static final int    LIGHT       = 0xFFE2A0;
    private static final float  LIGHT_ALPHA = 0.26F;
    private static final float  POOL_ALPHA  = 0.11F;
    private static final int    DUST        = 0xFFF3CC;
    private static final int    MOTES       = 34;
    private static final float  RISES       = 0.035F;
    private static final float  HIGH        = 11;
    /** How far apart one mote's places on the land lie, further than the light ever reaches across. */
    private static final float  ROOM        = 30;

    private final Morning morning;
    private final WarLand  land;
    private final WarBrush brush;
    private final float    time;
    private final float    partial;

    MorningFigures(WarScene scene, WarBrush brush, float time, float partial)
    {
        this.morning = scene.morning;
        this.land = scene.ground.land();
        this.brush = brush;
        this.time = time;
        this.partial = partial;
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (morning.light(partial) <= 0 || brush.away() >= SEEN_FROM)
            return;
        collector.submitCustomGeometry(poseStack, WarPipelines.FIGURES, this::dust);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, this::light);
    }

    /** Each mote keeps to its own place on the land for as long as it rises, so that the light passes through them rather than taking them along. */
    private void dust(PoseStack.Pose pose, VertexConsumer buffer)
    {
        float middleX = morning.x(partial);
        float middleZ = morning.z(partial);
        for (int mote = 0; mote < MOTES; mote++)
        {
            float own = (float) WarLand.chance(mote, 81, 1);
            float up = own * HIGH + time * RISES * (0.7F + 0.6F * own);
            int turn = (int) Math.floor(up / HIGH);
            up -= turn * HIGH;
            float x = near((float) WarLand.chance(mote, 82, turn) * ROOM, middleX);
            float z = near((float) WarLand.chance(mote, 83, turn) * ROOM, middleZ);
            float ground = land.top((int) x, (int) z);
            float lit = morning.over(x, z, partial);
            if (ground < 0 || lit <= 0.05F)
                continue;
            float sway = (float) Math.sin(time * 0.04F + mote) * 0.9F;
            brush.cube(pose, buffer, x + sway, ground + 1 + up, z + sway * 0.6F, 0.28F * lit * Math.min(1, Math.min(up, HIGH - up) / 2), DUST);
        }
    }

    private static float near(float place, float middle)
    {
        return place + ROOM * Math.round((middle - place) / ROOM);
    }

    private void light(PoseStack.Pose pose, VertexConsumer buffer)
    {
        float light = morning.light(partial);
        float reach = morning.reach(partial);
        float y = morning.y(partial);
        brush.halo(pose, buffer, morning.x(partial), y + 3, morning.z(partial), 7, LIGHT, LIGHT_ALPHA * light);
        brush.halo(pose, buffer, morning.x(partial), y + 2, morning.z(partial), reach * 1.5F, LIGHT, POOL_ALPHA * light);
    }
}
