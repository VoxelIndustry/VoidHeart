package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The order a Monstrance's colour goes in, what a petal losing its own is painted, and the graft that has it go. */
class DullingTest
{
    private static final float FAR = 3.5F;

    @Test
    void itIsWholeBeforeAndAllGoneAfter()
    {
        for (int odd = 0; odd < 60; odd++)
        {
            assertThat(Dulling.stem(0, 0, FAR, odd) + Dulling.petal(0, odd)).isZero();
            assertThat(Dulling.stem(1, FAR, FAR, odd) * Dulling.petal(1, odd)).isEqualTo(1);
            assertThat(Dulling.thread(0, 0.5F, odd) || Dulling.sepal(0, odd)).isFalse();
            assertThat(Dulling.thread(1, 0, odd) && Dulling.sepal(1, odd)).isTrue();
        }
        for (int leaf = 0; leaf < 6; leaf++)
            assertThat(Dulling.leaf(0, leaf)).isFalse().isNotEqualTo(Dulling.leaf(1, leaf));
        assertThat(Dulling.eye(0)).isZero();
        assertThat(Dulling.eye(1)).isEqualTo(Dulling.STAGES);
    }

    @Test
    void itClimbsFromTheCutToTheLowestPetalThenTheTopOneThenItsEye()
    {
        float reached = first(dull -> Dulling.stem(dull, FAR, FAR, 3) >= 1), near = first(dull -> Dulling.stem(dull, 0, FAR, 3) >= 1);
        float lowest = first(dull -> Dulling.petal(dull, Mth.PI) > 0), side = first(dull -> Dulling.petal(dull, Mth.HALF_PI) > 0), top = first(dull -> Dulling.petal(dull, 0) > 0);
        float gone = first(dull -> Dulling.petal(dull, 0) >= 1), eye = first(dull -> Dulling.eye(dull) > 0);
        assertThat(near).isLessThan(reached);
        assertThat(lowest).as("a petal goes as the stem has").isCloseTo(reached, within(0.05F)).isLessThan(side);
        assertThat(side).isLessThan(top);
        assertThat(eye).as("its eye goes last").isGreaterThanOrEqualTo(gone);
    }

    private static float first(java.util.function.Predicate<Float> does)
    {
        for (float dull = 0; dull <= 1; dull += 0.005F)
            if (does.test(dull))
                return dull;
        return 2;
    }

    @Test
    void aPetalGreysFromItsFootToItsTip()
    {
        var hide = new int[][] { { 0xFFE07020 } };
        int before = 0;
        for (int step = 0; step <= PetalPaint.DULLED; step++)
        {
            var petal = PetalPaint.paint(hide, PetalPaint.Cut.PETAL, 8, 64, 3, step);
            int greyed = 0;
            for (int y = 0; y < 64; y++)
                greyed += grey(petal[y][8]) ? 1 : 0;
            assertThat(greyed).as("at step " + step).isGreaterThanOrEqualTo(before);
            if (step == PetalPaint.DULLED / 2)
            {
                assertThat(grey(petal[4][8])).as("its foot").isTrue();
                assertThat(grey(petal[58][8])).as("its tip").isFalse();
            }
            before = greyed;
        }
        assertThat(before).as("all of it at the last").isGreaterThan(58);
        assertThat(Arrays.stream(PetalPaint.paint(hide, PetalPaint.Cut.PETAL, 8, 64, 3, PetalPaint.DULLED)).flatMapToInt(Arrays::stream).filter(color -> color != 0).count())
                .as("its outline stays").isEqualTo(Arrays.stream(PetalPaint.paint(hide, PetalPaint.Cut.PETAL, 8, 64, 3, 0)).flatMapToInt(Arrays::stream).filter(color -> color != 0).count());
    }

    private static boolean grey(int color)
    {
        return ARGB.red(color) - ARGB.blue(color) < 12;
    }

    @Test
    void theGraftIsBoundRoundItsStemAndGrows()
    {
        for (float half : new float[] { 3.5F, 4.5F, 6.5F })
        {
            int faces = 0;
            for (int grown = 0; grown <= GraftShape.GROWN; grown++)
            {
                var shape = GraftShape.of(half, grown, 0);
                assertThat(shape).hasSizeLessThan(1200).anyMatch(face -> face.kind() == GraftShape.Kind.BUD).anyMatch(face -> face.kind() == GraftShape.Kind.LEAF)
                        .anyMatch(face -> face.kind() == GraftShape.Kind.CUT);
                assertThat(shape.stream().filter(face -> face.axis() == 1).mapToInt(Lumps.Face::plane).max().orElse(0)).as("taller").isGreaterThan(faces);
                faces = shape.stream().filter(face -> face.axis() == 1).mapToInt(Lumps.Face::plane).max().orElse(0);
            }
            assertThat(linen(half, 2)).isLessThan(linen(half, 1));
            assertThat(linen(half, 1)).isLessThan(linen(half, 0));
        }
    }

    private static long linen(float half, int torn)
    {
        return GraftShape.of(half, 0, torn).stream().filter(face -> face.kind() == GraftShape.Kind.LINEN).mapToInt(face -> (face.a1() - face.a0()) * (face.b1() - face.b0())).sum();
    }
}
