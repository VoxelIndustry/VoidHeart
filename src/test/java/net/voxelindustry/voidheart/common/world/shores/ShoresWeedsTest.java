package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.glebe.PlaceGrowth;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Strand wrack lies only along the tide's highest reach on sand or glass, and blood rushes only on the ash past the strand, each in sparse drifts. */
class ShoresWeedsTest
{
    private static final long SEED = 1234L;

    @Test
    void wrackLinesTheTideAndRushesStandOnTheAsh()
    {
        int wrack = 0, rushes = 0, columns = 0;
        for (int x = -400; x <= 400; x++)
        {
            for (int inland = 0; inland <= ShoresTerrain.MUSTERS + 40; inland++)
            {
                int z = -inland;
                var ground = ShoresTerrain.ground(SEED, x, z, 0);
                var growth = ShoresWeeds.at(SEED, x, z, ground);
                columns++;
                if (growth == PlaceGrowth.STRAND_WRACK)
                {
                    wrack++;
                    assertThat(inland).isBetween(ShoresTerrain.TIDE - ShoresWeeds.WRACK_BELOW, ShoresTerrain.TIDE + ShoresWeeds.WRACK_ABOVE);
                    assertThat(ground).isIn(ShoresTerrain.Ground.BONE_SAND, ShoresTerrain.Ground.BLACK_GLASS);
                }
                else if (growth == PlaceGrowth.BLOOD_RUSHES)
                {
                    rushes++;
                    assertThat(ground).isEqualTo(ShoresTerrain.Ground.ASH);
                    assertThat(inland).isBetween(ShoresTerrain.STRAND, ShoresWeeds.RUSHES_TO);
                }
                else
                    assertThat(growth).isNull();
            }
        }
        // Along 800 blocks of coast the tide line holds a few hundred heaps, and the ash a few hundred clumps, out of a quarter million columns
        assertThat(wrack).as("wrack of %d columns", columns).isBetween(150, 2500);
        assertThat(rushes).as("rushes of %d columns", columns).isBetween(150, 6000);
    }
}
