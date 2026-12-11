package net.voxelindustry.voidheart.client.screen;

import net.minecraft.util.ARGB;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class ResearchVoidTest
{
    @Test
    void bakedDepthsMatchEveryLightSummedAtEveryPixel()
    {
        var plan = ResearchMapPlan.plan(ResearchTrees.shipped(), ResearchTrees.frame());
        var lights = new ArrayList<ResearchVoid.Light>();
        lights.add(new ResearchVoid.Light(0, 0, 65, 0.95, ResearchVoid.LIT_RGB));
        int index = 0;
        for (var spot : plan.nodes().values())
        {
            if (index++ % 2 == 0)
                lights.add(new ResearchVoid.Light(spot.x(), spot.y(), index % 3 == 0 ? 30 : 45, index % 3 == 0 ? 0.34 : 0.62, 0x203040 * (index % 4 + 1)));
        }
        var bounds = plan.bounds();
        int minX = bounds.minX() - 60;
        int minY = bounds.minY() - 40;
        int width = bounds.width() + 120;
        int height = bounds.height() + 80;

        var baked = ResearchVoid.depths(minX, minY, width, height, lights, 7);
        int differing = 0;
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                if (!alike(baked[y * width + x], ResearchVoid.voidAt(minX + x, minY + y, ResearchVoid.INNER_SHADOW, 0, lights, 7)))
                    differing++;
            }
        }
        // Only a pixel here and there on a step of the light may land the other side of it
        assertThat(differing).isLessThan(width * height / 200);
    }

    /** Summing in another order may round a channel the other way, which no eye can tell. */
    private static boolean alike(int a, int b)
    {
        return Math.abs(ARGB.red(a) - ARGB.red(b)) <= 1 && Math.abs(ARGB.green(a) - ARGB.green(b)) <= 1 && Math.abs(ARGB.blue(a) - ARGB.blue(b)) <= 1;
    }
}
