package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.works.OfficiantFolds;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The folds an Officiant opens over its station: a small flat diamond of void, rimmed in copper like the Fold's inlay, unfolds from a point on the
 * block, lets an item rise out of it or sink into it, and folds shut. A teal glint runs once around its rim while it is open. Laid items are the
 * station's own, raised by their renderers through {@link #rise}; taken ones and a table's craft are drawn here. A table's ingredients rise out of
 * the fold one after another and settle flat on the cells of the table's grid; then they draw together into the middle as the result grows there,
 * larger, and sinks back into the fold.
 * <p>
 * The body is {@link VoidHeartRenderTypes#tint}, blended so it stays dark by day; the rim and glint are {@link VoidHeartRenderTypes#radiant}, added
 * without writing depth. All lie a hair above the block's top. A table's items take the world's light, as items lying on it would. Per frame: at most
 * a rite's nine folds, three quads each, and up to ten items for a table's craft.
 */
public final class OfficiantFoldRender
{
    private static final Identifier BODY_TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/misc/reckoning_plate.png");
    private static final Identifier RIM_TEXTURE   = Identifier.fromNamespaceAndPath(MODID, "textures/misc/reckoning_rim.png");
    private static final Identifier GLINT_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/ley_sight_mote.png");

    private static final RenderType BODY_TYPE  = VoidHeartRenderTypes.tint(BODY_TEXTURE);
    private static final RenderType RIM_TYPE   = VoidHeartRenderTypes.radiant(RIM_TEXTURE);
    private static final RenderType GLINT_TYPE = VoidHeartRenderTypes.radiant(GLINT_TEXTURE);

    private static final int   BODY_RGB    = 0x3A2C4C;
    private static final float BODY_ALPHA  = 0.95F;
    private static final int   RIM_RGB     = 0xA8603A;
    private static final float RIM_ALPHA   = 0.8F;
    private static final int   GLINT_RGB   = 0x7CE8D6;
    private static final float GLINT_ALPHA = 0.95F;
    private static final float GLINT_LENGTH = 0.11F;
    private static final float GLINT_HALF   = 0.028F;

    /** Corner to corner across the open fold, in blocks. */
    private static final float SIZE = 0.5F;
    /** How far above the block's top it lies, clear of its face. */
    private static final float LIFT = 0.012F;
    private static final float BODY_LIFT = LIFT;
    private static final float RIM_LIFT  = LIFT + 0.003F;
    private static final float GLINT_LIFT = LIFT + 0.006F;

    private static final long OPEN_MILLIS  = 250;
    private static final long MOVE_MILLIS  = 400;
    private static final long CLOSE_MILLIS = 250;
    private static final long PASS_OPEN_MILLIS  = 200;
    private static final long PASS_RISE_MILLIS  = 300;
    private static final long PASS_SINK_MILLIS  = 300;
    private static final long PASS_CLOSE_MILLIS = 200;
    private static final long JITTER_MILLIS = 50;
    private static final float TURN_JITTER  = 15 * Mth.DEG_TO_RAD;

    // A table's craft: when each part starts, from the fold opening
    private static final long CRAFT_STAGGER_MILLIS = 60;
    private static final long CRAFT_LAY_MILLIS     = 300;
    private static final long CRAFT_HOLD_MILLIS    = 250;
    private static final long CRAFT_MERGE_MILLIS   = 300;
    private static final long CRAFT_SHOW_MILLIS    = 250;
    private static final long CRAFT_SINK_MILLIS    = 300;
    /** The centres of the crafting table's grid cells across its top, in blocks: two-pixel cells at pixels 5, 8 and 11. */
    private static final float[] CELLS = { 5 / 16F, 8 / 16F, 11 / 16F };
    /** An ingredient lying on its cell, a little wider than the cell so it reads. */
    private static final float GRID_SCALE  = 0.17F;
    private static final float GRID_LIFT   = 0.03F;
    /** How high an ingredient arcs over on its way from the fold to its cell. */
    private static final float GRID_ARC    = 0.14F;
    /** The result over the middle of the table, larger than as it lies on the ground. */
    private static final float RESULT_SCALE = 1.7F;
    private static final float RESULT_REST  = 0.3F;

    /** How far under its resting place an item starts its rise, or ends its sinking. */
    public static final float RISE_DROP   = 0.5F;
    public static final float RISE_SHRINK = 0.4F;

    /**
     * @param start when it begins opening, a little off the beat
     * @param turn  how far its diamond is turned from square to the block
     * @param glint the corner its glint starts from
     */
    private record Fold(BlockPos pos, float rest, float plane, ItemStack item, int kind, long start, float turn, int glint, List<ItemStack> grid)
    {
        boolean isCraft()
        {
            return kind == OfficiantFolds.PASS && grid.stream().anyMatch(stack -> !stack.isEmpty());
        }

        /** When the last ingredient has settled on its cell. */
        long laid()
        {
            int count = (int) grid.stream().filter(stack -> !stack.isEmpty()).count();
            return PASS_OPEN_MILLIS + (count - 1) * CRAFT_STAGGER_MILLIS + CRAFT_LAY_MILLIS;
        }

        long merging()
        {
            return laid() + CRAFT_HOLD_MILLIS;
        }

        long sinking()
        {
            return merging() + CRAFT_MERGE_MILLIS + CRAFT_SHOW_MILLIS;
        }

        long duration()
        {
            if (isCraft())
                return sinking() + CRAFT_SINK_MILLIS + PASS_CLOSE_MILLIS;
            return kind == OfficiantFolds.PASS ? PASS_OPEN_MILLIS + PASS_RISE_MILLIS + PASS_SINK_MILLIS + PASS_CLOSE_MILLIS
                    : OPEN_MILLIS + MOVE_MILLIS + CLOSE_MILLIS;
        }

        long open()
        {
            return kind == OfficiantFolds.PASS ? PASS_OPEN_MILLIS : OPEN_MILLIS;
        }

        long close()
        {
            return kind == OfficiantFolds.PASS ? PASS_CLOSE_MILLIS : CLOSE_MILLIS;
        }

        /**
         * @return how far the diamond has unfolded, 0 shut to 1 open
         */
        float openness(long now)
        {
            long elapsed = now - start;
            if (elapsed < 0)
                return 0;
            if (elapsed < open())
                return smooth(elapsed / (float) open());
            long closing = duration() - close();
            if (elapsed < closing)
                return 1;
            return 1 - smooth((elapsed - closing) / (float) close());
        }
    }

    private static final List<Fold> FOLDS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private OfficiantFoldRender()
    {
    }

    public static void receive(OfficiantFolds.Payload payload, ClientPlayNetworking.Context context)
    {
        long start = Util.getMillis() + RANDOM.nextInt((int) JITTER_MILLIS + 1);
        float turn = (RANDOM.nextFloat() * 2 - 1) * TURN_JITTER;
        FOLDS.add(new Fold(payload.pos(), payload.rest(), payload.plane(), payload.item(), payload.kind(), start, turn, RANDOM.nextInt(4), payload.grid()));
        RECENT.addLast(payload.pos());
        while (RECENT.size() > RECENT_KEPT)
            RECENT.removeFirst();
    }

    /** Where the last few folds opened, for tests. */
    private static final java.util.Deque<net.minecraft.core.BlockPos> RECENT = new java.util.ArrayDeque<>();
    private static final int RECENT_KEPT = 16;

    /** @return where the last few folds opened, oldest first, for tests */
    public static List<net.minecraft.core.BlockPos> recent()
    {
        return List.copyOf(RECENT);
    }

    /** Forgets every fold, open and past, as the client leaves a world. */
    public static void clear()
    {
        FOLDS.clear();
        RECENT.clear();
    }

    /**
     * @return how many folds of a kind are open or opening, for tests
     */
    public static int open(int kind)
    {
        long now = Util.getMillis();
        return (int) FOLDS.stream().filter(fold -> fold.kind() == kind && now < fold.start() + fold.duration()).count();
    }

    private static float smooth(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /**
     * @return how far the item a block shows has risen out of the fold laying it, 0 still hidden to 1 at rest; 1 when no fold lays it
     */
    public static float rise(BlockPos pos)
    {
        long now = Util.getMillis();
        for (int index = FOLDS.size() - 1; index >= 0; index--)
        {
            var fold = FOLDS.get(index);
            if (fold.kind() == OfficiantFolds.LAY && fold.pos().equals(pos) && now < fold.start() + fold.duration())
                return smooth((now - fold.start() - OPEN_MILLIS) / (float) MOVE_MILLIS);
        }
        return 1;
    }

    /**
     * Where a risen item stands under its resting place, and how small, for a rise between 0 and 1.
     */
    public static void applyRise(PoseStack poseStack, float rise)
    {
        poseStack.translate(0, -(1 - rise) * RISE_DROP, 0);
        float scale = 1 - RISE_SHRINK * (1 - rise);
        poseStack.scale(scale, scale, scale);
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        long now = Util.getMillis();
        FOLDS.removeIf(fold -> now > fold.start() + fold.duration());
        if (FOLDS.isEmpty())
            return;
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;

        var camera = context.levelState().cameraRenderState.pos;
        var body = new Layer();
        var rim = new Layer();
        var glint = new Layer();
        float worldTime = GameClock.looping(level.getGameTime(), context.levelState().cameraRenderState.cameraEntityPartialTicks);
        for (var fold : FOLDS)
        {
            float open = fold.openness(now);
            if (open <= 0)
                continue;
            var corners = corners(fold, open, camera);
            float y = (float) (fold.pos().getY() + fold.plane() - camera.y);
            diamond(body, corners, y + BODY_LIFT, BODY_RGB, BODY_ALPHA * open);
            diamond(rim, corners, y + RIM_LIFT, RIM_RGB, RIM_ALPHA * open);

            // The glint runs once around the rim while it is open
            long elapsed = now - fold.start();
            long running = fold.duration() - fold.close();
            if (elapsed < running)
                glint(glint, corners, y + GLINT_LIFT, (fold.glint() + 4 * elapsed / (float) running) % 4, GLINT_ALPHA * open);

            if (fold.isCraft())
                craft(context, level, fold, now, worldTime, camera);
            else if (!fold.item().isEmpty())
                item(context, level, fold, now, worldTime, camera);
        }
        var collector = context.submitNodeCollector();
        var poseStack = context.poseStack();
        body.submit(collector, poseStack, BODY_TYPE);
        rim.submit(collector, poseStack, RIM_TYPE);
        glint.submit(collector, poseStack, GLINT_TYPE);
    }

    /**
     * @return the diamond's four corners, x and z from the camera, turned by its own angle
     */
    private static float[][] corners(Fold fold, float open, Vec3 camera)
    {
        float half = SIZE / 2 * open;
        double centerX = fold.pos().getX() + 0.5;
        double centerZ = fold.pos().getZ() + 0.5;
        var corners = new float[4][];
        for (int corner = 0; corner < 4; corner++)
        {
            float angle = fold.turn() + corner * Mth.HALF_PI;
            corners[corner] = new float[] { (float) (centerX + Mth.cos(angle) * half - camera.x), (float) (centerZ + Mth.sin(angle) * half - camera.z) };
        }
        return corners;
    }

    private static void diamond(Layer layer, float[][] corners, float y, int rgb, float alpha)
    {
        int color = ARGB.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
        layer.add(corners[0][0], y, corners[0][1], 0, 0, color);
        layer.add(corners[1][0], y, corners[1][1], 1, 0, color);
        layer.add(corners[2][0], y, corners[2][1], 1, 1, color);
        layer.add(corners[3][0], y, corners[3][1], 0, 1, color);
    }

    /**
     * @param along how far round the rim, in edges from its first corner
     */
    private static void glint(Layer layer, float[][] corners, float y, float along, float alpha)
    {
        int edge = (int) along;
        float t = along - edge;
        var from = corners[edge % 4];
        var to = corners[(edge + 1) % 4];
        float headX = Mth.lerp(t, from[0], to[0]);
        float headZ = Mth.lerp(t, from[1], to[1]);
        float dx = to[0] - from[0];
        float dz = to[1] - from[1];
        float length = Mth.sqrt(dx * dx + dz * dz);
        if (length < 1e-4F)
            return;
        dx /= length;
        dz /= length;
        float tailX = headX - dx * GLINT_LENGTH;
        float tailZ = headZ - dz * GLINT_LENGTH;
        float sideX = -dz * GLINT_HALF;
        float sideZ = dx * GLINT_HALF;
        int color = ARGB.color(Mth.clamp((int) (alpha * 255), 0, 255), GLINT_RGB);
        layer.add(tailX - sideX, y, tailZ - sideZ, 0, 0, color);
        layer.add(tailX + sideX, y, tailZ + sideZ, 0, 1, color);
        layer.add(headX + sideX, y, headZ + sideZ, 1, 1, color);
        layer.add(headX - sideX, y, headZ - sideZ, 1, 0, color);
    }

    /**
     * A taken item sinks into its fold; a passed one rises out of it, then sinks back.
     */
    private static void item(LevelRenderContext context, net.minecraft.client.multiplayer.ClientLevel level, Fold fold, long now, float worldTime, Vec3 camera)
    {
        long elapsed = now - fold.start();
        float risen;
        if (fold.kind() == OfficiantFolds.PASS)
        {
            long risingEnd = PASS_OPEN_MILLIS + PASS_RISE_MILLIS;
            risen = elapsed < risingEnd ? smooth((elapsed - PASS_OPEN_MILLIS) / (float) PASS_RISE_MILLIS)
                    : 1 - smooth((elapsed - risingEnd) / (float) PASS_SINK_MILLIS);
        }
        else
            risen = 1 - smooth((elapsed - OPEN_MILLIS) / (float) MOVE_MILLIS);
        if (risen <= 0)
            return;

        var state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, fold.item(), ItemDisplayContext.GROUND, level, null, (int) fold.pos().asLong());
        if (state.isEmpty())
            return;
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(fold.pos().getX() + 0.5 - camera.x, fold.pos().getY() + fold.rest() - camera.y, fold.pos().getZ() + 0.5 - camera.z);
        applyRise(poseStack, risen);
        poseStack.rotate(new Quaternionf().rotationY(-worldTime * Mth.DEG_TO_RAD));
        state.submit(poseStack, context.submitNodeCollector(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    /**
     * A table's craft: each ingredient rises out of the fold and arcs over to lie flat on its cell, then they draw into the middle as the result
     * grows over it, larger, before it sinks back into the fold.
     */
    private static void craft(LevelRenderContext context, net.minecraft.client.multiplayer.ClientLevel level, Fold fold, long now, float worldTime, Vec3 camera)
    {
        long elapsed = now - fold.start();
        var resolver = Minecraft.getInstance().getItemModelResolver();
        var poseStack = context.poseStack();
        int light = LightCoordsUtil.getLightCoords(level, fold.pos().above());
        double centerX = fold.pos().getX() + 0.5;
        double centerZ = fold.pos().getZ() + 0.5;
        double top = fold.pos().getY() + 1;
        float merge = smooth((elapsed - fold.merging()) / (float) CRAFT_MERGE_MILLIS);

        int order = 0;
        for (int slot = 0; slot < Math.min(9, fold.grid().size()); slot++)
        {
            var stack = fold.grid().get(slot);
            if (stack.isEmpty())
                continue;
            long laidAt = PASS_OPEN_MILLIS + order++ * CRAFT_STAGGER_MILLIS;
            float lay = smooth((elapsed - laidAt) / (float) CRAFT_LAY_MILLIS);
            if (lay <= 0 || merge >= 1)
                continue;

            var state = new ItemStackRenderState();
            resolver.updateForTopItem(state, stack, ItemDisplayContext.FIXED, level, null, slot);
            if (state.isEmpty())
                continue;
            // Added in double, so the cells stay apart however far from the origin
            double cellX = (double) fold.pos().getX() + CELLS[slot % 3];
            double cellZ = (double) fold.pos().getZ() + CELLS[slot / 3];
            double x = Mth.lerp(merge, Mth.lerp(lay, centerX, cellX), centerX);
            double z = Mth.lerp(merge, Mth.lerp(lay, centerZ, cellZ), centerZ);
            double y = top + GRID_LIFT - (1 - lay) * RISE_DROP * 0.3 + Mth.sin(lay * Mth.PI) * GRID_ARC;
            float scale = GRID_SCALE * (1 - RISE_SHRINK * (1 - lay)) * (1 - merge);
            poseStack.pushPose();
            poseStack.translate(x - camera.x, y - camera.y, z - camera.z);
            // Lying flat, face up
            poseStack.rotate(new Quaternionf().rotationX(-Mth.HALF_PI));
            poseStack.scale(scale, scale, scale);
            state.submit(poseStack, context.submitNodeCollector(), light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        // The result takes their place, larger, then sinks back into the fold
        if (fold.item().isEmpty() || merge <= 0)
            return;
        float sink = smooth((elapsed - fold.sinking()) / (float) CRAFT_SINK_MILLIS);
        float risen = merge * (1 - sink);
        if (risen <= 0)
            return;
        var state = new ItemStackRenderState();
        resolver.updateForTopItem(state, fold.item(), ItemDisplayContext.GROUND, level, null, (int) fold.pos().asLong());
        if (state.isEmpty())
            return;
        poseStack.pushPose();
        poseStack.translate(centerX - camera.x, top + RESULT_REST - camera.y, centerZ - camera.z);
        applyRise(poseStack, risen);
        poseStack.scale(RESULT_SCALE, RESULT_SCALE, RESULT_SCALE);
        poseStack.rotate(new Quaternionf().rotationY(-worldTime * Mth.DEG_TO_RAD));
        state.submit(poseStack, context.submitNodeCollector(), light, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    /**
     * @return how many ingredients of table crafts lie on their cells now, for tests
     */
    public static int ingredientsLaid()
    {
        long now = Util.getMillis();
        int laid = 0;
        for (var fold : FOLDS)
        {
            if (!fold.isCraft())
                continue;
            long elapsed = now - fold.start();
            if (elapsed >= fold.laid() && elapsed < fold.merging())
                laid += (int) fold.grid().stream().filter(stack -> !stack.isEmpty()).count();
        }
        return laid;
    }

    /**
     * @return whether a table craft's result shows over its table now, for tests
     */
    public static boolean resultShown()
    {
        long now = Util.getMillis();
        return FOLDS.stream().anyMatch(fold -> fold.isCraft() && now - fold.start() >= fold.merging() + CRAFT_MERGE_MILLIS && now - fold.start() < fold.sinking());
    }

    private static final class Layer
    {
        private final FloatArrayList vertices = new FloatArrayList();
        private final IntArrayList   colors   = new IntArrayList();

        void add(float x, float y, float z, float u, float v, int color)
        {
            vertices.add(x);
            vertices.add(y);
            vertices.add(z);
            vertices.add(u);
            vertices.add(v);
            colors.add(color);
        }

        void submit(SubmitNodeCollector collector, PoseStack poseStack, RenderType type)
        {
            if (!colors.isEmpty())
                collector.submitCustomGeometry(poseStack, type, this::emit);
        }

        private void emit(PoseStack.Pose pose, VertexConsumer buffer)
        {
            for (int i = 0; i < colors.size(); i++)
            {
                int at = i * 5;
                buffer.addVertex(pose, vertices.getFloat(at), vertices.getFloat(at + 1), vertices.getFloat(at + 2))
                        .setColor(colors.getInt(i))
                        .setUv(vertices.getFloat(at + 3), vertices.getFloat(at + 4))
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightCoordsUtil.FULL_BRIGHT)
                        .setNormal(pose, 0, 1, 0);
            }
        }
    }
}
