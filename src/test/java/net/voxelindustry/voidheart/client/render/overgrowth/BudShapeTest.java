package net.voxelindustry.voidheart.client.render.overgrowth;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The bud's head: a closed surface of whole lumps, within its sheet, whose sepals part only when told to. */
class BudShapeTest
{
    /** Its patch on the sheet is 48 by 48, laid from its middle across and from its stem along. */
    private static final int PATCH = 48;

    private static long count(List<Lumps.Face<BudShape.Kind>> faces, BudShape.Kind kind)
    {
        return faces.stream().filter(face -> face.kind() == kind).count();
    }

    private static int area(List<Lumps.Face<BudShape.Kind>> faces, int axis, boolean positive)
    {
        return faces.stream().filter(face -> face.axis() == axis && face.positive() == positive).mapToInt(face -> (face.a1() - face.a0()) * (face.b1() - face.b0())).sum();
    }

    @Test
    void everyShapeIsClosedAndFitsItsSheet()
    {
        for (float radius = 3.5F; radius <= 17.5F; radius += 0.5F)
            for (int roll : new int[] { -1, 0, 5, 11 })
                for (int parted : new int[] { 0, 3, BudShape.PARTS })
                {
                    var faces = BudShape.faces(radius, roll, parted);
                    assertThat(faces).isNotEmpty().hasSizeLessThan(2500);
                    for (int axis = 0; axis < 3; axis++)
                        assertThat(area(faces, axis, true)).as("as much faces one way as the other").isEqualTo(area(faces, axis, false));
                    for (var face : faces)
                    {
                        assertThat(face.a1() - face.a0()).isPositive();
                        assertThat(face.b1() - face.b0()).isPositive();
                        // Along its length first for X, last for Z
                        int low = face.axis() == 0 ? face.a0() : face.axis() == 2 ? face.b0() : face.plane(), high = face.axis() == 0 ? face.a1() : face.axis() == 2 ? face.b1() : face.plane();
                        assertThat(low).isNotNegative();
                        assertThat(high).isLessThanOrEqualTo(PATCH);
                        int side = face.axis() == 0 ? Math.max(-face.b0(), face.b1()) : Math.max(-face.a0(), face.a1());
                        assertThat(side).isLessThanOrEqualTo(PATCH / 2);
                    }
                }
    }

    @Test
    void itsThreeSepalsShowAndItsSplitOnlyOncePartedAndWiderEachStep()
    {
        var shut = BudShape.faces(16, -1, 0);
        for (var kind : BudShape.Kind.values())
            assertThat(count(shut, kind) > 0).as(kind.name()).isEqualTo(kind != BudShape.Kind.SPLIT && kind != BudShape.Kind.INNER);
        int before = 0;
        for (int parted = 1; parted <= BudShape.PARTS; parted++)
        {
            int open = BudShape.faces(16, -1, parted).stream().filter(face -> face.kind() == BudShape.Kind.SPLIT)
                    .mapToInt(face -> (face.a1() - face.a0()) * (face.b1() - face.b0())).sum();
            assertThat(open).as("parted " + parted).isGreaterThanOrEqualTo(before).isPositive();
            before = open;
        }
        assertThat(BudShape.faces(16, 5, 0)).as("what rolls under it lifts it").isNotEqualTo(shut);
    }

    @Test
    void tornSepalsMakeUpTheShutBud()
    {
        var shut = BudShape.faces(16, -1, BudShape.PARTS);
        int outside = 0;
        for (int sepal = 0; sepal < 3; sepal++)
            for (int band = 0; band < BudShape.BANDS; band++)
            {
                var piece = BudShape.torn(sepal, band);
                // The one of its throat stops short of the tip
                assertThat(piece.isEmpty()).as("sepal " + sepal + " stretch " + band).isEqualTo(sepal == 2 && band == BudShape.BANDS - 1);
                for (var face : piece)
                {
                    int low = face.axis() == 0 ? face.a0() : face.axis() == 2 ? face.b0() : face.plane();
                    assertThat(low).isBetween(BudShape.CUTS[band], BudShape.CUTS[band + 1]);
                }
                outside += piece.stream().filter(face -> face.axis() != 1 && face.kind().ordinal() < 3).mapToInt(face -> (face.a1() - face.a0()) * (face.b1() - face.b0())).sum();
            }
        int skin = shut.stream().filter(face -> face.axis() != 1 && face.kind().ordinal() < 3).mapToInt(face -> (face.a1() - face.a0()) * (face.b1() - face.b0())).sum();
        assertThat(outside).as("all of its skin is on one of them").isGreaterThanOrEqualTo(skin);
    }
}
