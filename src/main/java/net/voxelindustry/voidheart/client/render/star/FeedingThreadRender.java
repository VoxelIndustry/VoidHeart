package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.star.FeedingThread.Bead;
import net.voxelindustry.voidheart.client.render.star.FeedingThread.Girth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Draws the threads of essence running to a star under the glass, through {@code star_thread.vsh}, which lays them on the glass where they are seen. That
 * leaves them no depth of their own, so what the star hides is left out here, and each cube lies a hair over the ones farther than it.
 */
final class FeedingThreadRender
{
    /** How far over the glass the farthest cube lies, clear of the star's own sheet, and each nearer one over it, in blocks. */
    private static final float OVER  = 1 / 32F;
    private static final float APART = 4.0E-5F;

    /** How bright the deeper strand is beside the plain one, and how far a clot goes toward white. */
    private static final float DEEPER     = 0.62F;
    private static final float CLOT_PALER = 0.35F;
    /** How bright a cube's sides are beside its top. */
    private static final float SIDE_X = 0.86F;
    private static final float SIDE_Z = 0.93F;

    /** A cube with its colour. */
    private record Placed(Bead bead, int color, float away)
    {
    }

    /** One thread as it is drawn this frame. */
    record Drawn(int corner, int color, FeedingThread thread, Girth girth)
    {
    }

    private FeedingThreadRender()
    {
    }

    /**
     * @param radius the star's, in blocks
     * @param middle how high its middle hangs from the glass
     * @param eyeX   where the eye is from the middle of the glass
     * @param staged whether it is drawn in a picture of a screen, laid on the glass here since the shader has no eye there to lay it by
     */
    static void submit(PoseStack poseStack, SubmitNodeCollector collector, List<Drawn> threads, float radius, float middle, double time, float eyeX, float eyeY, float eyeZ, boolean staged)
    {
        // From under the glass there is nothing to see through it
        if (threads.isEmpty() || eyeY <= OVER * 2)
            return;
        var placed = new ArrayList<Placed>();
        for (var drawn : threads)
        {
            int deep = ARGB.scaleRGB(ARGB.opaque(drawn.color()), DEEPER), clot = ARGB.srgbLerp(CLOT_PALER, drawn.color(), -1);
            for (var bead : drawn.thread().beads(drawn.corner(), radius, middle, time, drawn.girth()))
            {
                float x = middleOf(bead.x(), bead.side()) - eyeX, y = middleOf(bead.y(), bead.side()) - eyeY, z = middleOf(bead.z(), bead.side()) - eyeZ;
                float away = x * x + y * y + z * z;
                if (hides(-eyeX, middle - eyeY, -eyeZ, radius, x, y, z, away))
                    continue;
                int color = switch (bead.shade())
                {
                    case PLAIN -> drawn.color();
                    case DEEP -> deep;
                    case CLOT -> clot;
                };
                placed.add(new Placed(bead, color, away));
            }
        }
        placed.sort(Comparator.comparingDouble(Placed::away).reversed());
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.STAR_THREAD, (pose, buffer) ->
        {
            var glass = new Glass(buffer, pose, eyeX, eyeY, eyeZ, staged);
            float over = OVER;
            for (var cube : placed)
            {
                glass.cube(cube.bead(), cube.color(), over);
                over += APART;
            }
        });
    }

    private static float middleOf(int low, int side)
    {
        return (low + side / 2F) / FeedingThread.PIXELS;
    }

    /** Whether a ball stands before a place, both from the eye. */
    private static boolean hides(float ballX, float ballY, float ballZ, float radius, float x, float y, float z, float away)
    {
        float along = (ballX * x + ballY * y + ballZ * z) / away;
        if (along <= 0 || along >= 1)
            return false;
        float dx = ballX - x * along, dy = ballY - y * along, dz = ballZ - z * along;
        return dx * dx + dy * dy + dz * dz < radius * radius;
    }

    /** The glass the cubes are laid on, and the eye they are seen from through it. */
    private record Glass(VertexConsumer buffer, PoseStack.Pose pose, float eyeX, float eyeY, float eyeZ, boolean staged)
    {
        /** Its top and the two sides looking at the eye, which is always over it. */
        void cube(Bead bead, int color, float over)
        {
            float size = bead.side() / (float) FeedingThread.PIXELS;
            float x = bead.x() / (float) FeedingThread.PIXELS, y = bead.y() / (float) FeedingThread.PIXELS, z = bead.z() / (float) FeedingThread.PIXELS;
            int grain = bead.x() * 7 + bead.z() * 13 + bead.y() * 29;
            for (int corner = 0; corner < 4; corner++)
            {
                int across = corner == 1 || corner == 2 ? 1 : 0, along = corner >= 2 ? 1 : 0;
                vertex(x + across * size, y + size, z + along * size, over, across * bead.side(), along * bead.side(), grain, color);
            }
            if (eyeX < x || eyeX > x + size)
            {
                float side = eyeX < x ? x : x + size;
                for (int corner = 0; corner < 4; corner++)
                {
                    int across = corner == 1 || corner == 2 ? 1 : 0, along = corner >= 2 ? 1 : 0;
                    vertex(side, y + along * size, z + across * size, over, across * bead.side(), along * bead.side(), grain + 3, ARGB.scaleRGB(color, SIDE_X));
                }
            }
            if (eyeZ < z || eyeZ > z + size)
            {
                float side = eyeZ < z ? z : z + size;
                for (int corner = 0; corner < 4; corner++)
                {
                    int across = corner == 1 || corner == 2 ? 1 : 0, along = corner >= 2 ? 1 : 0;
                    vertex(x + across * size, y + along * size, side, over, across * bead.side(), along * bead.side(), grain + 5, ARGB.scaleRGB(color, SIDE_Z));
                }
            }
        }

        private void vertex(float x, float y, float z, float over, int u, int v, int grain, int color)
        {
            float under = over - y;
            if (staged)
            {
                float share = -y / (eyeY - y);
                x += (eyeX - x) * share;
                z += (eyeZ - z) * share;
                y = over;
                under = 0;
            }
            buffer.addVertex(pose, x, y, z).setColor(ARGB.opaque(color)).setUv(under, 0).setUv1(u, v).setUv2(grain & 1023, grain >> 4 & 1023).setNormal(0, 1, 0);
        }
    }
}
