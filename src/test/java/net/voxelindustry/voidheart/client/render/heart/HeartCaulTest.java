package net.voxelindustry.voidheart.client.render.heart;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.client.render.heart.HeartShape.SIZE;
import static org.assertj.core.api.Assertions.assertThat;

class HeartCaulTest
{
    /**
     * For every owner, on either side and swelled or not, the skin covers the heart, its ribs, the twin and the bridge, stands a pixel clear of all of them
     * so it never shares a plane with them, draws nothing on the floor, and stays small enough to draw each frame.
     */
    @Test
    void theSkinCoversEverythingAPixelOutAndNothingOnTheFloor()
    {
        var rest = HeartShape.voxels(false);
        var swelled = HeartShape.voxels(true);
        for (int seed = 0; seed < 40; seed++)
        {
            int owner = seed * 0x9E3779B9;
            var veins = HeartVeins.grow(rest, owner);
            var cage = HeartCage.grow(swelled, veins, owner);
            var bone = HeartCage.shown(cage, Integer.MAX_VALUE);
            for (int side = -1; side <= 1; side += 2)
            {
                var bridge = HeartTwin.bridge(rest, swelled, veins, cage, side);
                int offset = HeartTwin.offset(side);
                for (boolean beat : new boolean[] { false, true })
                {
                    var heart = beat ? swelled : rest;
                    var twin = HeartTwin.voxels(1, beat, side);
                    var caul = HeartCaul.build(heart, bone, twin, offset, bridge, owner);
                    String as = "seed " + owner + " side " + side + " beat " + beat;

                    for (int x = 0; x < SIZE; x++)
                    {
                        for (int y = 0; y < SIZE; y++)
                        {
                            for (int z = 0; z < SIZE; z++)
                            {
                                if (heart[x][y][z] || bone[x][y][z])
                                    assertThat(clear(caul, x, y, z)).as(as + " heart or bone at %d %d %d", x, y, z).isTrue();
                                if (twin[x][y][z])
                                    assertThat(clear(caul, x + offset, y, z)).as(as + " twin at %d %d %d", x, y, z).isTrue();
                            }
                        }
                    }
                    for (var pixel : bridge)
                        assertThat(clear(caul, pixel[0], pixel[1], pixel[2])).as(as + " bridge").isTrue();

                    for (var pixel : caul.pixels())
                    {
                        var face = pixel.face();
                        assertThat(face.axis() == 1 && !face.positive() && face.plane() == 0).as(as + " on the floor").isFalse();
                    }
                    assertThat(caul.pixels()).as(as).hasSizeLessThan(4000);
                    assertThat(caul.merged().size()).as(as).isLessThan(caul.pixels().size() / 2);
                    assertThat(caul.stars()).as(as).hasSizeGreaterThanOrEqualTo(4);
                }
            }
        }
    }

    /** The skin closes over the gap between the two hearts rather than wrapping each alone. */
    @Test
    void theSkinStretchesAcrossTheGapBetweenTheHearts()
    {
        var rest = HeartShape.voxels(false);
        var swelled = HeartShape.voxels(true);
        var veins = HeartVeins.grow(rest, 7);
        var cage = HeartCage.grow(swelled, veins, 7);
        var bridge = HeartTwin.bridge(rest, swelled, veins, cage, 1);
        var caul = HeartCaul.build(rest, HeartCage.shown(cage, Integer.MAX_VALUE), HeartTwin.voxels(1, false, 1), HeartTwin.offset(1), bridge, 7);

        // Along the floor between the first heart's middle and the twin's, every pixel just above the floor lies under the skin
        int z = SIZE / 2;
        for (int x = SIZE / 2; x < HeartTwin.offset(1) + SIZE / 2; x++)
            assertThat(caul.covers(x, 1, z)).as("x %d", x).isTrue();
    }

    /** Covered, and with every pixel beside it covered too, so no face of the skin lies against it. */
    private static boolean clear(HeartCaul.Caul caul, int x, int y, int z)
    {
        if (!caul.covers(x, y, z))
            return false;
        for (int[] side : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } })
        {
            int ny = y + side[1];
            if (ny >= 0 && !caul.covers(x + side[0], ny, z + side[2]))
                return false;
        }
        return true;
    }
}
