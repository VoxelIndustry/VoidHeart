package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.client.palatine.PalatineFlaresClient;
import net.voxelindustry.voidheart.client.render.energy.BlockQuads;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.ShardDrift;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The fragments a fallen shard holds, going round it: each a few of the halls' own blocks, turning over as it goes, lit by the light where it is and
 * shaded by which way its faces look as they turn. Drawn solid through the moving blocks' render types, so they and the land hide each other.
 */
public final class ShardDriftRender
{
    private static final double REACH = 320;
    private static final ChunkSectionLayer[] LAYERS = { ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT, ChunkSectionLayer.TRANSLUCENT };

    private static int drawn;

    /** A fragment as it lies this frame. */
    private record Placed(ShardDrift.Fragment fragment, PoseStack pose, float[] shades, int light)
    {
    }

    private ShardDriftRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(ShardDriftRender::collectSubmits);
    }

    /** How many fragments were drawn last frame, for tests. */
    public static int drawn()
    {
        return drawn;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        drawn = 0;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || level.dimension() != VoidPalatine.WORLD_KEY || PalatineFlaresClient.drifts().isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        double seconds = PalatineBreath.seconds(level.getGameTime(), minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        double reach = Math.min(REACH, minecraft.options.getEffectiveRenderDistance() * 16.0);
        var placed = new ArrayList<Placed>();
        for (var held : PalatineFlaresClient.drifts())
        {
            double dx = held.x() - camera.x;
            double dz = held.z() - camera.z;
            // Only round a shard the land holds
            if (dx * dx + dz * dz > reach * reach || !level.getBlockState(BlockPos.containing(held.x(), held.y(), held.z())).is(PalatineContent.SHARD))
                continue;
            for (var fragment : held.fragments())
            {
                double[] at = fragment.at(seconds);
                var turn = new Quaternionf().rotationAxis((float) fragment.turn(seconds), (float) fragment.spin()[0], (float) fragment.spin()[1], (float) fragment.spin()[2]);
                var pose = new PoseStack();
                pose.mulPose(context.poseStack().last().pose());
                pose.translate(at[0] - camera.x, at[1] - camera.y, at[2] - camera.z);
                pose.rotate(turn);
                pose.translate(-fragment.size()[0] / 2.0, -fragment.size()[1] / 2.0, -fragment.size()[2] / 2.0);
                placed.add(new Placed(fragment, pose, shades(turn), LightCoordsUtil.getLightCoords(level, BlockPos.containing(at[0], at[1], at[2]))));
            }
        }
        drawn = placed.size();
        if (placed.isEmpty())
            return;
        for (var layer : LAYERS)
        {
            var type = switch (layer)
            {
                case SOLID -> RenderTypes.solidMovingBlock();
                case CUTOUT -> RenderTypes.cutoutMovingBlock();
                case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
            };
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), type, (pose, buffer) -> placed.forEach(each -> draw(each, layer, buffer)));
        }
    }

    /** How bright each of a turned block's faces is, as the world shades a face by which way it looks, blended for the ways between. */
    private static float[] shades(Quaternionf turn)
    {
        var shades = new float[6];
        for (var direction : Direction.values())
        {
            var n = turn.transform(new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ()));
            shades[direction.get3DDataValue()] = n.x * n.x * 0.6F + n.y * n.y * (n.y > 0 ? 1 : 0.5F) + n.z * n.z * 0.8F;
        }
        return shades;
    }

    private static void draw(Placed placed, ChunkSectionLayer layer, VertexConsumer buffer)
    {
        var fragment = placed.fragment();
        int[] size = fragment.size();
        var pose = placed.pose();
        var instance = new QuadInstance();
        for (int vertex = 0; vertex < 4; vertex++)
            instance.setLightCoords(vertex, placed.light());
        for (int i = 0; i < size[0]; i++)
        {
            for (int j = 0; j < size[1]; j++)
            {
                for (int k = 0; k < size[2]; k++)
                {
                    if (!fragment.holds(i, j, k))
                        continue;
                    var state = PalatineBlocks.state(fragment.material(), i, j, k, (x, y, z) -> fragment.holds(x, y, z) ? fragment.material() : PalatineMaterial.AIR);
                    pose.pushPose();
                    pose.translate(i, j, k);
                    for (var quad : BlockQuads.of(state))
                    {
                        var face = quad.direction();
                        if (quad.materialInfo().layer() != layer || fragment.holds(i + face.getStepX(), j + face.getStepY(), k + face.getStepZ()))
                            continue;
                        int color = quad.materialInfo().shadeDirectionOverride() == null ? ARGB.gray(placed.shades()[face.get3DDataValue()]) : -1;
                        for (int vertex = 0; vertex < 4; vertex++)
                            instance.setColor(vertex, color);
                        buffer.putBakedQuad(pose.last(), quad, instance);
                    }
                    pose.popPose();
                }
            }
        }
    }
}
