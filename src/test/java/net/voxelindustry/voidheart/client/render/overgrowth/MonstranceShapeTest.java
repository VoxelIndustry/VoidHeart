package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.MonstrancePosture;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** What a Monstrance is built of: its eye and lids, how its petals lie, and what they are painted with. */
class MonstranceShapeTest
{
    private static final int LENGTH = 76;

    private static PetalSpine.Row[] rows(float angle, float unrolled, float drawn)
    {
        return PetalSpine.rows(angle, 18, 5, LENGTH, 0, unrolled, drawn, 0);
    }

    private static PetalSpine.Row tip(float angle, float unrolled, float drawn)
    {
        var rows = rows(angle, unrolled, drawn);
        return rows[rows.length - 1];
    }

    @Test
    void itsEyeAndLidsAreClosedSurfacesWithinTheirPatches()
    {
        for (int size = 0; size <= MonstrancePosture.LARGEST; size++)
        {
            int radius = MonstrancePosture.eye(size);
            for (var shape : List.of(HeartLumps.ball(radius), HeartLumps.lid(radius, true), HeartLumps.lid(radius, false), HeartLumps.cup(Math.round(MonstrancePosture.throat(size))),
                    HeartLumps.cup(Math.round(MonstrancePosture.throat(size)), radius)))
            {
                assertThat(shape).isNotEmpty().hasSizeLessThan(2500);
                for (int axis = 0; axis < 3; axis++)
                {
                    int along = axis;
                    int net = shape.stream().filter(face -> face.axis() == along).mapToInt(face -> (face.positive() ? 1 : -1) * (face.a1() - face.a0()) * (face.b1() - face.b0())).sum();
                    assertThat(net).as("as much faces one way as the other").isZero();
                }
            }
            assertThat(HeartLumps.ball(radius)).allMatch(face -> Math.max(Math.abs(face.a0()), Math.abs(face.a1())) <= 16 && Math.max(Math.abs(face.b0()), Math.abs(face.b1())) <= 16);
            assertThat(HeartLumps.cup(Math.round(MonstrancePosture.throat(size)))).allMatch(face -> Math.abs(face.a0()) <= 24 && Math.abs(face.b1()) <= 24);
            assertThat(HeartLumps.ball(radius)).as("a pupil as tall as an upright slit").anyMatch(face -> face.kind() == HeartLumps.Kind.PUPIL && face.axis() == 1);
        }
    }

    @Test
    void itsPetalsStandClockwiseFromTheTopAndHang()
    {
        // Up is -Z, and to the right as seen from before it is X
        assertThat(tip(0, 1, 0).z()).as("the first at the top").isLessThan(-40);
        assertThat(tip(Mth.HALF_PI, 1, 0).x()).as("the fourth to the right").isGreaterThan(40);
        assertThat(tip(Mth.HALF_PI, 1, 0).z()).as("hanging").isGreaterThan(6);
        assertThat(tip(Mth.PI, 1, 0).z()).as("the seventh at the foot").isGreaterThan(40);
        assertThat(tip(-Mth.HALF_PI, 1, 0).z()).as("the other side hanging as far").isCloseTo(tip(Mth.HALF_PI, 1, 0).z(), within(0.1F));
        assertThat(tip(0, 1, 0).y()).as("the top one nods over its heart").isGreaterThan(tip(Mth.PI, 1, 0).y() + 15);
        assertThat(tip(Mth.HALF_PI, 1, 1).y()).as("a blow draws them in").isGreaterThan(tip(Mth.HALF_PI, 1, 0).y() + 20);
    }

    @Test
    void oneUnrollingLiesCoiledAtItsFoot()
    {
        float before = 0;
        for (float unrolled = 0; unrolled <= 1; unrolled += 0.1F)
        {
            float far = 0;
            for (var row : rows(1, unrolled, 0))
                far = Math.max(far, Mth.sqrt(row.x() * row.x() + row.z() * row.z()));
            assertThat(far).as("at " + unrolled).isGreaterThanOrEqualTo(before - 2);
            before = far;
        }
        for (var row : rows(1, 0, 0))
            assertThat(Mth.sqrt(row.x() * row.x() + row.z() * row.z()) - 18).as("all of it near its foot").isBetween(-14F, 18F);
        for (var row : rows(1, 0.5F, 0.4F))
        {
            assertThat(row.faceX() * row.faceX() + row.faceY() * row.faceY() + row.faceZ() * row.faceZ()).isCloseTo(1, within(1.0E-4F));
            assertThat(row.faceX() * row.acrossX() + row.faceZ() * row.acrossZ()).as("across it is square to its face").isCloseTo(0, within(1.0E-4F));
        }
    }

    @Test
    void aHideIsTheLargestWholePieceOfASkin()
    {
        var skin = new int[32][64];
        for (int y = 3; y < 9; y++)
            for (int x = 1; x < 20; x++)
                skin[y][x] = 0xFF101010;
        for (int y = 14; y < 30; y++)
            for (int x = 18; x < 46; x++)
                skin[y][x] = ARGB.color(255, x, y, 0);
        var hide = PetalPaint.hide(skin);
        assertThat(hide).hasDimensions(16, 28);
        assertThat(hide[0][0]).isEqualTo(ARGB.color(255, 18, 14, 0));
        assertThat(PetalPaint.hide(new int[16][16])).as("a skin with nothing on it").hasDimensions(1, 1);
    }

    @Test
    void aPetalIsNarrowAndPointedAndRedAtItsFoot()
    {
        var green = new int[][] { { 0xFF40C040 } };
        var petal = PetalPaint.paint(green, PetalPaint.Cut.PETAL, 9, LENGTH, 5, 0);
        assertThat(petal).hasDimensions(LENGTH, 18);
        assertThat(java.util.Arrays.stream(petal[LENGTH - 1]).filter(color -> color != 0).count()).as("its point").isLessThanOrEqualTo(4);
        assertThat(java.util.Arrays.stream(petal[LENGTH / 3]).filter(color -> color != 0).count()).isGreaterThanOrEqualTo(16);
        int foot = petal[1][10], end = petal[LENGTH * 3 / 4][10];
        assertThat(ARGB.red(foot)).isGreaterThan(ARGB.green(foot));
        assertThat(ARGB.green(end)).isGreaterThan(ARGB.red(end));
        for (var row : petal)
            for (int color : row)
                assertThat(ARGB.alpha(color)).isIn(0, 255);
    }

    @Test
    void threePlantsShareAPetalAStretchEach()
    {
        var hide = PetalPaint.plants(List.of(new int[][] { { 0xFFFF0000, 0 } }, new int[][] { { 0xFF808080 } }, new int[][] { { 0xFF0000FF } }));
        assertThat(hide[2][4]).isEqualTo(0xFFFF0000);
        assertThat(hide[hide.length - 2][4]).isEqualTo(0xFF0000FF);
        int middle = hide[hide.length / 2][4];
        assertThat(ARGB.green(middle)).as("grey leaves are tinted as the world would").isGreaterThan(ARGB.blue(middle));
    }
}
