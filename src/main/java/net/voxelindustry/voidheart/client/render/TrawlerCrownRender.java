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
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlPartBlock;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the World Trawler's crown draws beyond its block model: ghosts of the cage's missing blocks while its preview runs, and, while an anchor is out
 * or a harvest comes apart, the dark filament hanging from the crown's socket down into the armillary's rings.
 * <p>
 * The filament is a one-pixel square tube in {@code entitySolid}, so it writes depth and passes correctly between the rings' near and far sides. It
 * takes the world's light at the crown, swaying a little in the middle and held still at both ends.
 * <p>
 * A harvest is the hauled dungeon in small inside a translucent bubble in its theme's colour, hung on the filament's end, breaking up as threads peel off it
 * and rise straight into the cage, see {@link HarvestBubbleRender}. Come apart, it waits for room in the hold as a knot of whole pixel cubes. Only the
 * faces between a filled cube and an empty one are drawn, so no two faces share a plane; each is {@code entitySolid}, full bright, its texel picked from
 * {@code haul_globe.png} by the cube's place, with darker bands of rows drifting down it. The shell is worked out once per radius.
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

    private static final Identifier GLOBE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/haul_globe.png");
    /** One row in this many is a dark band, drifting down a row every so many ticks. */
    private static final int   GLOBE_BAND_EVERY  = 4;
    private static final int   GLOBE_BAND_TICKS  = 6;
    private static final float GLOBE_BAND_SHADE  = 0.55F;
    /** How many threads peel off at once, how long each takes to rise into the cage, its length and how fast it climbs, in pixels a tick. */
    private static final int   THREADS           = 5;
    private static final int   THREAD_PERIOD     = 36;
    private static final int   THREAD_LENGTH     = 10;
    private static final int   THREAD_RISE       = 2;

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
        /** The globe's colour, or zero without a harvest. */
        int     globeColor;
        int     globeRadius;
        /** The share of the harvest that is over. */
        float   globeSpent;
        /** How far the dungeon in the bubble has turned, in degrees. */
        float   globeSpin;
        HarvestBubbleRender.@Nullable Mesh dungeon;
        boolean globeWaiting;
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
        state.time = GameClock.looping(level.getGameTime(), partialTicks);
        var theme = crown.globeTheme() < 0 ? null : DungeonTheme.byId(crown.globeTheme());
        state.globeColor = theme == null || !crown.isFormed() ? 0 : ARGB.opaque(ArmillaryPortalRender.themeColor(theme));
        state.globeWaiting = crown.isGlobeWaiting();
        state.globeSpent = state.globeWaiting ? 1 : Math.clamp((crown.globeDone() + partialTicks) / TrawlBalance.HARVEST_TICKS, 0, 1);
        state.globeRadius = HarvestBubbleRender.radius(state.globeSpent);
        state.globeSpin = HarvestBubbleRender.spin(level.getGameTime(), partialTicks);
        var miniature = crown.globeMiniature();
        state.dungeon = state.globeColor == 0 || state.globeWaiting || miniature == null ? null : HarvestBubbleRender.mesh(miniature, theme);
        state.filament = crown.isFormed() && (crown.isAnchorOut() || state.globeColor != 0);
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
                    (pose, buffer) -> filament(pose, buffer, state.time, state.filamentLight, state.globeColor == 0 ? FILAMENT_BOTTOM : FILAMENT_BOTTOM + state.globeRadius / 16F));
        if (state.dungeon != null)
            HarvestBubbleRender.submit(poseStack, collector, state.dungeon, FILAMENT_BOTTOM, state.globeSpent, TrawlBalance.HARVEST_TICKS, state.globeColor, state.globeSpin, state.time);
        if (state.globeColor != 0)
            collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(GLOBE_TEXTURE), (pose, buffer) ->
            {
                if (state.dungeon == null)
                    globe(pose, buffer, state.globeRadius, state.globeColor, (int) state.time);
                if (!state.globeWaiting)
                    threads(pose, buffer, state.globeRadius, state.globeColor, state.time);
            });
    }

    // The harvest's globe

    /** The faces of a ball of pixel cubes of each radius, as {x, y, z, direction} with cubes counted from the ball's middle. */
    private static final int[][][] SHELLS = new int[HarvestBubbleRender.RADIUS + 1][][];

    static int[][] shell(int radius)
    {
        if (SHELLS[radius] == null)
        {
            var faces = new ArrayList<int[]>();
            for (int x = -radius; x < radius; x++)
            {
                for (int y = -radius; y < radius; y++)
                {
                    for (int z = -radius; z < radius; z++)
                    {
                        if (!inBall(x, y, z, radius))
                            continue;
                        for (var direction : net.minecraft.core.Direction.values())
                        {
                            if (!inBall(x + direction.getStepX(), y + direction.getStepY(), z + direction.getStepZ(), radius))
                                faces.add(new int[] { x, y, z, direction.ordinal() });
                        }
                    }
                }
            }
            SHELLS[radius] = faces.toArray(int[][]::new);
        }
        return SHELLS[radius];
    }

    private static boolean inBall(int x, int y, int z, int radius)
    {
        float cx = x + 0.5F, cy = y + 0.5F, cz = z + 0.5F;
        return cx * cx + cy * cy + cz * cz <= radius * radius;
    }

    private static void globe(PoseStack.Pose pose, VertexConsumer buffer, int radius, int color, int time)
    {
        int band = time / GLOBE_BAND_TICKS;
        int dark = ARGB.scaleRGB(color, GLOBE_BAND_SHADE);
        for (var face : shell(radius))
        {
            boolean banded = Math.floorMod(face[1] + band, GLOBE_BAND_EVERY) == 0;
            cube(pose, buffer, face[0], face[1], face[2], net.minecraft.core.Direction.values()[face[3]], banded ? dark : color, 1);
        }
    }

    /**
     * Threads peeling off the globe's upper half and rising straight up into the cage, each from its own place on it, shortening as it nears the
     * crown, and starting again from somewhere else.
     */
    private static void threads(PoseStack.Pose pose, VertexConsumer buffer, int radius, int color, float time)
    {
        int top = Math.round(-FILAMENT_BOTTOM * 16);
        for (int thread = 0; thread < THREADS; thread++)
        {
            float phased = time + thread * THREAD_PERIOD / (float) THREADS;
            int round = (int) (phased / THREAD_PERIOD);
            int age = (int) (phased - round * THREAD_PERIOD);
            int hash = Mth.murmurHash3Mixer(round * 31 + thread * 1_000_003);
            int x = Math.floorMod(hash, 2 * radius) - radius;
            int z = Math.floorMod(hash >> 8, 2 * radius) - radius;
            if (x == 0 && z == 0 || !inBall(x, 0, z, radius))
                continue;
            int surface = 0;
            while (inBall(x, surface + 1, z, radius))
                surface++;
            int bottom = surface + 1 + age * THREAD_RISE;
            int length = Math.min(THREAD_LENGTH, top - bottom);
            if (length <= 0)
                continue;
            for (var direction : net.minecraft.core.Direction.values())
                cube(pose, buffer, x, bottom, z, direction, color, length);
        }
    }

    /** One face of a pixel cube counted from the globe's middle, or of a column of them {@code height} tall. */
    private static void cube(PoseStack.Pose pose, VertexConsumer buffer, int x, int y, int z, net.minecraft.core.Direction direction, int color, int height)
    {
        float x0 = 0.5F + x / 16F, y0 = FILAMENT_BOTTOM + y / 16F, z0 = 0.5F + z / 16F;
        float x1 = x0 + 1 / 16F, y1 = y0 + height / 16F, z1 = z0 + 1 / 16F;
        float u0 = Math.floorMod(x * 7 + z * 3 + y * 5, 16) / 16F;
        float v0 = Math.floorMod(y * 11 + z * 5 + x, 16) / 16F;
        float u1 = u0 + 1 / 16F, v1 = v0 + 1 / 16F;
        float nx = direction.getStepX(), ny = direction.getStepY(), nz = direction.getStepZ();
        // Corners listed counter-clockwise seen from outside, so entitySolid keeps the near faces
        switch (direction)
        {
            case DOWN -> globeQuad(pose, buffer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u0, v0, u1, v1, color, nx, ny, nz);
            case UP -> globeQuad(pose, buffer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, color, nx, ny, nz);
            case NORTH -> globeQuad(pose, buffer, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, u0, v0, u1, v1, color, nx, ny, nz);
            case SOUTH -> globeQuad(pose, buffer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, v0, u1, v1, color, nx, ny, nz);
            case WEST -> globeQuad(pose, buffer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u0, v0, u1, v1, color, nx, ny, nz);
            case EAST -> globeQuad(pose, buffer, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, u0, v0, u1, v1, color, nx, ny, nz);
        }
    }

    private static void globeQuad(PoseStack.Pose pose, VertexConsumer buffer, float ax, float ay, float az, float bx, float by, float bz,
                                  float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1, int color,
                                  float nx, float ny, float nz)
    {
        globeVertex(pose, buffer, ax, ay, az, u0, v0, color, nx, ny, nz);
        globeVertex(pose, buffer, bx, by, bz, u0, v1, color, nx, ny, nz);
        globeVertex(pose, buffer, cx, cy, cz, u1, v1, color, nx, ny, nz);
        globeVertex(pose, buffer, dx, dy, dz, u1, v0, color, nx, ny, nz);
    }

    private static void globeVertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    /**
     * A square tube through points from the socket down to the rings, or to the top of the bubble in them, each point's four corners shared by the segments either side of it.
     */
    private static void filament(PoseStack.Pose pose, VertexConsumer buffer, float time, int light, float bottom)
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
            ys[i] = Mth.lerp(along, FILAMENT_TOP, bottom);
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
