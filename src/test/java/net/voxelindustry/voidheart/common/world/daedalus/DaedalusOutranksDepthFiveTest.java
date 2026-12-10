package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPlan;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Daedalus must stay a step up from the hardest bubbles. Bubbles gained elites and hazards once without anyone checking it, and districts
 * fell behind. This builds the largest depth 5 bubble of every theme and districts of every theme, and fails if any district stops outranking
 * the strongest of the bubbles.
 */
class DaedalusOutranksDepthFiveTest
{
    /**
     * Base health and blow of every mob either can hold, from their {@code createAttributes}: keep them in step. A barnacle counts at its middle
     * stage, and a Stalking Wraith by the creeping blow it lands most, not its rush.
     */
    private static final Map<String, double[]> STATS = Map.ofEntries(
            entry("VOID_SKELETON", new double[] { 26, 6 }),
            entry("VOID_GHOUL", new double[] { 34, 7 }),
            entry("WRAITH", new double[] { 30, 6 }),
            entry("WRAITH_SCARAB", new double[] { 14, 4 }),
            entry("WRAITH_BEAST", new double[] { 70, 16 }),
            entry("CRAB_SMALL", new double[] { 8, 3 }),
            entry("CRAB_MEDIUM", new double[] { 22, 5 }),
            entry("CRAB_LARGE", new double[] { 50, 9 }),
            entry("BARNACLE", new double[] { 16, 4 }),
            entry("FALLEN_NOVICE", new double[] { 20, 5 }),
            entry("FALLEN_ADEPT", new double[] { 44, 9 }),
            entry("FALLEN_ELDER", new double[] { 80, 8 }),
            entry("EYE_MAW", new double[] { 10, 5 }),
            entry("ARCANE_EYE", new double[] { 24, 6 }),
            entry("LARGE_EYE_MAW", new double[] { 60, 0 }),
            entry("MARIONETTE_SOLDIER", new double[] { 40, 7 }),
            entry("MARIONETTE_DANCER", new double[] { 20, 5 }),
            entry("MARIONETTE_JESTER", new double[] { 24, 6 }),
            entry("SENTINEL_STATUE", new double[] { 40, 7 }),
            entry("STALKING_WRAITH", new double[] { 70, 20 }),
            entry("FALLEN_BISHOP", new double[] { 120, 16 }),
            entry("MALIGNANT_BOULDER", new double[] { 240, 20 }),
            entry("LEGIONARY", new double[] { 70, 18 }),
            entry("CENTURION", new double[] { 150, 16 }),
            entry("KERNACIAN_DRAGOON", new double[] { 400, 12 }),
            // The armillary themes' head mobs, one to a bubble
            entry("FOREMAN", new double[] { 140, 8 }),
            entry("SENESCHAL", new double[] { 110, 9 }),
            entry("AUROCHS", new double[] { 130, 8 }),
            entry("PENITENT", new double[] { 100, 6 }),
            entry("SANDCLAD", new double[] { 110, 9 }),
            entry("PEACOCK", new double[] { 80, 5 }),
            entry("UNDERSTUDY", new double[] { 100, 4 }),
            entry("CANTOR", new double[] { 100, 3 }),
            entry("UNDERTOW", new double[] { 90, 4 }),
            entry("CAP_MOTHER", new double[] { 120, 9 }),
            // A colony is six to ten bells of 14 health, each stinging for 2
            entry("COLONY", new double[] { 112, 2 }),
            entry("LAMMERGEIER", new double[] { 90, 4 }),
            entry("INGROWN", new double[] { 230, 14 }),
            entry("CONDUCTOR", new double[] { 210, 14 }),
            entry("CRIER", new double[] { 200, 14 }),
            entry("DIVER", new double[] { 240, 14 }),
            entry("REGISTRAR", new double[] { 220, 14 }),
            entry("PENDULUM", new double[] { 260, 16 }));

    /** A mob a player must take seriously: an elite, or one with this much health to begin with. */
    private static final double STRONG_HEALTH = 60;
    private static final long[] SEEDS = { 0L, 1234L, -987654321L };
    private static final int DISTRICTS_PER_THEME = 4;
    private static final int SEARCH_RADIUS = 30;

    private static Census bubbles;
    /** Mobs per room in a bubble, over all themes, against which a garrison is weighed. */
    private static double bubblePerRoom;

    /**
     * What a place holds, summed over the samples taken of it.
     */
    private static final class Census
    {
        int samples;
        double mobs;
        double strong;
        double elites;
        double health;
        double blow;
        double rooms;

        void count(String mob, boolean elite)
        {
            var stats = STATS.get(mob);
            assertThat(stats).as("stats for %s", mob).isNotNull();
            mobs++;
            health += stats[0] * (elite ? DungeonBalance.ELITE_HEALTH : 1);
            blow += stats[1] * (elite ? DungeonBalance.ELITE_DAMAGE : 1);
            if (elite)
                elites++;
            if (elite || stats[0] >= STRONG_HEALTH)
                strong++;
        }

        double strongPerSample()
        {
            return strong / samples;
        }

        double meanHealth()
        {
            return health / mobs;
        }

        double meanBlow()
        {
            return blow / mobs;
        }

        double perRoom()
        {
            return mobs / rooms;
        }
    }

    @BeforeAll
    static void censusTheHardestBubbles()
    {
        // The strongest theme on each measure, so a district must beat them all
        var all = new ArrayList<Census>();
        for (var theme : DungeonTheme.values())
        {
            if (!theme.comesIn(DungeonSize.LARGE))
                continue;
            var census = new Census();
            for (int index = 0; index < SEEDS.length; index++)
            {
                var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.LARGE, theme, DungeonAddress.MAX_DIFFICULTY,
                        index % 2 == 0 ? DungeonLayout.BURIED : DungeonLayout.FLOATING, SEEDS[index]));
                census.samples++;
                census.rooms += plan.rooms().size();
                for (var placement : plan.mobs())
                    census.count(placement.mob().name(), placement.elite() != null);
            }
            all.add(census);
        }

        bubbles = new Census();
        bubbles.samples = 1;
        bubbles.mobs = 1;
        bubbles.rooms = 1;
        bubbles.strong = all.stream().mapToDouble(Census::strongPerSample).max().orElseThrow();
        bubbles.health = all.stream().mapToDouble(Census::meanHealth).max().orElseThrow();
        bubbles.blow = all.stream().mapToDouble(Census::meanBlow).max().orElseThrow();
        bubblePerRoom = all.stream().mapToDouble(Census::perRoom).average().orElseThrow();
    }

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
    void everyThemeOutranksTheHardestBubbles()
    {
        for (var theme : DaedalusTheme.values())
        {
            var census = new Census();
            double garrisoned = 0;
            double garrisons = 0;
            for (var pos : districtsOf(theme))
            {
                var plan = DistrictPlanner.generate(SEEDS[1], pos);
                census.samples++;
                garrisons += plan.garrisons().rooms().size();
                for (var placement : plan.mobs().placements())
                {
                    if (!placement.mob().isMob())
                        continue;
                    census.count(placement.mob().name(), placement.elite() != null);
                    if (placement.garrison() != DaedalusMobPlan.NO_GARRISON && placement.mob() != DaedalusMob.KERNACIAN_DRAGOON)
                        garrisoned++;
                }
                // The Dragoon holds the room it guards alone
                if (plan.mobs().placements().stream().anyMatch(placement -> placement.mob() == DaedalusMob.KERNACIAN_DRAGOON && placement.garrison() != DaedalusMobPlan.NO_GARRISON))
                    garrisons--;
            }

            assertThat(census.strongPerSample()).as("%s strong mobs a district, against %.1f in the hardest bubble", theme, bubbles.strong)
                    .isGreaterThanOrEqualTo(bubbles.strong * 2);
            assertThat(census.meanHealth()).as("%s mean health, against %.1f", theme, bubbles.health)
                    .isGreaterThanOrEqualTo(bubbles.health * 1.25);
            assertThat(census.meanBlow()).as("%s mean blow, against %.1f", theme, bubbles.blow)
                    .isGreaterThanOrEqualTo(bubbles.blow * 1.2);
            assertThat(garrisoned / garrisons).as("%s mobs a garrison, against %.1f a room in a bubble", theme, bubblePerRoom)
                    .isGreaterThanOrEqualTo(bubblePerRoom);
            assertThat(census.elites / census.mobs).as("%s elite share", theme)
                    .isGreaterThan(DungeonBalance.ELITE_SHARE[DungeonBalance.ELITE_SHARE.length - 1]);
        }
    }
}
