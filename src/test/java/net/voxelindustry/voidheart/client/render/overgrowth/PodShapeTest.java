package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.invasion.overgrowth.PodSize;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PodShapeTest
{
    private static final List<PodSize> SIZES = List.of(PodSize.of(0.4F, 0.7F), PodSize.of(0.9F, 1.4F), PodSize.of(1.4F, 1.6F), PodSize.of(0.6F, 1.95F), PodSize.of(0.6F, 2.9F));

    @Test
    void itsLidsShowHuskLipAndInside()
    {
        for (var size : SIZES)
        {
            // The near lid of the smallest is hardly more than its lip
            assertThat(PodShape.lid(size, false)).as("%s, near", size).extracting(Lumps.Face::kind).contains(PodShape.Kind.HUSK, PodShape.Kind.LIP);
            assertThat(PodShape.lid(size, true)).as("%s, far", size).extracting(Lumps.Face::kind).contains(PodShape.Kind.HUSK, PodShape.Kind.LIP, PodShape.Kind.INNER);
        }
    }

    @Test
    void noFaceRunsOffItsPatch()
    {
        for (var size : SIZES)
            for (boolean far : new boolean[] { false, true })
                for (var face : PodShape.lid(size, far))
                {
                    assertThat(Math.floorMod(face.a0(), PodShape.TILE) + face.a1() - face.a0()).isLessThanOrEqualTo(PodShape.TILE);
                    assertThat(Math.floorMod(face.b0(), PodShape.TILE) + face.b1() - face.b0()).isLessThanOrEqualTo(PodShape.TILE);
                }
    }

    /** Seen from ahead its near lid hides the lower part of its sleeper, and its far one all over the slit. */
    @Test
    void theLidsLeaveASlitBetweenThem()
    {
        for (var size : SIZES)
        {
            int near = top(PodShape.lid(size, false)), far = top(PodShape.lid(size, true));
            assertThat(near).as("%s", size).isBetween(size.high() / 4, size.high() - 1);
            assertThat(far).as("%s", size).isBetween(size.high() - 2, size.high() + 2);
        }
    }

    private static int top(List<Lumps.Face<PodShape.Kind>> lid)
    {
        return lid.stream().filter(face -> face.axis() == 1 && face.positive()).mapToInt(Lumps.Face::plane).max().orElseThrow();
    }

    @Test
    void aWingIsPaleAndRedAtItsRootAlone()
    {
        var wing = PetalPaint.paint(PetalPaint.pale(), PetalPaint.Cut.WING, 6, 16, 3, 0);
        int root = wing[1][6], tip = wing[12][8];
        assertThat(ARGB.red(root) - ARGB.green(root)).as("its root is red").isGreaterThan(30);
        assertThat(ARGB.red(tip) - ARGB.green(tip)).as("its tip is pale").isLessThan(25);
        assertThat(ARGB.green(tip)).isGreaterThan(140);
    }
}
