package net.voxelindustry.voidheart.client.render.altar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RiftShapeTest
{
    private static final long SEED = 918273645L;

    @Test
    void closedTearShowsNothing()
    {
        var shape = new RiftShape();
        shape.build(SEED, 0, 0, 1, 3);
        assertEquals(0, count(shape, RiftShape.CORE) + count(shape, RiftShape.EDGE) + count(shape, RiftShape.HALO));
    }

    @Test
    void seamIsEdgeWithNoVoid()
    {
        var shape = new RiftShape();
        shape.build(SEED, 0, 1, 0, 2);
        assertEquals(0, count(shape, RiftShape.CORE));
        assertEquals(RiftShape.ROWS, count(shape, RiftShape.EDGE), "a seam of edge down its whole length");
        assertTrue(count(shape, RiftShape.RIM) > 0);
    }

    @Test
    void voidIsAlwaysWalledByEdge()
    {
        var shape = new RiftShape();
        for (float time = 0; time < 200; time += 7)
        {
            shape.build(SEED, time, 1, 1, 3);
            for (int y = 1; y < shape.height - 1; y++)
            {
                for (int x = 1; x < shape.width - 1; x++)
                {
                    if (shape.cell(x, y) != RiftShape.CORE)
                        continue;
                    for (int dy = -1; dy <= 1; dy++)
                        for (int dx = -1; dx <= 1; dx++)
                        {
                            byte next = shape.cell(x + dx, y + dy);
                            assertTrue(next == RiftShape.CORE || next == RiftShape.EDGE, "void touches " + next + " at " + x + "," + y + " at " + time);
                        }
                }
            }
        }
    }

    @Test
    void fullTearIsTallAndNarrow()
    {
        var shape = new RiftShape();
        shape.build(SEED, 0, 1, 1, 0);
        int[] bounds = bounds(shape, RiftShape.CORE);
        int tall = bounds[3] - bounds[1] + 1;
        int wide = 0;
        for (int y = 0; y < shape.height; y++)
        {
            int row = 0;
            for (int x = 0; x < shape.width; x++)
                if (shape.cell(x, y) == RiftShape.CORE)
                    row++;
            wide = Math.max(wide, row);
        }
        assertTrue(tall >= RiftShape.ROWS - 2 && tall <= RiftShape.ROWS, "void " + tall + " tall");
        assertTrue(wide <= 2 * RiftShape.HALF_WIDTH + 2, "void " + wide + " wide");
        assertTrue(tall > wide * 2, "a tear, not a hole: " + tall + " by " + wide);
    }

    @Test
    void openingWidensWithoutLengthening()
    {
        var shape = new RiftShape();
        shape.build(SEED, 0, 1, 0.4F, 1);
        int half = count(shape, RiftShape.CORE);
        shape.build(SEED, 0, 1, 1, 1);
        int full = count(shape, RiftShape.CORE);
        assertTrue(full > half * 1.5, "opened " + half + " then " + full);
    }

    @Test
    void sameInputsSameTear()
    {
        var first = new RiftShape();
        var second = new RiftShape();
        first.build(SEED, 41.5F, 0.8F, 0.9F, 3);
        second.build(SEED, 41.5F, 0.8F, 0.9F, 3);
        for (int y = 0; y < first.height; y++)
            for (int x = 0; x < first.width; x++)
                assertEquals(first.cell(x, y), second.cell(x, y));
    }

    @Test
    void sidesCrawlByAPixelAtMost()
    {
        int moved = 0;
        for (float time = 0; time < 400; time += 1)
        {
            int crawl = RiftShape.crawl(SEED, 3, time);
            assertTrue(Math.abs(crawl) <= 1, "crawled " + crawl);
            if (crawl != 0)
                moved++;
        }
        assertTrue(moved > 20 && moved < 380, "a side out of true " + moved + " ticks of 400");
    }

    @Test
    void runsCoverEveryPixelOnce()
    {
        var shape = new RiftShape();
        shape.build(SEED, 12, 1, 1, 3);
        int[] covered = new int[1];
        shape.runs((kind, fromX, toX, y) -> covered[0] += toX - fromX);
        int lit = 0;
        for (byte kind = RiftShape.CORE; kind <= RiftShape.HALO; kind++)
            lit += count(shape, kind);
        assertEquals(lit, covered[0]);
    }

    private static int count(RiftShape shape, byte kind)
    {
        int count = 0;
        for (int y = 0; y < shape.height; y++)
            for (int x = 0; x < shape.width; x++)
                if (shape.cell(x, y) == kind)
                    count++;
        return count;
    }

    private static int[] bounds(RiftShape shape, byte kind)
    {
        int[] bounds = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int y = 0; y < shape.height; y++)
            for (int x = 0; x < shape.width; x++)
                if (shape.cell(x, y) == kind)
                {
                    bounds[0] = Math.min(bounds[0], x);
                    bounds[1] = Math.min(bounds[1], y);
                    bounds[2] = Math.max(bounds[2], x);
                    bounds[3] = Math.max(bounds[3], y);
                }
        return bounds;
    }
}
