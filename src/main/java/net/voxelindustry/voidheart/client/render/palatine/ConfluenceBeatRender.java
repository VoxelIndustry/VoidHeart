package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.palatine.ConfluenceBeatClient;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.world.palatine.ConfluenceBeat;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayList;

/**
 * A confluence's light on the land: the drops down its feeders and outflows, drawn as the conduits' own are, each sinking through the bulb as a mote into
 * its core, the core's glow swelling through the glass at each beat and a corona round the bulb with it. All of it is additive and writes no depth; the
 * bulb's dark glass, drawn after, lies over what is inside it and dims it, so that is drawn stronger than what lies outside. Further off
 * only the flare each beat sends out along the lines shows ({@link net.voxelindustry.voidheart.common.world.palatine.PalatineFlares}).
 */
public final class ConfluenceBeatRender
{
    private static final double REACH = 320;
    /** The light inside the glass, which lets about a fifth of it out. */
    private static final int INSIDE = 0x3CFFA8;
    private static final float[] CORE_RADII = { 0, 0.35F, 0.7F, 0.98F };
    private static final float[] CORE = { 1, 0.95F, 0.55F, 0 };
    /** The corona outside it, in shares of the bulb's radius. */
    private static final int OUTSIDE = 0x2E966B;
    private static final float[] CORONA_RADII = { 0.8F, 1.02F, 1.35F, 2 };
    private static final float[] CORONA = { 0.1F, 0.42F, 0.16F, 0 };
    private static final float[] MOTE_RADII = { 0, 1.4F, 3.6F };
    private static final float[] MOTE = { 1, 0.9F, 0 };

    private static int drawn;

    private ConfluenceBeatRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(ConfluenceBeatRender::collectSubmits);
    }

    /** How many confluences were drawn beating last frame, for tests. */
    public static int drawn()
    {
        return drawn;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        drawn = 0;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || level.dimension() != VoidPalatine.WORLD_KEY || ConfluenceBeatClient.hearts().isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        double seconds = PalatineBreath.seconds(level.getGameTime(), minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        double reach = Math.min(REACH, minecraft.options.getEffectiveRenderDistance() * 16.0);
        var hearts = new ArrayList<ConfluenceBeat.Heart>();
        for (var heart : ConfluenceBeatClient.hearts())
        {
            double dx = heart.x() - camera.x;
            double dz = heart.z() - camera.z;
            // Only one the land holds, its feeders' glass standing
            var feeder = heart.feeders().getFirst();
            if (dx * dx + dz * dz <= reach * reach
                    && level.getBlockState(BlockPos.containing(feeder.x() - 1.5, feeder.top() - 1.5, feeder.z() - 1.5)).is(PalatineContent.CONDUIT))
                hearts.add(heart);
        }
        drawn = hearts.size();
        if (hearts.isEmpty())
            return;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var heart : hearts)
                draw(pose, buffer, heart, heart.since(seconds), camera);
        });
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, ConfluenceBeat.Heart heart, double since, Vec3 camera)
    {
        double x = heart.x() - camera.x;
        double y = heart.y() - camera.y;
        double z = heart.z() - camera.z;
        for (int n = 0; n < heart.feeders().size(); n++)
        {
            var tube = heart.feeders().get(n);
            drops(pose, buffer, tube, ConfluenceBeat.feederHeads(heart, n, since), camera);
            double sunk = ConfluenceBeat.gathering(heart, n, since);
            if (sunk >= 0)
                SoftGlow.draw(pose, buffer, Mth.lerp(sunk, tube.x() - camera.x, x), Mth.lerp(sunk, tube.foot() - camera.y, y), Mth.lerp(sunk, tube.z() - camera.z, z),
                        MOTE_RADII, MOTE, INSIDE);
        }
        for (int n = 0; n < heart.outflows().size(); n++)
            drops(pose, buffer, heart.outflows().get(n), ConfluenceBeat.outflowHeads(heart, n, since), camera);

        float light = (float) ConfluenceBeat.light(since);
        double distance = Math.sqrt(x * x + y * y + z * z);
        // Before the lit core toward the eye, which would hide it, and never behind the eye
        double before = Math.max(0.2, 1 - (heart.core() + 1) / Math.max(1, distance));
        SoftGlow.draw(pose, buffer, x * before, y * before, z * before, scaled(CORE_RADII, (float) (heart.radius() * before)), scaled(CORE, light), INSIDE);
        SoftGlow.draw(pose, buffer, x, y, z, scaled(CORONA_RADII, heart.radius()), scaled(CORONA, light), OUTSIDE);
    }

    private static void drops(PoseStack.Pose pose, VertexConsumer buffer, ConfluenceBeat.Tube tube, double[] heads, Vec3 camera)
    {
        for (double head : heads)
            ConduitLightRender.drawDrop(pose, buffer, (float) (tube.x() - camera.x), (float) (tube.z() - camera.z), head - camera.y, tube.foot() - camera.y,
                    tube.top() - camera.y);
    }

    private static float[] scaled(float[] values, float by)
    {
        var scaled = new float[values.length];
        for (int n = 0; n < values.length; n++)
            scaled[n] = values[n] * by;
        return scaled;
    }
}
