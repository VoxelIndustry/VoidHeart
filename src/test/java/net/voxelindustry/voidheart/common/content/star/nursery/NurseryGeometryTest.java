package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry.Box;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NurseryGeometryTest
{
    private static int[] corners(Box box)
    {
        return new int[] { box.x0(), box.y0(), box.z0(), box.x1(), box.y1(), box.z1() };
    }

    private static void checkPiece(String name, List<Box> piece)
    {
        assertThat(piece).as(name).isNotEmpty();
        for (var box : piece)
        {
            for (int corner : corners(box))
                assertThat(corner).as(name).isBetween(0, 16);
            assertThat(box.x0() < box.x1() && box.y0() < box.y1() && box.z0() < box.z1()).as(name).isTrue();
        }
    }

    @Test
    void everyBlockHasSomethingOfItAndStaysInItself()
    {
        for (var part : NurseryLayout.quarter())
            checkPiece(part.toString(), NurseryGeometry.piece(part.kind(), part.spot()));
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            checkPiece("mouth " + spot, NurseryGeometry.mouthPiece(spot));
        checkPiece("lance", NurseryGeometry.lance());
    }

    private static long volume(List<Box> boxes)
    {
        return boxes.stream().mapToLong(box -> (long) (box.x1() - box.x0()) * (box.y1() - box.y0()) * (box.z1() - box.z0())).sum();
    }

    /** A box reaching into a block that isn't placed would be cut off in the air. */
    @Test
    void nothingIsDrawnOutsideItsBlocks()
    {
        long drawn = NurseryLayout.quarter().stream().mapToLong(part -> volume(NurseryGeometry.piece(part.kind(), part.spot()))).sum();
        assertThat(drawn).isEqualTo(volume(NurseryGeometry.quarter()));
        long mouth = 0;
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            mouth += volume(NurseryGeometry.mouthPiece(spot));
        assertThat(mouth).isEqualTo(volume(NurseryGeometry.mouth()));
    }

    /** Two faces looking the same way in one plane and overlapping would flicker. */
    @Test
    void noTwoFacesLieOverOneAnother()
    {
        for (var boxes : List.of(NurseryGeometry.quarter(), NurseryGeometry.mouth(), NurseryGeometry.lance()))
        {
            for (int first = 0; first < boxes.size(); first++)
            {
                for (int second = first + 1; second < boxes.size(); second++)
                    checkApart(boxes.get(first), boxes.get(second));
            }
        }
    }

    private static void checkApart(Box one, Box other)
    {
        var a = corners(one);
        var b = corners(other);
        for (var face : Direction.values())
        {
            int axis = face.getAxis().ordinal(), u = (axis + 1) % 3, v = (axis + 2) % 3;
            boolean over = Math.max(a[u], b[u]) < Math.min(a[u + 3], b[u + 3]) && Math.max(a[v], b[v]) < Math.min(a[v + 3], b[v + 3]);
            if (!over || !one.faces().contains(face) || !other.faces().contains(face))
                continue;
            int side = axis + (face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 3 : 0);
            assertThat(a[side]).as(face + " of " + one + " and " + other).isNotEqualTo(b[side]);
        }
    }

    /** The steps in its corners leave a round mouth, the same whichever way it is looked at. */
    @Test
    void theMouthIsRound()
    {
        int middle = NurseryGeometry.SIDE / 2;
        var filled = new boolean[NurseryGeometry.SIDE][NurseryGeometry.SIDE];
        for (var box : NurseryGeometry.mouth())
        {
            if (box.y0() < NurseryGeometry.SURFACE)
                continue;
            for (int x = box.x0(); x < box.x1(); x++)
            {
                for (int z = box.z0(); z < box.z1(); z++)
                    filled[x][z] = true;
            }
        }
        for (int x = 16; x < NurseryGeometry.SIDE - 16; x++)
        {
            for (int z = 16; z < NurseryGeometry.SIDE - 16; z++)
            {
                assertThat(filled[x][z]).isEqualTo(filled[z][x]).isEqualTo(filled[NurseryGeometry.SIDE - 1 - x][z]);
                double from = Math.hypot(x + 0.5 - middle, z + 0.5 - middle);
                if (from < 36)
                    assertThat(filled[x][z]).as(x + " " + z).isFalse();
                if (from > 44)
                    assertThat(filled[x][z]).as(x + " " + z).isTrue();
            }
        }
    }
}
