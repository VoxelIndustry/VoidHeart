package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresFolioTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };

    @Test
    void everyFolioLiesSomewhereOfItsOwnAndIsFoundThere()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var sites = new HashSet<String>();
            for (var folio : ShoresFolio.values())
            {
                int[] site = folio.site(plan);
                assertThat(site).as("seed %d %s", seed, folio).isNotNull();
                assertThat(ShoresFolio.at(plan, site[0], site[1], site[2])).as("seed %d %s", seed, folio).isEqualTo(folio);
                assertThat(sites.add(site[0] + " " + site[1] + " " + site[2])).as("seed %d %s shares its place", seed, folio).isTrue();
            }
        }
    }

    @Test
    void eachPilgrimsNotesLieInAWreckChestOnItsOwnStrand()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (var pilgrim : ShoresPilgrim.values())
            {
                var folio = ShoresFolio.of(pilgrim);
                if (pilgrim == ShoresPilgrim.SEALED)
                {
                    assertThat(folio).isNull();
                    continue;
                }
                int dominion = plan.dominionOf(pilgrim);
                int[] chest = folio.site(plan);
                var wreck = plan.wrecks(dominion).wreckAt(chest[0], chest[2]);
                assertThat(wreck).as("seed %d %s", seed, pilgrim).isNotNull();
                assertThat(wreck.chests()).as("seed %d %s", seed, pilgrim).anyMatch(each -> each[0] == chest[0] && each[1] == chest[1] && each[2] == chest[2]);
                assertThat(wreck.code(chest[0], chest[1], chest[2]) & ShoresWreck.CHEST).isNotZero();
                assertThat(ShoresTerrain.dominionNear(chest[0])).isEqualTo(dominion);
                for (var other : wreck.chests())
                {
                    if (other != wreck.chests().getFirst())
                        assertThat(ShoresFolio.at(plan, other[0], other[1], other[2])).isNull();
                }
            }
        }
    }

    @Test
    void theLastTwoStandOnTheSealedDaisWithRoomToReadThem()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                if (dominion != ShoresLanding.SEALED)
                {
                    assertThat(citadel.folios()).isEmpty();
                    continue;
                }
                int[] before = citadel.beforeThrone();
                for (int[] lectern : citadel.folios())
                {
                    assertThat(citadel.at(lectern[0], lectern[1], lectern[2], 0)).isEqualTo(ShoresBuild.LECTERN);
                    assertThat(citadel.at(lectern[0], lectern[1] - 1, lectern[2], 0).solid()).isTrue();
                    assertThat(lectern[1]).isEqualTo(before[1]);
                    int z = lectern[2] + 1;
                    assertThat(citadel.at(lectern[0], lectern[1] - 1, z, 0).solid()).as("floor before it").isTrue();
                    assertThat(citadel.at(lectern[0], lectern[1], z, 0).solid()).as("room before it").isFalse();
                    assertThat(citadel.at(lectern[0], lectern[1] + 1, z, 0).solid()).as("headroom before it").isFalse();
                    for (int x = Math.min(before[0], lectern[0]); x <= Math.max(before[0], lectern[0]); x++)
                        assertThat(citadel.at(x, before[1] - 1, before[2], 0).solid()).as("dais from the throne's foot").isTrue();
                }
            }
        }
    }

    @Test
    void aCampFolioIsFoundOnEveryBlockOfItsHolderAndNoWhereElse()
    {
        var plan = ShoresPlan.of(SEEDS[0]);
        var camp = plan.camp(ShoresLanding.SEALED);
        int found = 0;
        for (int u = 0; u < ShoresCamp.WIDTH; u++)
        {
            for (int i = 0; i < ShoresCamp.DEPTH; i++)
            {
                for (int h = -ShoresCamp.LOW; h < ShoresCamp.HIGH; h++)
                {
                    int x = camp.west() + u;
                    int y = camp.level() + h;
                    int z = -(ShoresCamp.SOUTH + i);
                    int folio = camp.folioAt(x, y, z);
                    if (folio < 0)
                        continue;
                    found++;
                    int code = camp.code(x, y, z);
                    assertThat(CampBlock.of(code)).isIn(CampBlock.ATELIER_PROP, CampBlock.UNDERWAY_PROP);
                    int[] anchor = camp.folios().get(folio);
                    assertThat(Math.max(Math.abs(x - anchor[0]), Math.abs(z - anchor[2]))).isLessThanOrEqualTo(1);
                }
            }
        }
        // The lectern, the drafting table's two blocks, and the sighting post's table with its papers
        assertThat(found).isEqualTo(5);
    }
}
