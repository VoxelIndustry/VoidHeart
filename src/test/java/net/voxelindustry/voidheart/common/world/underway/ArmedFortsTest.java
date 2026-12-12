package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An armed fort is the fort a world made before armed forts keeps, with refits, more units after its own and something to open in each section.
 * Its units are named by their place in the fort's list in saved data, so the fort it was must stay its first units, untouched.
 */
class ArmedFortsTest
{
    private static final long[] SEEDS = { 1L, 1234L, -987654321L };
    private static final int RANGE = 5;

    private static List<DistrictPos> districts(long seed)
    {
        var found = new ArrayList<DistrictPos>();
        for (int z = -RANGE; z <= RANGE; z++)
        {
            for (int x = -RANGE; x <= RANGE; x++)
            {
                var pos = new DistrictPos(x, z);
                if (Ateliers.at(seed, pos) == null)
                    found.add(pos);
            }
        }
        return found;
    }

    @Test
    void anArmedFortIsTheFortItWasWithMoreAfterIt()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districts(seed))
            {
                var old = ArmedForts.unarmed(() -> UnderwayPlans.plan(seed, pos));
                var armed = UnderwayPlans.plan(seed, pos);
                assertThat(armed.rooms()).as("rooms under %s", pos).isEqualTo(old.rooms());
                assertThat(armed.strokes()).as("strokes under %s", pos).isEqualTo(old.strokes());
                assertThat(armed.props()).as("props under %s", pos).isEqualTo(old.props());
                // The bays an armed flooded fort holds behind surge doors take their units with them
                var kept = old.units().stream().filter(unit -> armed.surges().stream().noneMatch(surge -> surge.holds(unit.along(), unit.y(), unit.across()))).toList();
                assertThat(armed.units().size()).as("units under %s", pos).isGreaterThanOrEqualTo(kept.size());
                for (int index = 0; index < kept.size(); index++)
                    assertThat(armed.units().get(index).refitted(null)).as("unit %d under %s, seed %d", index, pos, seed).isEqualTo(kept.get(index));
            }
        }
    }

    @Test
    void anUnarmedFortHoldsNothingNew()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districts(seed))
            {
                var old = ArmedForts.unarmed(() -> UnderwayPlans.plan(seed, pos));
                assertThat(old.caches()).as("caches under %s", pos).isEmpty();
                assertThat(old.surges()).as("held bays under %s", pos).isEmpty();
                assertThat(old.units()).as("refits under %s", pos).allMatch(unit -> unit.refit() == null);
            }
        }
    }

    @Test
    void aFortIsArmedTheSameEveryTime()
    {
        var pos = new DistrictPos(2, -3);
        for (long seed : SEEDS)
            assertThat(UnderwayPlans.plan(seed, pos)).isEqualTo(UnderwayPlans.plan(seed, pos));
    }

    @Test
    void aFortUnderAnOldRegionKeepsTheFortItHad()
    {
        var pos = new DistrictPos(3, 1);
        long region = net.voxelindustry.voidheart.common.world.OldRegions.key(Math.floorDiv(pos.originX(), net.voxelindustry.voidheart.common.world.OldRegions.REGION_BLOCKS),
                Math.floorDiv(pos.originZ(), net.voxelindustry.voidheart.common.world.OldRegions.REGION_BLOCKS));
        assertThat(ArmedForts.isArmed(pos, Set.of())).isTrue();
        assertThat(ArmedForts.isArmed(pos, Set.of(region))).isFalse();
    }

    @Test
    void everyGuardedSectionHasOneLockerAndCachesStandAgainstAWall()
    {
        int crates = 0;
        int forts = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districts(seed))
            {
                var fort = UnderwayPlans.plan(seed, pos);
                forts++;
                var lockers = new EnumMap<UnderwaySection, Integer>(UnderwaySection.class);
                for (var cache : fort.caches())
                {
                    if (cache.kind() == UnderwayCache.Kind.LOCKER)
                        lockers.merge(cache.section(), 1, Integer::sum);
                    else
                        crates++;
                }
                for (var section : UnderwaySection.values())
                {
                    assertThat(lockers.getOrDefault(section, 0)).as("lockers of the %s level under %s, seed %d", section, pos, seed).isLessThanOrEqualTo(1);
                    if (fort.unitCount(section) > 0 && hasRooms(fort, section))
                        assertThat(lockers.getOrDefault(section, 0)).as("locker of the guarded %s level of the %s under %s, seed %d", section, fort.node(), pos, seed).isEqualTo(1);
                }

                var canvas = paint(seed, pos);
                var frame = fort.frame();
                for (var cache : fort.caches())
                {
                    int x = frame.x(cache.along(), cache.across());
                    int z = frame.z(cache.along(), cache.across());
                    var material = cache.kind() == UnderwayCache.Kind.LOCKER ? UnderwayMaterial.LOCKER : UnderwayMaterial.CRATE;
                    assertThat(canvas.get(x, cache.y(), z)).as("%s under %s", cache, pos).isEqualTo(material);
                    int behindX = frame.x(cache.along() - cache.faceAlong(), cache.across() - cache.faceAcross());
                    int behindZ = frame.z(cache.along() - cache.faceAlong(), cache.across() - cache.faceAcross());
                    assertThat(canvas.get(behindX, cache.y(), behindZ).isOpen()).as("wall behind %s under %s", cache, pos).isFalse();
                    int frontX = frame.x(cache.along() + cache.faceAlong(), cache.across() + cache.faceAcross());
                    int frontZ = frame.z(cache.along() + cache.faceAlong(), cache.across() + cache.faceAcross());
                    assertThat(canvas.get(frontX, cache.y(), frontZ).isOpen()).as("room before %s under %s", cache, pos).isTrue();
                    assertThat(canvas.get(x, cache.y() - 1, z).isOpen()).as("floor under %s under %s", cache, pos).isFalse();
                }
            }
        }
        assertThat(crates).as("supply crates over %d forts", forts).isPositive();
    }

    @Test
    void aboutAThirdOfTheMachinesThatCanBeAreRefitted()
    {
        int candidates = 0;
        int refitted = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districts(seed))
            {
                for (var unit : UnderwayPlans.plan(seed, pos).units())
                {
                    if (!UnderwayRefits.canBeRefitted(unit.kind()))
                    {
                        assertThat(unit.refit()).as("%s under %s", unit.kind(), pos).isNull();
                        continue;
                    }
                    candidates++;
                    if (unit.refit() == null)
                        continue;
                    refitted++;
                    assertThat(unit.refit().isRefit()).as("%s's trait", unit.kind()).isTrue();
                    assertThat(UnderwayRefits.refits(unit.kind())).contains(unit.refit());
                    if (unit.kind() == UnderwayUnitKind.TURRET_WELL)
                        assertThat(unit.refit()).as("a well never moves to be overdriven").isNotEqualTo(EliteAffix.OVERDRIVEN);
                }
            }
        }
        assertThat(refitted / (double) candidates).as("%d refitted of %d", refitted, candidates).isBetween(UnderwayBalance.REFIT_SHARE - 0.04, UnderwayBalance.REFIT_SHARE + 0.04);
    }

    private static boolean hasRooms(UnderwayFort fort, UnderwaySection section)
    {
        return fort.rooms().stream().anyMatch(room -> !room.kind().isCutOff() && room.floorY() == section.floorY());
    }

    private static UnderwayCanvas paint(long seed, DistrictPos pos)
    {
        var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
        canvas.reset(pos.originX(), pos.originZ());
        UnderwayPlans.paint(seed, canvas);
        return canvas;
    }
}
