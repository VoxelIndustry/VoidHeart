package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.trawler.TrawlPartBlock;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the World Trawler's crown draws beyond its block model: ghosts of the cage's missing blocks while its preview runs, and, while an anchor is out,
 * the dark filament hanging from the crown's socket down into the armillary's rings.
 * <p>
 * The filament is a one-pixel square tube in {@code entitySolid}, so it writes depth and passes correctly between the rings' near and far sides. It
 * takes the world's light at the crown, swaying a little in the middle and held still at both ends.
 */
public class TrawlerCrownRender implements BlockEntityRenderer<TrawlerCrownTile, TrawlerCrownRender.State>
{
    private static final Identifier FILAMENT_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/voidstone_polished.png");

    /** Where the filament leaves the crown: the underside of its socket. */
    private static final float FILAMENT_TOP      = 3 / 16F;
    /** Where it ends, the middle of the armillary's rings, from the crown's block. */
    private static final float FILAMENT_BOTTOM   = 2.5F - TrawlerLayout.CROWN_HEIGHT;
    private static final float FILAMENT_HALF     = 0.5F / 16F;
    private static final int   FILAMENT_SEGMENTS = 6;
    private static final float FILAMENT_SWAY     = 0.045F;
    private static final float FILAMENT_SWAY_RATE = 0.035F;
    private static final int   FILAMENT_TINT     = 0xFF7C6E98;

    private static final int GHOST_COLOR    = ARGB.color(150, 255, 255, 255);
    private static final int CONFLICT_COLOR = ARGB.color(170, 255, 60, 60);
    private static final int FULL_BRIGHT    = LightCoordsUtil.FULL_BRIGHT;

    private static final int VIEW_DISTANCE = 128;

    private record Hint(BlockPos offset, BlockState block, boolean conflict)
    {
    }

    public static class State extends BlockEntityRenderState
    {
        boolean filament;
        float   time;
        int     filamentLight;
        final List<Hint> hints = new ArrayList<>();
    }

    public TrawlerCrownRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(TrawlerCrownTile crown, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(crown, state, partialTicks, cameraPosition, breakProgress);

        var level = crown.getLevel();
        state.time = level.getGameTime() + partialTicks;
        state.filament = crown.isFormed() && crown.isAnchorOut();
        state.filamentLight = LightCoordsUtil.getLightCoords(level, crown.getBlockPos().below(2));

        state.hints.clear();
        if (crown.isPreviewActive())
            collectHints(crown, state.hints);
    }

    private static void collectHints(TrawlerCrownTile crown, List<Hint> hints)
    {
        var level = crown.getLevel();
        var origin = crown.getBlockPos();
        for (var part : TrawlerLayout.parts())
        {
            var pos = origin.offset(part.offset());
            var present = level.getBlockState(pos);
            if (present.getBlock() instanceof TrawlPartBlock block && block.kind() == part.kind())
                continue;
            var wanted = part.kind() == TrawlerLayout.Kind.COLLAR ? TrawlerContent.TRAWL_COLLAR : TrawlerContent.TRAWL_RIB;
            hints.add(new Hint(part.offset(), wanted.defaultBlockState(), !present.canBeReplaced()));
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        submitHints(state, poseStack, collector);
        if (state.filament)
            collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(FILAMENT_TEXTURE),
                    (pose, buffer) -> filament(pose, buffer, state.time, state.filamentLight));
    }

    /**
     * A square tube through points from the socket down to the rings, each point's four corners shared by the segments either side of it.
     */
    private static void filament(PoseStack.Pose pose, VertexConsumer buffer, float time, int light)
    {
        float[] xs = new float[FILAMENT_SEGMENTS + 1];
        float[] ys = new float[FILAMENT_SEGMENTS + 1];
        float[] zs = new float[FILAMENT_SEGMENTS + 1];
        for (int i = 0; i <= FILAMENT_SEGMENTS; i++)
        {
            float along = i / (float) FILAMENT_SEGMENTS;
            float hold = Mth.sin(along * Mth.PI);
            xs[i] = 0.5F + hold * FILAMENT_SWAY * Mth.sin(time * FILAMENT_SWAY_RATE);
            zs[i] = 0.5F + hold * FILAMENT_SWAY * Mth.cos(time * FILAMENT_SWAY_RATE * 0.73F);
            ys[i] = Mth.lerp(along, FILAMENT_TOP, FILAMENT_BOTTOM);
        }

        float h = FILAMENT_HALF;
        float u = 2 * h;
        for (int i = 0; i < FILAMENT_SEGMENTS; i++)
        {
            float x0 = xs[i], y0 = ys[i], z0 = zs[i];
            float x1 = xs[i + 1], y1 = ys[i + 1], z1 = zs[i + 1];
            float v0 = -y0;
            float v1 = -y1;
            // Each side is wound counter-clockwise seen from outside, top edge first, so entitySolid keeps the near faces
            side(pose, buffer, x0 - h, y0, z0 + h, x0 + h, y0, z0 + h, x1 + h, y1, z1 + h, x1 - h, y1, z1 + h, u, v0, v1, light, 0, 0, 1);
            side(pose, buffer, x0 + h, y0, z0 - h, x0 - h, y0, z0 - h, x1 - h, y1, z1 - h, x1 + h, y1, z1 - h, u, v0, v1, light, 0, 0, -1);
            side(pose, buffer, x0 + h, y0, z0 + h, x0 + h, y0, z0 - h, x1 + h, y1, z1 - h, x1 + h, y1, z1 + h, u, v0, v1, light, 1, 0, 0);
            side(pose, buffer, x0 - h, y0, z0 - h, x0 - h, y0, z0 + h, x1 - h, y1, z1 + h, x1 - h, y1, z1 - h, u, v0, v1, light, -1, 0, 0);
        }
    }

    /**
     * One face of a segment, from its top edge's left and right corners to its bottom edge's right and left ones as seen from outside.
     */
    private static void side(PoseStack.Pose pose, VertexConsumer buffer,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float u, float v0, float v1, int light, float nx, float ny, float nz)
    {
        vertex(pose, buffer, ax, ay, az, 0, v0, light, nx, ny, nz);
        vertex(pose, buffer, dx, dy, dz, 0, v1, light, nx, ny, nz);
        vertex(pose, buffer, cx, cy, cz, u, v1, light, nx, ny, nz);
        vertex(pose, buffer, bx, by, bz, u, v0, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(FILAMENT_TINT)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    private static void submitHints(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (state.hints.isEmpty())
            return;

        var ghost = hintInstance(GHOST_COLOR);
        var conflict = hintInstance(CONFLICT_COLOR);
        for (var hint : state.hints)
        {
            var quads = ForgePreviewRender.quadsOf(hint.block());
            var instance = hint.conflict() ? conflict : ghost;

            poseStack.pushPose();
            poseStack.translate(hint.offset().getX(), hint.offset().getY(), hint.offset().getZ());
            collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
            {
                for (var quad : quads)
                    buffer.putBakedQuad(pose, quad, instance);
            });
            poseStack.popPose();
        }
    }

    private static QuadInstance hintInstance(int color)
    {
        var instance = new QuadInstance();
        instance.setColor(color);
        instance.setLightCoords(FULL_BRIGHT);
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        return instance;
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
