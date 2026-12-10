package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DaedalusGarrisonsTest
{
    private static final long SEED = 1234L;
    private static final int DISTRICTS_PER_THEME = 3;
    private static final int SEARCH_RADIUS = 30;

    private static List<DistrictPos> districtsOf(DaedalusTheme theme)
    {
        var found = new ArrayList<DistrictPos>();
        for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS && found.size() < DISTRICTS_PER_THEME; z++)
        {
            for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS && found.size() < DISTRICTS_PER_THEME; x++)
            {
                var pos = new DistrictPos(x, z);
                if (DaedalusTheme.at(pos) == theme)
                    found.add(pos);
            }
        }
        return found;
    }

    @Test
    void everyGarrisonHoldsFourToSixInItsOwnRoom_roundedUpByAPairOrABrood()
    {
        for (var theme : DaedalusTheme.values())
        {
            for (var pos : districtsOf(theme))
            {
                var plan = DistrictPlanner.generate(SEED, pos);
                var garrisons = plan.garrisons().rooms();
                assertThat(garrisons).as("garrisons in %s %s", theme, pos).hasSize(DaedalusBalance.garrisons(DaedalusRoster.of(theme).hasFlyers()));

                for (int index = 0; index < garrisons.size(); index++)
                {
                    var room = garrisons.get(index);
                    assertThat(DaedalusGarrisons.SHAPES).as("%s holds no strongbox", room.shape()).contains(room.shape());
                    assertThat(plan.garrisons().indexOf(room)).isEqualTo(index);

                    final int garrison = index;
                    var held = plan.mobs().placements().stream().filter(placement -> placement.garrison() == garrison).toList();
                    boolean dragoon = held.stream().anyMatch(placement -> placement.mob() == DaedalusMob.KERNACIAN_DRAGOON);
                    if (dragoon)
                    {
                        assertThat(held).as("the Dragoon holds its room alone").hasSize(1);
                        continue;
                    }
                    assertThat(held.size()).as("garrison %d in %s %s", index, theme, pos)
                            .isBetween(DaedalusBalance.GARRISON_MIN, DaedalusBalance.GARRISON_MAX + 2)
                            .isEqualTo(plan.mobs().garrisonSize(index));
                    for (var placement : held)
                    {
                        assertThat(placement.mob().placing).isEqualTo(DaedalusMob.Placing.FLOOR);
                        assertThat(placement.i()).isBetween(room.minI(), room.maxI());
                        assertThat(placement.j()).isBetween(room.minJ(), room.maxJ());
                        assertThat(placement.k()).isBetween(room.minK(), room.maxK());
                    }
                }
            }
        }
    }

    @Test
    void nearlyEveryGarrisonedMobFindsRoomToStand()
    {
        for (var theme : DaedalusTheme.values())
        {
            var plan = DistrictPlanner.generate(SEED, districtsOf(theme).getFirst());
            int planned = 0;
            int standing = 0;
            for (int index = 0; index < plan.garrisons().rooms().size(); index++)
            {
                planned += plan.mobs().garrisonSize(index);
                standing += DaedalusMobSpawner.standing(plan, index);
            }
            assertThat(standing).as("garrisoned mobs standing in %s", theme).isGreaterThanOrEqualTo((int) (planned * 0.9)).isLessThanOrEqualTo(planned);
        }
    }

    @Test
    void elitesLeaveTheDragoonAndTheBlowsTunedToAHealthBarAlone()
    {
        for (var theme : DaedalusTheme.values())
        {
            for (var pos : districtsOf(theme))
            {
                for (var placement : DistrictPlanner.generate(SEED, pos).mobs().placements())
                {
                    if (placement.elite() == null)
                        continue;
                    assertThat(DaedalusElites.canBeElite(placement.mob())).as("%s as an elite", placement.mob()).isTrue();
                    if (placement.mob() == DaedalusMob.LEGIONARY)
                        assertThat(placement.elite()).isNotEqualTo(EliteAffix.SPLITTING);
                }
            }
        }
        assertThat(DaedalusElites.canBeElite(DaedalusMob.KERNACIAN_DRAGOON)).isFalse();
        assertThat(DaedalusElites.canBeElite(DaedalusMob.MALIGNANT_BOULDER)).isFalse();
        assertThat(DaedalusElites.canBeElite(DaedalusMob.STALKING_WRAITH)).isFalse();
    }

    @Test
    void reinforcementsCarryElitesButHoldNoGarrison()
    {
        var plan = DistrictPlanner.generate(SEED, districtsOf(DaedalusTheme.GALLERY).getFirst());
        var wave = plan.mobs().reinforcements(1);
        assertThat(wave).allMatch(placement -> placement.garrison() == DaedalusMobPlan.NO_GARRISON);
        assertThat(wave.stream().filter(placement -> placement.elite() != null).count()).isPositive();
    }
    @Test
    void nearlyEveryGarrisonRoomHoldsOneStrongbox_andNoBarrel()
    {
        int rooms = 0;
        int boxed = 0;
        var canvas = new DaedalusCanvas(16, 16);
        for (var theme : DaedalusTheme.values())
        {
            for (var pos : districtsOf(theme))
            {
                var plan = DistrictPlanner.generate(SEED, pos);
                var garrisons = plan.garrisons().rooms();
                for (int index = 0; index < garrisons.size(); index++)
                {
                    var room = garrisons.get(index);
                    int minX = pos.originX() + room.minI() * DistrictPos.CELL;
                    int minZ = pos.originZ() + room.minJ() * DistrictPos.CELL;
                    int maxX = pos.originX() + (room.maxI() + 1) * DistrictPos.CELL - 1;
                    int maxZ = pos.originZ() + (room.maxJ() + 1) * DistrictPos.CELL - 1;
                    int minY = room.minK() * DistrictPos.CELL + 1;
                    int maxY = (room.maxK() + 1) * DistrictPos.CELL;

                    int caches = 0;
                    for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++)
                    {
                        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++)
                        {
                            canvas.reset(chunkX * 16, chunkZ * 16);
                            DistrictPainter.paint(plan, canvas);
                            for (int z = Math.max(minZ, chunkZ * 16); z <= Math.min(maxZ, chunkZ * 16 + 15); z++)
                                for (int x = Math.max(minX, chunkX * 16); x <= Math.min(maxX, chunkX * 16 + 15); x++)
                                    for (int y = minY; y <= maxY; y++)
                                        if (canvas.get(x, y, z) == DaedalusMaterial.CACHE && DaedalusGarrisons.at(plan, x, y, z) == index)
                                            caches++;
                        }
                    }
                    assertThat(caches).as("caches in garrison %d of %s %s", index, theme, pos).isLessThanOrEqualTo(1);
                    rooms++;
                    boxed += caches;
                }
            }
        }
        System.out.println("[Garrisons] strongboxes in " + boxed + " of " + rooms + " garrison rooms");
        assertThat(boxed / (double) rooms).as("share of garrison rooms holding a strongbox, %d of %d", boxed, rooms).isGreaterThanOrEqualTo(0.95);
    }
}
