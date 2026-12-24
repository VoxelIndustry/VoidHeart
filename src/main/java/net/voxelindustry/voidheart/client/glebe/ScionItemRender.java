package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A scion as a sprite of its own strain, a pixel thick as every flat item is: its {@link StrainAtlas} sketch before and behind, and the rim of each pixel
 * no other covers. Drawn cut out and writing depth, no two faces share a plane. Slots draw it once and keep it; held, dropped or framed it is about a
 * hundred quads.
 */
public class ScionItemRender implements SpecialModelRenderer<Genome>
{
    private static final int   SIZE  = StrainSketch.SIZE;
    private static final float FRONT = 8.5F / 16;
    private static final float BACK  = 7.5F / 16;

    /** The strain whose sketch it is, the same for every strain drawn alike, so slots share what they drew. */
    @Override
    public Genome extractArgument(ItemStack stack)
    {
        var shown = ScionItem.genome(stack).shown();
        StrainAtlas.scion(shown);
        return shown;
    }

    @Override
    public void submit(@Nullable Genome strain, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, boolean hasFoil,
                       int outlineColor)
    {
        if (strain == null)
            return;
        var cell = StrainAtlas.scion(strain);
        collector.submitCustomGeometry(poseStack, RenderTypes.itemCutout(StrainAtlas.TEXTURE),
                (pose, buffer) -> new Sprite(pose, buffer, cell, lightCoords, overlayCoords).draw());
    }

    private record Sprite(PoseStack.Pose pose, VertexConsumer buffer, StrainAtlas.Cell cell, int light, int overlay)
    {
        void draw()
        {
            // Corners run counter-clockwise seen from outside
            vertex(0, 0, FRONT, 0, 0, 0, 0, 1);
            vertex(0, SIZE, FRONT, 0, SIZE, 0, 0, 1);
            vertex(SIZE, SIZE, FRONT, SIZE, SIZE, 0, 0, 1);
            vertex(SIZE, 0, FRONT, SIZE, 0, 0, 0, 1);

            vertex(SIZE, 0, BACK, SIZE, 0, 0, 0, -1);
            vertex(SIZE, SIZE, BACK, SIZE, SIZE, 0, 0, -1);
            vertex(0, SIZE, BACK, 0, SIZE, 0, 0, -1);
            vertex(0, 0, BACK, 0, 0, 0, 0, -1);

            for (int y = 0; y < SIZE; y++)
                for (int x = 0; x < SIZE; x++)
                {
                    if (empty(x, y))
                        continue;
                    if (empty(x, y - 1))
                        rim(x, y, x, y, BACK, x, y, FRONT, x + 1, y, FRONT, x + 1, y, BACK, 0, 1);
                    if (empty(x, y + 1))
                        rim(x, y, x, y + 1, FRONT, x, y + 1, BACK, x + 1, y + 1, BACK, x + 1, y + 1, FRONT, 0, -1);
                    if (empty(x - 1, y))
                        rim(x, y, x, y, BACK, x, y + 1, BACK, x, y + 1, FRONT, x, y, FRONT, -1, 0);
                    if (empty(x + 1, y))
                        rim(x, y, x + 1, y, FRONT, x + 1, y + 1, FRONT, x + 1, y + 1, BACK, x + 1, y, BACK, 1, 0);
                }
        }

        private boolean empty(int x, int y)
        {
            return x < 0 || y < 0 || x >= SIZE || y >= SIZE || cell.pixels()[y][x] == 0;
        }

        /** One side of a pixel, in that pixel's colour. */
        private void rim(int x, int y, int x0, int y0, float z0, int x1, int y1, float z1, int x2, int y2, float z2, int x3, int y3, float z3, int nx, int ny)
        {
            vertex(x0, y0, z0, x + 0.5F, y + 0.5F, nx, ny, 0);
            vertex(x1, y1, z1, x + 0.5F, y + 0.5F, nx, ny, 0);
            vertex(x2, y2, z2, x + 0.5F, y + 0.5F, nx, ny, 0);
            vertex(x3, y3, z3, x + 0.5F, y + 0.5F, nx, ny, 0);
        }

        /** A corner given in the sketch's pixels, down from its top as they are listed. */
        private void vertex(int x, int y, float z, float u, float v, int nx, int ny, int nz)
        {
            buffer.addVertex(pose, x / (float) SIZE, 1 - y / (float) SIZE, z).setColor(-1).setUv(cell.u(u), cell.v(v)).setOverlay(overlay).setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output)
    {
        for (int x = 0; x < 2; x++)
            for (int y = 0; y < 2; y++)
                for (float z : new float[] { BACK, FRONT })
                    output.accept(new Vector3f(x, y, z));
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<Genome>
    {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public SpecialModelRenderer<Genome> bake(SpecialModelRenderer.BakingContext context)
        {
            return new ScionItemRender();
        }

        @Override
        public MapCodec<Unbaked> type()
        {
            return MAP_CODEC;
        }
    }
}
