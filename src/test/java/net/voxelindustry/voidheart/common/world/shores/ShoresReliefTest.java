package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresReliefTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L, 77, 31337 };

    @Test
    void everyWayTellsItsPilgrimsStoryOverItsLowestGateAndItsHighest()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var where = "seed " + seed + " dominion " + dominion;
                assertThat(citadel.gates()).as(where).hasSizeGreaterThanOrEqualTo(2);
                var friezes = citadel.friezes();
                assertThat(friezes).as(where).hasSize(2);
                assertThat(friezes.getFirst().fromLast()).isFalse();
                assertThat(friezes.getFirst().z()).isEqualTo(-citadel.gates().getFirst());
                assertThat(friezes.getLast().fromLast()).isTrue();
                assertThat(friezes.getLast().z()).isEqualTo(-citadel.gates().getLast());
                for (var frieze : friezes)
                    assertThat(frieze.pilgrim()).isEqualTo(plan.pilgrim(dominion));
            }
        }
    }

    @Test
    void aFriezeFillsItsGatesFaceFromPierToPierOverTheArchAndFacesOpenAir()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                for (var frieze : citadel.friezes())
                {
                    var where = "seed " + seed + " dominion " + dominion + (frieze.fromLast() ? " highest" : " lowest");
                    var tiles = new HashSet<Integer>();
                    for (int column = 0; column < ShoresRelief.COLUMNS; column++)
                    {
                        int x = frieze.x() + column;
                        for (int row = 0; row < ShoresRelief.ROWS; row++)
                        {
                            int y = frieze.y() + row;
                            assertThat(citadel.at(x, y, frieze.z(), 0)).as(where).isEqualTo(ShoresBuild.RELIEF);
                            assertThat(citadel.reliefAt(x, y, frieze.z())).isSameAs(frieze);
                            tiles.add(frieze.tile(x, y, frieze.z()));
                            int top = ShoresTerrain.writtenTop(plan, x, frieze.z() + 1);
                            assertThat(top).as(where + " face buried at column " + column).isLessThan(y);
                            for (var structure : plan.structures(dominion))
                                assertThat(structure.at(x, y, frieze.z() + 1, top).solid()).as(where + " face hidden at column " + column).isFalse();
                        }
                        assertThat(citadel.at(x, frieze.y() + ShoresRelief.ROWS, frieze.z(), 0).solid()).as(where + " over the gate's top").isFalse();
                    }
                    assertThat(tiles).hasSize(ShoresRelief.TILES).allMatch(tile -> tile >= 0 && tile < ShoresRelief.TILES);
                    int middle = frieze.x() + ShoresRelief.COLUMNS / 2;
                    assertThat(citadel.at(middle, frieze.y() - 1, frieze.z(), 0)).as(where + " over the arch").isEqualTo(ShoresBuild.AIR);
                    assertThat(citadel.reliefAt(middle, frieze.y(), frieze.z() - 1)).as(where + " only on the south face").isNull();
                }
            }
        }
    }

    @Test
    void eachPictureAndLineBelongsToOnePilgrimsStory()
    {
        var lines = new HashSet<String>();
        for (var pilgrim : ShoresPilgrim.values())
        {
            for (boolean fromLast : new boolean[] { false, true })
            {
                var relief = new ShoresRelief(0, 0, 0, pilgrim, fromLast);
                assertThat(relief.picture()).isBetween(0, ShoresRelief.PICTURES - 1);
                assertThat(lines.add(relief.line())).isTrue();
            }
        }
        assertThat(lines).hasSize(ShoresRelief.PICTURES);
    }
}
