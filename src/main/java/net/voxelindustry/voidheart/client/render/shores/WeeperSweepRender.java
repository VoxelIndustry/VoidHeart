package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperSweep;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Weeper's veil of blood: a sheet a block a cell from the hall's floor to its vault and across its whole width but for its gaps, in the same pouring
 * blood as the veil that seals the hall, its frames stepped on together. It takes the hall's light; nothing of it glows.
 */
public class WeeperSweepRender extends EntityRenderer<WeeperSweep, WeeperSweepRender.State>
{
    /** The blood veil block's texture, eight frames of pouring blood stacked down it, stepped here by hand. */
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/shores/blood_veil.png");
    private static final RenderType TYPE    = RenderTypes.entityTranslucentCull(TEXTURE);
    private static final int        FRAMES  = 8;
    private static final int        COLOR   = ARGB.white(1F);

    public static class State extends EntityRenderState
    {
        int   gaps;
        int   width;
        int   height;
        float age;
    }

    public WeeperSweepRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(WeeperSweep sweep, State state, float partialTicks)
    {
        super.extractRenderState(sweep, state, partialTicks);
        state.gaps = sweep.gaps();
        state.width = sweep.width();
        state.height = sweep.height();
        state.age = sweep.tickCount + partialTicks;
    }

    @Override
    protected AABB getBoundingBoxForCulling(WeeperSweep sweep, float partialTicks)
    {
        return new AABB(sweep.westX(), sweep.getY(), sweep.getZ() - 0.5, sweep.westX() + sweep.width(), sweep.getY() + sweep.height(), sweep.getZ() + 0.5);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        int light = state.lightCoords;
        int frame = (int) state.age % FRAMES;
        float v0 = (float) frame / FRAMES;
        float v1 = (float) (frame + 1) / FRAMES;
        float west = -state.width / 2F;
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            for (int column = 0; column < state.width; column++)
            {
                if (WeeperPattern.open(state.gaps, column))
                    continue;
                float x0 = west + column, x1 = x0 + 1;
                for (int row = 0; row < state.height; row++)
                {
                    float y0 = row, y1 = row + 1;
                    // Once a side, the back wound the other way, so neither is culled or turned dark
                    quad(pose, buffer, x0, x1, y0, y1, v0, v1, 1, light);
                    quad(pose, buffer, x1, x0, y0, y1, v0, v1, -1, light);
                }
            }
        });
    }

    /** One cell of the sheet, facing south for a normal of 1 and north for -1. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float x0, float x1, float y0, float y1, float v0, float v1, float normal, int light)
    {
        vertex(pose, buffer, x0, y0, 0, v1, normal, light);
        vertex(pose, buffer, x1, y0, 1, v1, normal, light);
        vertex(pose, buffer, x1, y1, 1, v0, normal, light);
        vertex(pose, buffer, x0, y1, 0, v0, normal, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float u, float v, float normal, int light)
    {
        buffer.addVertex(pose, x, y, 0)
                .setColor(COLOR)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 0, normal);
    }
}
