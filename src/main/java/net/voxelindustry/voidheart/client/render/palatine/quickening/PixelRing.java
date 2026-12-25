package net.voxelindustry.voidheart.client.render.palatine.quickening;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** A pale ring on the floor in square cells, telling where something of what grows at the Seat's foot is about to land: black would not show there. */
final class PixelRing
{
    static final int PALE = 0xE8DCFF;
    private static final float CELL = 0.1875F, OVER = 0.03F;

    private static final Map<Integer, float[]> CELLS = new HashMap<>();

    private PixelRing()
    {
    }

    /** The cells whose middles lie within half a cell of a radius, worked out once for each in quarters of a cell. */
    private static float[] cells(float radius)
    {
        return CELLS.computeIfAbsent(Math.round(radius / CELL * 4), key ->
        {
            float exact = key * CELL / 4;
            int most = Mth.ceil(exact / CELL) + 1;
            var found = new it.unimi.dsi.fastutil.floats.FloatArrayList();
            for (int x = -most; x <= most; x++)
            {
                for (int z = -most; z <= most; z++)
                {
                    double out = Math.hypot(x, z) * CELL;
                    if (out < exact && out >= exact - CELL)
                    {
                        found.add(x * CELL);
                        found.add(z * CELL);
                    }
                }
            }
            return found.toFloatArray();
        });
    }

    static void draw(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float radius, float strength)
    {
        if (strength <= 0 || radius <= 0)
            return;
        int color = ARGB.color(Mth.clamp(Math.round(strength * 255), 0, 255), PALE);
        float half = CELL / 2, at = y + OVER;
        var cells = cells(radius);
        for (int n = 0; n < cells.length; n += 2)
        {
            float cx = x + cells[n], cz = z + cells[n + 1];
            buffer.addVertex(pose, cx - half, at, cz - half).setColor(color);
            buffer.addVertex(pose, cx - half, at, cz + half).setColor(color);
            buffer.addVertex(pose, cx + half, at, cz + half).setColor(color);
            buffer.addVertex(pose, cx + half, at, cz - half).setColor(color);
        }
    }
}
