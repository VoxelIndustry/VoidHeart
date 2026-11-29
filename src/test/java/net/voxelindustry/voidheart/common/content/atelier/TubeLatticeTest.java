package net.voxelindustry.voidheart.common.content.atelier;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TubeLatticeTest
{
    @Test
    void shutItHoldsEveryTubeEveryCollarAndTheBoss()
    {
        var door = TubeLattice.DOOR.pieces(0);
        assertThat(count(door, TubeLattice.Part.TUBE)).isEqualTo((9 * 2 + 9 * 2) * 3);
        assertThat(count(door, TubeLattice.Part.COLLAR)).isEqualTo((81 - 1) * 2);
        assertThat(count(door, TubeLattice.Part.BOSS)).isEqualTo(4);

        var gate = TubeLattice.GATE.pieces(0);
        assertThat(count(gate, TubeLattice.Part.TUBE)).isEqualTo((4 * 2 + 3 * 2) * 3);
        assertThat(count(gate, TubeLattice.Part.COLLAR)).isEqualTo(12 * 2);
        assertThat(count(gate, TubeLattice.Part.BOSS)).isZero();
    }

    @Test
    void openItHoldsNothing()
    {
        for (var lattice : List.of(TubeLattice.DOOR, TubeLattice.GATE))
            assertThat(lattice.pieces(lattice.duration())).isEmpty();
        assertThat(TubeLattice.DOOR.duration()).isBetween(160, 200);
        assertThat(TubeLattice.GATE.duration()).isLessThan(60);
    }

    /** Nothing ever leaves the doorway's frame, so the tubes go into the jambs, the lintel and the sill rather than through the walls. */
    @Test
    void everyPieceStaysInItsFrame()
    {
        for (var lattice : List.of(TubeLattice.DOOR, TubeLattice.GATE))
        {
            for (float ticks = 0; ticks < lattice.duration(); ticks += 0.5F)
            {
                for (var piece : lattice.pieces(ticks))
                {
                    assertThat(piece.x0()).isGreaterThanOrEqualTo(-0.5F);
                    assertThat(piece.x1()).isLessThanOrEqualTo(lattice.width + 0.5F);
                    assertThat(piece.y0()).isGreaterThanOrEqualTo(-0.5F);
                    assertThat(piece.y1()).isLessThanOrEqualTo(lattice.height + 0.5F);
                    assertThat(piece.z0()).isGreaterThanOrEqualTo(-0.5F);
                    assertThat(piece.z1()).isLessThanOrEqualTo(0.5F);
                    assertThat(piece.x0()).isLessThan(piece.x1());
                    assertThat(piece.y0()).isLessThan(piece.y1());
                }
            }
        }
    }

    /** Tubes only ever draw back as it opens, never out again. */
    @Test
    void tubesOnlyWithdraw()
    {
        for (var lattice : List.of(TubeLattice.DOOR, TubeLattice.GATE))
        {
            float previous = Float.MAX_VALUE;
            for (float ticks = 0; ticks <= lattice.duration(); ticks += 1)
            {
                float length = 0;
                for (var piece : lattice.pieces(ticks))
                {
                    if (piece.part() == TubeLattice.Part.TUBE)
                        length += Math.max(piece.x1() - piece.x0(), piece.y1() - piece.y0());
                }
                assertThat(length).as("at %f", ticks).isLessThanOrEqualTo(previous + 1e-4F);
                previous = length;
            }
        }
    }

    /** The rows by the middle go first and the outer ones after, the upright tubes after the rows, and the thick middle ones with the boss last. */
    @Test
    void itOpensFromTheMiddleOutward()
    {
        var door = TubeLattice.DOOR;
        float early = door.acrossStart() + 20;
        assertThat(reach(door.pieces(early), 3.5F, true)).isLessThan(reach(door.pieces(early), 0.5F, true));
        assertThat(reach(door.pieces(early), 1.5F, false)).isEqualTo(4.5F);
        float late = door.uprightStart() + 40;
        assertThat(reach(door.pieces(late), 0.5F, true)).isZero();
        assertThat(reach(door.pieces(late), 4.5F, true)).isEqualTo(4.5F);
        assertThat(count(door.pieces(late), TubeLattice.Part.BOSS)).isEqualTo(4);
        assertThat(door.splitStart()).isGreaterThan(door.uprightStart());
        assertThat(door.clunk()).isLessThan(door.acrossStart());
    }

    /** @return how far the left tube of a row, or the lower tube of a column, reaches from its frame */
    private static float reach(List<TubeLattice.Piece> pieces, float at, boolean row)
    {
        float reach = 0;
        for (var piece : pieces)
        {
            if (piece.part() != TubeLattice.Part.TUBE)
                continue;
            boolean horizontal = piece.x1() - piece.x0() > piece.y1() - piece.y0();
            if (horizontal != row)
                continue;
            float middle = row ? (piece.y0() + piece.y1()) / 2 : (piece.x0() + piece.x1()) / 2;
            float start = row ? piece.x0() : piece.y0();
            float end = row ? piece.x1() : piece.y1();
            if (Math.abs(middle - at) < 0.01F && start < 0.01F)
                reach = Math.max(reach, end);
            if (Math.abs(middle - at) < 0.01F && start >= 0.01F && start < 4.5F && reach > 0)
                reach = Math.max(reach, Math.min(end, 4.5F));
        }
        return reach;
    }

    private static long count(List<TubeLattice.Piece> pieces, TubeLattice.Part part)
    {
        return pieces.stream().filter(piece -> piece.part() == part).count();
    }
}
