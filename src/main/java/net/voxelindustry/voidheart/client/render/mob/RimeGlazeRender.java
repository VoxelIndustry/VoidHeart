package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.rune.GlazeCells;
import net.voxelindustry.voidheart.common.content.rune.RimeGlaze;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Rime Glaze's sheet: a film of void-ice on the top of each floor block it covers, lit by the world. It frosts over from its caster outward as it is laid,
 * and cracking, its columns go one by one from the edges and the far end, each thinning out as it goes. At most two dozen quads.
 */
public class RimeGlazeRender extends EntityRenderer<RimeGlaze, RimeGlazeRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/void_ice.png");
    private static final RenderType TYPE    = RenderTypes.entityTranslucent(TEXTURE);
    /** How far over the floor's top it lies, its alpha, how many ticks it takes to frost out to its far end, and how much of a column's rank it fades over. */
    private static final float LIFT    = 0.015F;
    private static final int   ALPHA   = 220;
    private static final float FROSTS  = 6;
    private static final float FADING  = 0.15F;

    public record Cell(float x, float y, float z, int alpha, int light)
    {
    }

    public static class State extends EntityRenderState
    {
        public final List<Cell> cells = new ArrayList<>();
    }

    public RimeGlazeRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRender(RimeGlaze glaze, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z, float partialTicks)
    {
        // The sheet reaches well past the entity's own box
        return frustum.isVisible(new AABB(glaze.blockPosition()).inflate(GlazeCells.LENGTH + 1, 3, GlazeCells.LENGTH + 1));
    }

    @Override
    public void extractRenderState(RimeGlaze glaze, State state, float partialTicks)
    {
        super.extractRenderState(glaze, state, partialTicks);
        state.cells.clear();
        float age = glaze.tickCount + partialTicks;
        float cracked = glaze.cracked(partialTicks);
        var origin = glaze.position();
        for (var cell : glaze.cells())
        {
            // Frosting out from the caster, and cracking away from the edges in
            float frost = Mth.clamp(age / FROSTS - cell.rank(), 0, 1);
            float left = cracked <= 0 ? 1 : Mth.clamp((1 - cracked - cell.rank()) / FADING, 0, 1);
            float shown = Math.min(frost * 2, 1) * left;
            if (shown <= 0)
                continue;
            var floor = cell.floor();
            int light = net.minecraft.util.LightCoordsUtil.getLightCoords(glaze.level(), floor.above());
            state.cells.add(new Cell((float) (floor.getX() - origin.x), (float) (floor.getY() + 1 - origin.y), (float) (floor.getZ() - origin.z),
                    Math.round(ALPHA * shown), light));
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.cells.isEmpty())
        {
            var cells = List.copyOf(state.cells);
            collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
            {
                for (var cell : cells)
                {
                    float x = cell.x(), y = cell.y() + LIFT, z = cell.z();
                    int color = ARGB.color(cell.alpha(), 255, 255, 255);
                    // Facing up, wound counter-clockwise seen from above
                    buffer.addVertex(pose, x, y, z).setColor(color).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(cell.light()).setNormal(pose, 0, 1, 0);
                    buffer.addVertex(pose, x, y, z + 1).setColor(color).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(cell.light()).setNormal(pose, 0, 1, 0);
                    buffer.addVertex(pose, x + 1, y, z + 1).setColor(color).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(cell.light()).setNormal(pose, 0, 1, 0);
                    buffer.addVertex(pose, x + 1, y, z).setColor(color).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(cell.light()).setNormal(pose, 0, 1, 0);
                }
            });
        }
        super.submit(state, poseStack, collector, camera);
    }
}
