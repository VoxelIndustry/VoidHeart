package net.voxelindustry.voidheart.client.screen;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.client.screen.RuneCarving.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneCarvingTest
{
    private static byte[] single(int x, int y)
    {
        var source = new byte[SOURCE * SOURCE];
        source[y * SOURCE + x] = BODY;
        return source;
    }

    private static byte at(byte[] cut, int x, int y)
    {
        return cut[y * SIZE + x];
    }

    @Test
    void aStrokeIsCutTwoPixelsWideLitFromTheTopLeft()
    {
        var cut = carve(single(3, 3), 0);
        assertThat(at(cut, 6, 6)).isEqualTo(LIGHT);
        assertThat(at(cut, 7, 6)).isEqualTo(LIGHT);
        assertThat(at(cut, 6, 7)).isEqualTo(LIGHT);
        assertThat(at(cut, 7, 7)).isEqualTo(SHADE);
    }

    @Test
    void aGrooveRingsTheStrokeAndNothingElse()
    {
        var cut = carve(single(3, 3), 0);
        assertThat(at(cut, 5, 6)).isEqualTo(GROOVE);
        assertThat(at(cut, 8, 7)).isEqualTo(GROOVE);
        assertThat(at(cut, 6, 8)).isEqualTo(GROOVE);
        assertThat(at(cut, 5, 5)).isEqualTo(EMPTY);
        assertThat(at(cut, 0, 0)).isEqualTo(EMPTY);
    }

    @Test
    void turningMovesTheStrokeButKeepsTheLightTopLeft()
    {
        // A quarter turn clockwise takes source (1, 0) to (7, 1)
        var cut = carve(single(1, 0), 1);
        assertThat(at(cut, 14, 2)).isEqualTo(LIGHT);
        assertThat(at(cut, 15, 3)).isEqualTo(SHADE);
        assertThat(at(cut, 2, 0)).isEqualTo(EMPTY);
    }

    @Test
    void lesserStrokesStayFaint()
    {
        var source = new byte[SOURCE * SOURCE];
        source[2 * SOURCE + 2] = LESSER;
        assertThat(at(carve(source, 0), 4, 4)).isEqualTo(LESSER);
    }
}
