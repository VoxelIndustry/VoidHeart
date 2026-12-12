package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What each section of a fort holds in reserve against a party: up to three waves of Automatons and Mantlets with a Fitter, about half the
 * walking machines the section was built with, posted on free floor of its rooms and named after the fort's own units.
 */
class UnderwayWavesTest
{
    private static final long[] SEEDS = { 1L, 1234L, -987654321L };
    private static final int RANGE = 4;
    private static final Set<UnderwayUnitKind> WAVE_KINDS = Set.of(UnderwayUnitKind.AUTOMATON, UnderwayUnitKind.MANTLET, UnderwayUnitKind.FITTER);

    private record Planned(long seed, UnderwayFort fort) {}

    private static List<Planned> forts()
    {
        var found = new ArrayList<Planned>();
        for (long seed : SEEDS)
        {
            for (int z = -RANGE; z <= RANGE; z++)
            {
                for (int x = -RANGE; x <= RANGE; x++)
                {
                    var pos = new DistrictPos(x, z);
                    if (Ateliers.at(seed, pos) == null)
                        found.add(new Planned(seed, UnderwayPlans.fort(seed, pos)));
                }
            }
        }
        return found;
    }

    @Test
    void everyGuardedSectionHoldsItsWavesAndNoOtherDoes()
    {
        int full = 0;
        int guarded = 0;
        for (var planned : forts())
        {
            var fort = planned.fort();
            for (var section : UnderwaySection.values())
            {
                int count = fort.waveCount(section);
                assertThat(count).as("waves of %s under %s", section, fort.pos()).isBetween(0, UnderwayBalance.WAVES);
                if (fort.unitCount(section) == 0)
                {
                    assertThat(count).as("waves of unguarded %s under %s", section, fort.pos()).isZero();
                    continue;
                }
                guarded++;
                if (count == UnderwayBalance.WAVES)
                    full++;
                for (int number = 0; number < count; number++)
                    assertThat(fort.wave(section, number)).as("wave %d of %s under %s", number, section, fort.pos()).isNotEmpty();
                assertThat(fort.wave(section, count)).isEmpty();
            }
            if (fort.ruin() == UnderwayRuin.BREACHED)
                assertThat(fort.waves()).as("a breached fort under %s", fort.pos()).isEmpty();
            if (fort.ruin() == UnderwayRuin.FLOODED)
                assertThat(fort.waveCount(UnderwaySection.RAIL)).as("the drowned rail level under %s", fort.pos()).isZero();
        }
        assertThat(full).as("guarded sections holding a full reserve, of %d", guarded).isGreaterThan(guarded * 9 / 10);
    }

    @Test
    void aWaveIsAboutHalfWhatTheSectionWasBuiltWith()
    {
        for (var planned : forts())
        {
            var fort = planned.fort();
            for (var wave : fort.waves())
            {
                long walkers = fort.units().stream().filter(unit -> unit.section() == wave.section() && !unit.kind().isMounted()).count();
                long size = Math.max(UnderwayBalance.WAVE_MIN, Math.round(walkers * UnderwayBalance.WAVE_SHARE));
                long machines = wave.units().stream().filter(unit -> unit.kind() != UnderwayUnitKind.FITTER).count();
                assertThat(machines).as("%s under %s", wave, fort.pos()).isBetween(1L, size);
                assertThat(wave.units()).as("%s under %s", wave, fort.pos()).allMatch(unit -> WAVE_KINDS.contains(unit.kind()) && unit.emergency()
                        && unit.section() == wave.section());
                assertThat(wave.units().stream().filter(unit -> unit.kind() == UnderwayUnitKind.FITTER).count()).isLessThanOrEqualTo(1);
            }
        }
    }

    @Test
    void waveUnitsAreNamedAfterTheFortsOwn()
    {
        for (var planned : forts())
        {
            var fort = planned.fort();
            int index = fort.units().size();
            for (int unit = 0; unit < fort.units().size(); unit++)
                assertThat(fort.isWaveUnit(unit)).isFalse();
            for (var wave : fort.waves())
            {
                var named = fort.wave(wave.section(), wave.number());
                assertThat(named).as("%s under %s", wave, fort.pos()).hasSize(wave.units().size());
                for (int place = 0; place < named.size(); place++)
                {
                    assertThat(named.get(place)).isEqualTo(index);
                    assertThat(fort.unit(index)).isEqualTo(wave.units().get(place));
                    assertThat(fort.isWaveUnit(index)).isTrue();
                    index++;
                }
            }
            assertThat(fort.unit(index)).isNull();
            assertThat(fort.unit(-1)).isNull();
        }
    }

    @Test
    void wavesArePostedOnFreeFloorNobodyElseHolds()
    {
        for (var planned : forts())
        {
            var fort = planned.fort();
            var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
            canvas.reset(fort.pos().originX(), fort.pos().originZ());
            UnderwayPlans.paint(planned.seed(), canvas);
            var frame = fort.frame();
            var held = new HashSet<List<Integer>>();
            for (var unit : fort.units())
                held.add(List.of(unit.along(), unit.y(), unit.across()));
            for (var cache : fort.caches())
                held.add(List.of(cache.along(), cache.y(), cache.across()));
            for (var wave : fort.waves())
            {
                for (var unit : wave.units())
                {
                    int x = frame.x(unit.along(), unit.across());
                    int z = frame.z(unit.along(), unit.across());
                    assertThat(held.add(List.of(unit.along(), unit.y(), unit.across()))).as("%s of %s under %s shares its post", unit, wave, fort.pos()).isTrue();
                    assertThat(canvas.get(x, unit.y(), z)).as("%s under %s", unit, fort.pos()).isEqualTo(UnderwayMaterial.AIR);
                    assertThat(canvas.propAt(x, unit.y(), z)).as("prop at %s under %s", unit, fort.pos()).isNull();
                    if (unit.kind().isTall())
                    {
                        assertThat(canvas.get(x, unit.y() + 1, z)).as("over %s under %s", unit, fort.pos()).isEqualTo(UnderwayMaterial.AIR);
                        assertThat(canvas.propAt(x, unit.y() + 1, z)).as("prop over %s under %s", unit, fort.pos()).isNull();
                    }
                    assertThat(canvas.get(x, unit.y() - 1, z).isOpen()).as("floor under %s under %s", unit, fort.pos()).isFalse();
                }
            }
        }
    }

    @Test
    void wavesAreRefittedAsTheGarrisonsAre()
    {
        int candidates = 0;
        int refitted = 0;
        for (var planned : forts())
        {
            for (var wave : planned.fort().waves())
            {
                for (var unit : wave.units())
                {
                    if (!UnderwayRefits.canBeRefitted(unit.kind()))
                    {
                        assertThat(unit.refit()).isNull();
                        continue;
                    }
                    candidates++;
                    if (unit.refit() != null)
                        refitted++;
                }
            }
        }
        assertThat((double) refitted / candidates).as("refitted share of %d wave machines", candidates).isBetween(UnderwayBalance.REFIT_SHARE - 0.05, UnderwayBalance.REFIT_SHARE + 0.05);
    }

    @Test
    void aFortWithoutArmsStillHoldsItsWavesAndKeepsItsOwnUnits()
    {
        var pos = new DistrictPos(1, -1);
        for (long seed : SEEDS)
        {
            var old = ArmedForts.unarmed(() -> UnderwayPlans.plan(seed, pos));
            var again = ArmedForts.unarmed(() -> UnderwayPlans.plan(seed, pos));
            assertThat(old).isEqualTo(again);
            if (old.units().stream().anyMatch(unit -> !unit.kind().isMounted()))
                assertThat(old.waves()).as("seed %d", seed).isNotEmpty();
        }
    }
}
