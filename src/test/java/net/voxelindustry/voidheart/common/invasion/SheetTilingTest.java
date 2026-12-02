package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class SheetTilingTest
{
    /**
     * The way a model lays its texture on each side by default, as the world axis its columns and its rows run along: the up face's columns run east and
     * its rows south, the down face's rows north, the sides' rows down, and so on round.
     */
    private static int[][] texturing(Direction side)
    {
        return switch (side)
        {
            case UP -> new int[][] { { 1, 0, 0 }, { 0, 0, 1 } };
            case DOWN -> new int[][] { { 1, 0, 0 }, { 0, 0, -1 } };
            case NORTH -> new int[][] { { -1, 0, 0 }, { 0, -1, 0 } };
            case SOUTH -> new int[][] { { 1, 0, 0 }, { 0, -1, 0 } };
            case WEST -> new int[][] { { 0, 0, 1 }, { 0, -1, 0 } };
            case EAST -> new int[][] { { 0, 0, -1 }, { 0, -1, 0 } };
        };
    }

    @Test
    void stepsAlongAFaceStepAlongTheSheet()
    {
        for (var attached : Direction.values())
        {
            // A vein against a block is seen from its own side, the side facing away from that block
            var axes = texturing(attached.getOpposite());
            for (int x = -5; x <= 5; x++)
                for (int y = -5; y <= 5; y++)
                    for (int z = -5; z <= 5; z++)
                    {
                        var here = SheetTiling.slice(attached, SheetTiling.piece(x, y, z));
                        var across = SheetTiling.slice(attached, SheetTiling.piece(x + axes[0][0], y + axes[0][1], z + axes[0][2]));
                        var down = SheetTiling.slice(attached, SheetTiling.piece(x + axes[1][0], y + axes[1][1], z + axes[1][2]));
                        assertThat(across).as("%s at %d %d %d, one column on", attached, x, y, z)
                                .containsExactly((here[0] + 1) % SheetTiling.PERIOD, here[1]);
                        assertThat(down).as("%s at %d %d %d, one row on", attached, x, y, z)
                                .containsExactly(here[0], (here[1] + 1) % SheetTiling.PERIOD);
                    }
        }
    }

    @Test
    void everyPartOfTheSheetIsShownByAsManyPieces()
    {
        for (var attached : Direction.values())
        {
            var all = new HashSet<Integer>();
            for (int column = 0; column < SheetTiling.PERIOD; column++)
                for (int row = 0; row < SheetTiling.PERIOD; row++)
                {
                    var pieces = SheetTiling.piecesShowing(attached, column, row);
                    assertThat(pieces).hasSize(SheetTiling.PIECES / (SheetTiling.PERIOD * SheetTiling.PERIOD));
                    all.addAll(pieces);
                }
            assertThat(all).hasSize(SheetTiling.PIECES);
        }
    }

    @Test
    void piecesRepeatEveryPeriod()
    {
        assertThat(SheetTiling.piece(-1, -1, -1)).isEqualTo(SheetTiling.piece(3, 3, 3));
        assertThat(SheetTiling.piece(4, 8, -4)).isEqualTo(SheetTiling.piece(0, 0, 0));
        assertThat(SheetTiling.piece(3, 3, 3)).isEqualTo(SheetTiling.PIECES - 1);
    }
}
