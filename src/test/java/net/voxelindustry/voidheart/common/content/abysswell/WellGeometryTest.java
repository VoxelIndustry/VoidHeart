package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Box;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Skin;
import net.voxelindustry.voidheart.common.content.abysswell.WellLayout.Kind;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WellGeometryTest
{
    private static int[] corners(Box box)
    {
        return new int[] { box.x0(), box.y0(), box.z0(), box.x1(), box.y1(), box.z1() };
    }

    @Test
    void everyBlockHasSomethingOfItAndStaysInItself()
    {
        for (var part : WellLayout.parts())
        {
            var piece = WellGeometry.piece(part.kind(), part.spot());
            assertThat(piece).as(part.toString()).isNotEmpty();
            for (var box : piece)
            {
                for (int corner : corners(box))
                    assertThat(corner).isBetween(0, 16);
                assertThat(box.x0() < box.x1() && box.y0() < box.y1() && box.z0() < box.z1()).isTrue();
            }
        }
    }

    /** Two faces looking the same way in one plane and overlapping would flicker. */
    @Test
    void noTwoFacesLieOverOneAnother()
    {
        var boxes = WellGeometry.well();
        for (int first = 0; first < boxes.size(); first++)
        {
            for (int second = first + 1; second < boxes.size(); second++)
            {
                var a = corners(boxes.get(first));
                var b = corners(boxes.get(second));
                for (int axis = 0; axis < 3; axis++)
                {
                    int u = (axis + 1) % 3, v = (axis + 2) % 3;
                    boolean over = Math.max(a[u], b[u]) < Math.min(a[u + 3], b[u + 3]) && Math.max(a[v], b[v]) < Math.min(a[v + 3], b[v + 3]);
                    if (over)
                    {
                        for (var face : Direction.values())
                        {
                            if (face.getAxis().ordinal() != axis || !boxes.get(first).faces().contains(face) || !boxes.get(second).faces().contains(face))
                                continue;
                            int side = axis + (face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 3 : 0);
                            assertThat(a[side]).as(face + " of " + boxes.get(first) + " and " + boxes.get(second)).isNotEqualTo(b[side]);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theMirrorsOpeningIsClearInAnOpenWell()
    {
        for (int spot = 1; spot <= WellLayout.PANES; spot++)
        {
            for (var facing : Direction.Plane.HORIZONTAL)
            {
                var shape = WellGeometry.shape(Kind.PANE, spot, facing, true);
                if (spot == 5)
                    assertThat(shape.isEmpty()).isTrue();
                else
                    assertThat(shape.isEmpty()).isFalse();
                assertThat(WellGeometry.shape(Kind.PANE, spot, facing, false).isEmpty()).isFalse();
            }
        }
        // One steps up over the rim without jumping, and it hides nothing of the mirror
        for (var box : WellGeometry.well())
        {
            if (box.z1() <= 16 && box.skin() != Skin.GLASS)
            {
                assertThat(box.x1() <= WellGeometry.RIM || box.x0() >= WellGeometry.SIDE - WellGeometry.RIM || box.y1() <= WellGeometry.RIM
                           || box.y0() >= WellGeometry.SIDE - WellGeometry.RIM).isTrue();
            }
        }
        assertThat(WellGeometry.RIM / 16.0).isLessThan(0.6);
    }
}
