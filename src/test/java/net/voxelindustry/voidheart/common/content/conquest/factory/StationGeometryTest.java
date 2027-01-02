package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StationGeometryTest
{
    private static final List<Station> BUILT = List.of(Station.values());

    @Test
    void everyPartHasABlockOfItsOwnWhicheverWayAStationFaces()
    {
        for (var station : BUILT)
            for (var front : Direction.Plane.HORIZONTAL)
            {
                var taken = new HashSet<BlockPos>();
                for (int part = 0; part < StationGeometry.parts(station); part++)
                    assertThat(taken.add(StationGeometry.offset(part, front))).isTrue();
                assertThat(StationGeometry.offset(StationGeometry.FOOT, front)).isEqualTo(BlockPos.ZERO);
                int east = StationGeometry.RAIL_ROW * 9 + 3 + 2;
                assertThat(StationGeometry.onRail(east)).isTrue();
                assertThat(StationGeometry.offset(east, front)).isEqualTo(BlockPos.ZERO.above(StationGeometry.RAIL_ROW).relative(StationGeometry.along(front)));
            }
    }

    @Test
    void itsBoxesStayInItsBlocks()
    {
        for (var station : BUILT)
        {
            for (var piece : StationGeometry.whole(station))
            {
                var box = piece.box();
                assertThat(box.x0()).isNotNegative();
                assertThat(box.y0()).isNotNegative();
                assertThat(box.z0()).isNotNegative();
                assertThat(box.x1()).isLessThanOrEqualTo(48);
                assertThat(box.y1()).isLessThanOrEqualTo(StationGeometry.high(station) * 16);
                assertThat(box.z1()).isLessThanOrEqualTo(48);
            }
        }
    }

    /** Room for a body in the middle of the arms, under the rail and over the deck. */
    @Test
    void nothingStandsWhereABodyHangs()
    {
        for (var piece : StationGeometry.whole(Station.ARMS))
        {
            var box = piece.box();
            boolean inside = box.x1() > 14 && box.x0() < 34 && box.z1() > 14 && box.z0() < 34 && box.y1() > 10 && box.y0() < 50;
            assertThat(inside).as("%s", box).isFalse();
        }
    }

    /** From one end of a station to the other, as wide as a frame's ribs and from over a vat's lip to under the rail. The arms are drawn at rest, and keep clear by moving. */
    @Test
    void nothingStandsInTheWayOfTheChain()
    {
        for (var station : BUILT)
        {
            if (station == Station.DRUM || station == Station.ARMS)
                continue;
            for (var piece : StationGeometry.whole(station))
            {
                var box = piece.box();
                assertThat(box.z1() > 17 && box.z0() < 31 && box.y1() > 26 && box.y0() < 50).as("%s in %s", box, station).isFalse();
            }
        }
    }

    @Test
    void whatATileDrawsIsFeltButInNoModel()
    {
        for (var station : BUILT)
            for (int part = 0; part < StationGeometry.parts(station); part++)
                assertThat(StationGeometry.piece(station, part)).noneMatch(piece -> piece.skin() == StationGeometry.Skin.UNSEEN);
        int middle = 3 * 3 + 4;
        assertThat(StationGeometry.piece(Station.VAT, middle)).isEmpty();
        assertThat(StationGeometry.shape(Station.VAT, StationGeometry.FOOT, Direction.SOUTH).max(Direction.Axis.Y)).isEqualTo(1);
    }
}
