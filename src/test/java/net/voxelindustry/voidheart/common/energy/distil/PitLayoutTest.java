package net.voxelindustry.voidheart.common.energy.distil;

import net.voxelindustry.voidheart.common.energy.distil.PitLayout.Cell;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PitLayoutTest
{
    /**
     * A world of solid ground, relative to the Head, with a pit dug into it.
     */
    private static final class Ground implements PitLayout.Reader
    {
        private final Map<String, Cell> cells = new HashMap<>();

        @Override
        public Cell at(int dx, int dy, int dz)
        {
            if (dy > 0)
                return Cell.OPEN;
            return cells.getOrDefault(dx + "," + dy + "," + dz, dy == 0 ? Cell.OPEN : Cell.SOLID);
        }

        Ground set(int dx, int dy, int dz, Cell cell)
        {
            cells.put(dx + "," + dy + "," + dz, cell);
            return this;
        }

        /**
         * A pit centred at (cx, cz) from the Head, with a curb and a shaft of the given depth in layers.
         */
        static Ground pit(int cx, int cz, int layers)
        {
            var ground = new Ground();
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++)
                {
                    var onRing = Math.max(Math.abs(x), Math.abs(z)) == 2;
                    var head = cx + x == 0 && cz + z == 0;
                    ground.set(cx + x, 0, cz + z, !onRing ? Cell.OPEN : head ? Cell.HEAD : Cell.CURB);
                }
            for (int dy = -1; dy >= -layers; dy--)
                for (int x = -1; x <= 1; x++)
                    for (int z = -1; z <= 1; z++)
                        ground.set(cx + x, dy, cz + z, Cell.OPEN);
            return ground;
        }
    }

    @Test
    void readsAPitFromAHeadOnAnEdge()
    {
        var pit = PitLayout.scan(Ground.pit(0, 2, 6)).orElseThrow();
        assertThat(pit.centreDx()).isZero();
        assertThat(pit.centreDz()).isEqualTo(2);
        assertThat(pit.depth()).isEqualTo(3);
        assertThat(pit.bands()).extracting(PitLayout.Band::rung)
                .containsExactly(DistillRung.STILLNESS, DistillRung.FIERY, DistillRung.SUFFERING);
        assertThat(pit.bands()).allMatch(PitLayout.Band::whole);
    }

    @Test
    void readsAPitFromAHeadOnACorner()
    {
        var pit = PitLayout.scan(Ground.pit(-2, 2, 12)).orElseThrow();
        assertThat(pit.centreDx()).isEqualTo(-2);
        assertThat(pit.centreDz()).isEqualTo(2);
        assertThat(pit.depth()).isEqualTo(6);
        assertThat(pit.bands().get(5).rung()).isEqualTo(DistillRung.CONTRAVOID);
    }

    @Test
    void findsTheBandWhoseShaftHoldsAPosition()
    {
        // Centre two blocks off the Head, three bands deep
        var pit = PitLayout.scan(Ground.pit(0, 2, 6)).orElseThrow();
        assertThat(PitLayout.bandAt(pit, 0, -1, 2)).isZero();
        assertThat(PitLayout.bandAt(pit, 1, -2, 3)).isZero();
        assertThat(PitLayout.bandAt(pit, -1, -3, 1)).isEqualTo(1);
        assertThat(PitLayout.bandAt(pit, 0, -6, 2)).isEqualTo(2);
        // Below the deepest band, in the curb's layer, or in a wall
        assertThat(PitLayout.bandAt(pit, 0, -7, 2)).isEqualTo(-1);
        assertThat(PitLayout.bandAt(pit, 0, 0, 2)).isEqualTo(-1);
        assertThat(PitLayout.bandAt(pit, 2, -3, 2)).isEqualTo(-1);
    }

    @Test
    void aHalfBandAboveTheFloorDoesntCount()
    {
        assertThat(PitLayout.scan(Ground.pit(0, 2, 5)).orElseThrow().depth()).isEqualTo(2);
    }

    @Test
    void aShaftDugPastTheDeepestBandCountsSix()
    {
        assertThat(PitLayout.scan(Ground.pit(0, 2, 20)).orElseThrow().depth()).isEqualTo(6);
    }

    @Test
    void noPitWithoutAWholeCurb()
    {
        assertThat(PitLayout.scan(Ground.pit(0, 2, 6).set(1, 0, 4, Cell.SOLID))).isEmpty();
        assertThat(PitLayout.scan(Ground.pit(0, 2, 6).set(0, 0, 2, Cell.SOLID))).isEmpty();
        assertThat(PitLayout.scan(new Ground())).isEmpty();
    }

    @Test
    void countsCoilsAndTapsInTheirBand()
    {
        var ground = Ground.pit(0, 2, 4)
                .set(-2, -1, 1, Cell.COIL)
                .set(2, -2, 3, Cell.COIL)
                .set(-2, -3, 2, Cell.COIL)
                .set(2, -4, 2, Cell.TAP);
        var pit = PitLayout.scan(ground).orElseThrow();
        assertThat(pit.bands().get(0).coils()).isEqualTo(2);
        assertThat(pit.bands().get(0).taps()).isEmpty();
        assertThat(pit.bands().get(1).coils()).isEqualTo(1);
        assertThat(pit.bands().get(1).taps()).containsExactly(new PitLayout.Offset(2, -4, 2));
        assertThat(pit.bands()).allMatch(PitLayout.Band::whole);
    }

    @Test
    void aGapInTheWallBreaksOnlyItsBand()
    {
        var pit = PitLayout.scan(Ground.pit(0, 2, 6).set(2, -3, 2, Cell.OPEN)).orElseThrow();
        assertThat(pit.depth()).isEqualTo(3);
        assertThat(pit.bands()).extracting(PitLayout.Band::whole).containsExactly(true, false, true);
    }

    @Test
    void waterInTheShaftBreaksItsBand()
    {
        var pit = PitLayout.scan(Ground.pit(0, 2, 6).set(0, -6, 2, Cell.OTHER)).orElseThrow();
        assertThat(pit.depth()).isEqualTo(3);
        assertThat(pit.bands()).extracting(PitLayout.Band::whole).containsExactly(true, true, false);
    }

    @Test
    void aCoilInTheShaftIsntAWallAndBreaksItsBand()
    {
        var pit = PitLayout.scan(Ground.pit(0, 2, 4).set(0, -1, 2, Cell.COIL)).orElseThrow();
        assertThat(pit.bands()).extracting(PitLayout.Band::whole).containsExactly(false, true);
    }

    /**
     * The haze of a band spans the layers whose walls count its coils, the deepest band's included.
     */
    @Test
    void topLayer_namesTheLayersABandCounts()
    {
        assertThat(PitLayout.topLayer(0)).isEqualTo(-1);
        var deepest = DistillRung.CONTRAVOID.band();
        assertThat(PitLayout.topLayer(deepest)).isEqualTo(-11);

        var top = PitLayout.topLayer(deepest);
        var ground = Ground.pit(0, 2, 12)
                .set(-2, top, 2, Cell.COIL)
                .set(2, top - DistillBalance.BAND_HEIGHT + 1, 2, Cell.COIL)
                .set(2, top + 1, 2, Cell.COIL);
        var bands = PitLayout.scan(ground).orElseThrow().bands();
        assertThat(bands.get(deepest).coils()).isEqualTo(2);
        assertThat(bands.get(deepest - 1).coils()).isEqualTo(1);
    }
}
