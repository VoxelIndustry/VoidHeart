package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.voxelindustry.voidheart.client.scene.SceneFrame;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The fluids on a scene's stage, which have no block model for the stage to draw: water and lava blocks, and the water of a waterlogged block. Each is a box
 * with the fluid's own still texture on top and its flowing one down the sides, as the world draws a still pool, tinted as it would be with no biome around.
 * <p>
 * Render types: a fluid whose model sits in the translucent layer, as water's does, goes through translucentMovingBlock with the stage's arriving blocks; an
 * opaque one, as lava, through cutoutMovingBlock with its settled blocks. A side against a solid block or the same fluid isn't drawn, nor the top under the
 * same fluid, so a pool shows only its outside and nothing fights. At most six quads a fluid block, and a stage holds a handful.
 */
final class SceneFluidRender
{
    /** Water's colour where no biome tints it. */
    private static final int   WATER_RGB   = 0x3F76E4;
    private static final int   FULL_BRIGHT = 15728880;
    /** How much of the flowing texture's width one side shows, as the world's fluids show it. */
    private static final float SIDE_SPAN   = 0.5F;
    /** A translucent fluid's own alpha, under its texture's: its top and a side over each other would otherwise hide the floor beneath. */
    private static final int   SEEN_THROUGH = 200;
    /** Down from a full block, so the surface never meets a block's top face over it. */
    private static final float INSET       = 0.001F;

    private SceneFluidRender()
    {
    }

    static void submit(PoseStack poseStack, SubmitNodeCollector collector, List<SceneFrame.ShownBlock> blocks, Set<BlockPos> solid, Map<BlockPos, Fluid> fluids)
    {
        if (blocks.stream().noneMatch(block -> !block.state().getFluidState().isEmpty()))
            return;
        var models = Minecraft.getInstance().getModelManager().getFluidStateModelSet();
        for (boolean translucent : new boolean[] { false, true })
        {
            collector.submitCustomGeometry(poseStack, translucent ? RenderTypes.translucentMovingBlock() : RenderTypes.cutoutMovingBlock(), (pose, buffer) ->
            {
                for (var block : blocks)
                {
                    var fluid = block.state().getFluidState();
                    if (fluid.isEmpty())
                        continue;
                    var model = models.get(fluid);
                    // An arriving fluid fades in with the translucent blocks, whatever its layer
                    if (translucent != (model.layer().translucent() || block.appear() < 1))
                        continue;
                    int tint = model.tintSource() == null ? -1 : model.tintSource().color(block.state());
                    if (tint == -1 && fluid.is(FluidTags.WATER))
                        tint = WATER_RGB;
                    int full = model.layer().translucent() ? SEEN_THROUGH : 255;
                    int alpha = block.appear() >= 1 ? full : (int) (full * block.appear());
                    box(pose, buffer, block.pos(), fluid, model.stillMaterial().sprite(), model.flowingMaterial().sprite(), tint, alpha, solid, fluids);
                }
            });
        }
    }

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, BlockPos pos, FluidState fluid, TextureAtlasSprite still, TextureAtlasSprite flowing,
                            int tint, int alpha, Set<BlockPos> solid, Map<BlockPos, Fluid> fluids)
    {
        boolean covered = fluid.getType().isSame(fluids.get(pos.above()));
        float top = covered ? 1 : fluid.getOwnHeight() - INSET;
        float x0 = pos.getX();
        float y0 = pos.getY();
        float z0 = pos.getZ();
        float x1 = x0 + 1;
        float y1 = y0 + top;
        float z1 = z0 + 1;

        for (var direction : Direction.values())
        {
            var next = pos.relative(direction);
            if (solid.contains(next) || fluid.getType().isSame(fluids.get(next)))
                continue;
            int color = ARGB.multiply(ScenePictureRender.shaded(direction, alpha), 0xFF000000 | tint);
            switch (direction)
            {
                case UP -> flat(pose, buffer, still, color, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
                case DOWN -> flat(pose, buffer, still, color, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
                case NORTH -> side(pose, buffer, flowing, color, top, x1, z0, x0, z0, y0, y1);
                case SOUTH -> side(pose, buffer, flowing, color, top, x0, z1, x1, z1, y0, y1);
                case WEST -> side(pose, buffer, flowing, color, top, x0, z0, x0, z1, y0, y1);
                case EAST -> side(pose, buffer, flowing, color, top, x1, z1, x1, z0, y0, y1);
            }
        }
    }

    /** A top or bottom, its corners counter-clockwise seen from outside, as a block model's are. */
    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int color, float ax, float ay, float az, float bx, float by,
                             float bz, float cx, float cy, float cz, float dx, float dy, float dz)
    {
        vertex(pose, buffer, ax, ay, az, sprite.getU0(), sprite.getV0(), color);
        vertex(pose, buffer, bx, by, bz, sprite.getU0(), sprite.getV1(), color);
        vertex(pose, buffer, cx, cy, cz, sprite.getU1(), sprite.getV1(), color);
        vertex(pose, buffer, dx, dy, dz, sprite.getU1(), sprite.getV0(), color);
    }

    /**
     * A side from its top left corner to its top right one seen from outside, its texture cut to the fluid's height from the flowing texture's middle.
     */
    private static void side(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int color, float height, float leftX, float leftZ,
                             float rightX, float rightZ, float y0, float y1)
    {
        float u0 = sprite.getU(0);
        float u1 = sprite.getU(SIDE_SPAN);
        float vTop = sprite.getV((1 - height) * SIDE_SPAN);
        float vBottom = sprite.getV(SIDE_SPAN);
        vertex(pose, buffer, leftX, y1, leftZ, u0, vTop, color);
        vertex(pose, buffer, leftX, y0, leftZ, u0, vBottom, color);
        vertex(pose, buffer, rightX, y0, rightZ, u1, vBottom, color);
        vertex(pose, buffer, rightX, y1, rightZ, u1, vTop, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setLight(FULL_BRIGHT);
    }
}
