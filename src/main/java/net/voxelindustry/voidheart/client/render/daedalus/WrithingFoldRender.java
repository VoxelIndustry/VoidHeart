package net.voxelindustry.voidheart.client.render.daedalus;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls;
import net.voxelindustry.voidheart.common.world.daedalus.WrithingGrip;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the Writhing's wall rising around whatever it grips, from the grip synced on each creature: the ripple, the fold and the fold sinking back.
 * The shape is {@link WrithingFoldShape}'s, laid over the wall's face as a sheet cut on its texture's own pixels, so each cell is one texel of the
 * block it lies on, taken from that block's own model, and shaded as a block's faces are by which way it turns. Where it stands flat and its texels
 * haven't drifted it looks like the face itself, so it can cover it whole and fade only at its edge. Only the face of solid blocks with room in
 * front is covered, so a fold beside a doorway stops at its edge.
 * <p>
 * Per creature and frame: about 2,000 quads for a player, nothing cached but where each creature was last held, which a fold sinking back after
 * letting go stays on.
 */
public final class WrithingFoldRender
{
    private static final RenderType  TYPE          = RenderTypes.translucentMovingBlock();
    private static final int         CELLS         = 16;
    private static final double      CELL          = 1.0 / CELLS;
    /** How far off the face the sheet lies where it stands at no height, so its faded edge never fights the face for depth. */
    private static final double      LIFT          = 0.004;
    /** A block's faces are shaded by which way they turn: east and west darkest of the sides, the top lightest. */
    private static final double      SHADE_EAST_WEST   = 0.6;
    private static final double      SHADE_NORTH_SOUTH = 0.8;
    private static final double      SHADE_UP          = 1;
    private static final double      SHADE_DOWN        = 0.5;
    /** How much darker the fold is where it drops away steeply, and the slope at which it is darkest. */
    private static final double      CREASE            = 0.45;
    private static final double      CREASE_SLOPE      = 4;
    private static final double      DRAW_DISTANCE = 64;

    /** Where a creature stood against the wall, kept while it is held so the fold can sink back there once it is let go. */
    private record Anchor(double across, double up, double depth, double halfWide, double halfTall)
    {
    }

    private static final Int2ObjectOpenHashMap<Anchor> ANCHORS = new Int2ObjectOpenHashMap<>();
    private static ClientLevel lastLevel;

    private WrithingFoldRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(WrithingFoldRender::collectSubmits);
    }

    private record Fold(LivingEntity creature, WrithingWalls.Grip grip, Anchor anchor, WrithingFoldShape.Params params)
    {
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level != lastLevel)
        {
            ANCHORS.clear();
            lastLevel = level;
        }
        if (level == null)
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float partialTicks = levelState.worldPartialTicks;
        double now = GameClock.exact(level.getGameTime(), partialTicks);

        var folds = new ArrayList<Fold>();
        for (var entity : level.entitiesForRendering())
        {
            if (!(entity instanceof LivingEntity creature))
                continue;
            var grip = creature.getAttached(WrithingWalls.GRIP);
            if (grip == null)
            {
                ANCHORS.remove(creature.getId());
                continue;
            }
            if (creature.distanceToSqr(camera) > DRAW_DISTANCE * DRAW_DISTANCE)
                continue;

            var params = paramsOf(grip, now);
            if (params == null)
                continue;
            Anchor anchor;
            if (grip.stage() == WrithingGrip.Stage.SPAT)
                anchor = ANCHORS.get(creature.getId());
            else
            {
                anchor = anchorOf(creature, grip, partialTicks);
                ANCHORS.put(creature.getId(), anchor);
            }
            if (anchor == null)
                continue;
            folds.add(new Fold(creature, grip, anchor, new WrithingFoldShape.Params(anchor.halfWide(), anchor.halfTall(), anchor.depth(), params[0],
                    params[1], params[2], grip.strikes(), now)));
        }
        if (folds.isEmpty())
            return;

        var poseStack = context.poseStack();
        context.submitNodeCollector().submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            for (var fold : folds)
                draw(level, pose, buffer, camera, fold);
        });
    }

    /** How far the ripple has risen, the fold closed and the whole sunk back, or null once it has sunk away. */
    private static double[] paramsOf(WrithingWalls.Grip grip, double now)
    {
        double since = now - grip.since();
        return switch (grip.stage())
        {
            case RIPPLING -> new double[]{rippleAt(since), 0, 0};
            case SETTLING ->
            {
                double settle = since / WrithingGrip.SETTLE_TICKS;
                yield settle >= 1 ? null : new double[]{rippleAt(grip.reached()), 0, settle};
            }
            case SWALLOWED -> new double[]{1, WrithingFoldShape.smooth(0, WrithingGrip.FOLD_TICKS, since), 0};
            case SPAT ->
            {
                double settle = since / WrithingGrip.SETTLE_TICKS;
                yield settle >= 1 ? null : new double[]{1, 1, settle};
            }
            case FREE -> null;
        };
    }

    private static double rippleAt(double contact)
    {
        return WrithingFoldShape.smooth(WrithingGrip.RIPPLE_AFTER, WrithingGrip.SWALLOW_AFTER, contact);
    }

    private static Anchor anchorOf(LivingEntity creature, WrithingWalls.Grip grip, float partialTicks)
    {
        var face = grip.face();
        var position = creature.getPosition(partialTicks);
        double halfWide = creature.getBbWidth() / 2;
        double halfTall = creature.getBbHeight() / 2;
        var middle = position.add(0, halfTall, 0);
        double depth = Math.clamp(along(middle, face.getStepX(), face.getStepZ()) - plane(grip), 0, creature.getBbWidth());
        return new Anchor(across(middle, face.getStepX(), face.getStepZ()), middle.y, depth, halfWide, halfTall);
    }

    /** Where the wall's face lies along its own facing. */
    private static double plane(WrithingWalls.Grip grip)
    {
        var face = grip.face();
        return along(Vec3.atCenterOf(grip.wall()), face.getStepX(), face.getStepZ()) + 0.5;
    }

    private static double along(Vec3 point, int nx, int nz)
    {
        return point.x * nx + point.z * nz;
    }

    /** Across the face, so that across, up and out from it turn as x, y and z do. */
    private static double across(Vec3 point, int nx, int nz)
    {
        return point.x * nz - point.z * nx;
    }

    private static void draw(ClientLevel level, PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Fold fold)
    {
        var face = fold.grip().face();
        int nx = face.getStepX();
        int nz = face.getStepZ();
        // Across the face runs up crossed with out of it, so the sheet's cells wind toward whoever looks at the face
        int ux = nz;
        int uz = -nx;
        double plane = plane(fold.grip());
        var anchor = fold.anchor();
        var params = fold.params();

        double reachAcross = WrithingFoldShape.reachAcross(anchor.halfWide());
        double reachUp = WrithingFoldShape.reachUp(anchor.halfTall());
        int a0 = (int) Math.floor((anchor.across() - reachAcross) * CELLS);
        int a1 = (int) Math.ceil((anchor.across() + reachAcross) * CELLS);
        int b0 = (int) Math.floor((anchor.up() - reachUp) * CELLS);
        int b1 = (int) Math.ceil((anchor.up() + reachUp) * CELLS);
        int wide = a1 - a0 + 1;
        int tall = b1 - b0 + 1;

        double[] heights = new double[wide * tall];
        float[] alphas = new float[wide * tall];
        for (int j = 0; j < tall; j++)
        {
            for (int i = 0; i < wide; i++)
            {
                double across = (a0 + i) * CELL - anchor.across();
                double up = (b0 + j) * CELL - anchor.up();
                heights[j * wide + i] = WrithingFoldShape.height(across, up, params);
                alphas[j * wide + i] = WrithingFoldShape.alpha(across, up, params);
            }
        }

        var faces = new Long2ObjectOpenHashMap<Face>();
        var cursor = new BlockPos.MutableBlockPos();
        for (int j = 0; j < tall - 1; j++)
        {
            for (int i = 0; i < wide - 1; i++)
            {
                if (Math.max(Math.max(alphas[j * wide + i], alphas[j * wide + i + 1]), Math.max(alphas[(j + 1) * wide + i + 1], alphas[(j + 1) * wide + i])) <= 0)
                    continue;

                // The block this cell lies on, whose face the sheet covers
                int blockAcross = Math.floorDiv(a0 + i, CELLS);
                int blockUp = Math.floorDiv(b0 + j, CELLS);
                double middleAcross = blockAcross + 0.5;
                double inWall = plane - 0.5;
                cursor.set((int) Math.floor(ux * middleAcross + nx * inWall), blockUp, (int) Math.floor(uz * middleAcross + nz * inWall));
                var covered = faces.computeIfAbsent(cursor.asLong(), key -> faceOf(level, cursor, face));
                if (covered == NO_FACE)
                    continue;

                // The texel this cell shows, drifted along the way out of the mouth by the ripple's rings or the fold's pull
                double across = (a0 + i + 0.5) * CELL - anchor.across();
                double up = (b0 + j + 0.5) * CELL - anchor.up();
                double drift = WrithingFoldShape.flow(across, up, params);
                var outward = WrithingFoldShape.outward(across, up, params);
                int texelAcross = Math.floorMod(a0 + i - (int) Math.round(drift * outward[0]), CELLS);
                int texelDown = Math.floorMod(CELLS - 1 - (b0 + j) + (int) Math.round(drift * outward[1]), CELLS);
                float u0 = covered.sprite().getU(texelAcross / (float) CELLS);
                float u1 = covered.sprite().getU((texelAcross + 1) / (float) CELLS);
                float vTop = covered.sprite().getV(texelDown / (float) CELLS);
                float vBottom = covered.sprite().getV((texelDown + 1) / (float) CELLS);

                var cell = new Cell(pose, buffer, camera, heights, alphas, wide, tall, a0, b0, covered.light(), plane, nx, nz, ux, uz);
                cell.vertex(i, j, u0, vBottom);
                cell.vertex(i + 1, j, u1, vBottom);
                cell.vertex(i + 1, j + 1, u1, vTop);
                cell.vertex(i, j + 1, u0, vTop);
            }
        }
    }

    /** The texture a wall block shows on the face the sheet covers, and the light in front of it. */
    private record Face(TextureAtlasSprite sprite, int light)
    {
    }

    private static final Face NO_FACE = new Face(null, 0);
    private static final RandomSource RANDOM = RandomSource.create();
    private static final List<BlockStateModelPart> PARTS = new ArrayList<>();

    /**
     * The face of the wall block at the cursor, with the texture its own model shows there, its random variant included, or {@link #NO_FACE} when
     * that block is no wall to cover: not solid, or with no room in front.
     */
    private static Face faceOf(ClientLevel level, BlockPos.MutableBlockPos block, Direction face)
    {
        var state = level.getBlockState(block);
        if (!state.isSolidRender())
            return NO_FACE;
        var front = block.relative(face);
        if (level.getBlockState(front).isSolidRender())
            return NO_FACE;

        var models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        TextureAtlasSprite sprite = null;
        RANDOM.setSeed(state.getSeed(block));
        PARTS.clear();
        models.get(state).collectParts(RANDOM, PARTS);
        for (var part : PARTS)
        {
            var quads = part.getQuads(face);
            if (!quads.isEmpty())
            {
                sprite = quads.getFirst().materialInfo().sprite();
                break;
            }
        }
        if (sprite == null)
            sprite = models.getParticleMaterial(state).sprite();
        return new Face(sprite, LightCoordsUtil.getLightCoords(level, front));
    }

    /** One cell of the sheet being laid down, sharing what its four corners need. */
    private record Cell(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, double[] heights, float[] alphas, int wide, int tall, int a0, int b0,
                        int light, double plane, int nx, int nz, int ux, int uz)
    {
        void vertex(int i, int j, float u, float v)
        {
            double height = heights[j * wide + i];
            // Slopes across and up the sheet, one sided at its edges, for the normal it is shaded by
            int left = Math.max(i - 1, 0), right = Math.min(i + 1, wide - 1);
            int below = Math.max(j - 1, 0), above = Math.min(j + 1, tall - 1);
            double slopeAcross = (heights[j * wide + right] - heights[j * wide + left]) / (CELL * (right - left));
            double slopeUp = (heights[above * wide + i] - heights[below * wide + i]) / (CELL * (above - below));
            double normalX = nx - slopeAcross * ux;
            double normalY = -slopeUp;
            double normalZ = nz - slopeAcross * uz;
            double length = Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
            normalX /= length;
            normalY /= length;
            normalZ /= length;

            // Shaded as a block's faces are, each by how much it turns toward it, and darker where the fold drops steeply away
            double shade = normalX * normalX * SHADE_EAST_WEST + normalZ * normalZ * SHADE_NORTH_SOUTH
                           + normalY * normalY * (normalY > 0 ? SHADE_UP : SHADE_DOWN);
            shade *= 1 - CREASE * Math.clamp(Math.hypot(slopeAcross, slopeUp) / CREASE_SLOPE, 0, 1);
            int grey = (int) Math.round(Math.clamp(shade, 0, 1) * 255);

            double acrossAt = (a0 + i) * CELL;
            double upAt = (b0 + j) * CELL;
            double outAt = plane + LIFT + height;
            double x = ux * acrossAt + nx * outAt;
            double z = uz * acrossAt + nz * outAt;
            buffer.addVertex(pose, (float) (x - camera.x), (float) (upAt - camera.y), (float) (z - camera.z))
                    .setColor(grey, grey, grey, Math.round(alphas[j * wide + i] * 255))
                    .setUv(u, v)
                    .setLight(light)
                    .setNormal(pose, (float) normalX, (float) normalY, (float) normalZ);
        }
    }
}
