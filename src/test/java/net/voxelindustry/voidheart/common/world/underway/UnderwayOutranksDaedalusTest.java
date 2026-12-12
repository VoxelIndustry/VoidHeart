package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMob;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobPlan;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusWardens;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.MobStats;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Underway lies under the Daedalus and must stay a step up from it. It fell behind once, while the Daedalus gained elites, wardens and
 * hazards, so this builds forts of each kind and districts of every theme, and fails if a fort's occupied rooms stop outranking the strongest
 * theme's garrisons on what a room's blows take off a player in Protection IV netherite and on the mean of those blows, or all the garrisons on
 * walking units' mean health and elite share. Wardens are left out: a fort's head unit is what answers them.
 * <p>
 * A fort's rooms hold fewer than a garrison, about three fighters against five, but each lands a blow about three times as hard: what a room
 * deals is weighed, not how many stand in it.
 */
class UnderwayOutranksDaedalusTest
{
    /** Health and main blow of each unit that fights, from {@link SecurityBalance}: a gun counts by one bullet of its burst. */
    private static final Map<UnderwayUnitKind, double[]> UNITS = new EnumMap<>(Map.of(
            UnderwayUnitKind.AUTOMATON, new double[] { SecurityBalance.AUTOMATON_HEALTH, SecurityBalance.AUTOMATON_LANCE_DAMAGE },
            UnderwayUnitKind.MANTLET, new double[] { SecurityBalance.MANTLET_HEALTH, SecurityBalance.MANTLET_BASH_DAMAGE },
            UnderwayUnitKind.RAM_CART, new double[] { SecurityBalance.CART_HEALTH, SecurityBalance.CART_RAM_DAMAGE },
            UnderwayUnitKind.SAPPER, new double[] { SecurityBalance.SAPPER_HEALTH, SecurityBalance.SAPPER_DAMAGE },
            UnderwayUnitKind.TURRET_CUPOLA, new double[] { SecurityBalance.CUPOLA_HEALTH, SecurityBalance.GUN_SHOT_DAMAGE },
            UnderwayUnitKind.EMBRASURE_GUN, new double[] { SecurityBalance.EMBRASURE_HEALTH, SecurityBalance.GUN_SHOT_DAMAGE },
            UnderwayUnitKind.TURRET_WELL, new double[] { SecurityBalance.WELL_HEALTH, SecurityBalance.WELL_SHELL_DAMAGE }));

    // Full netherite and Protection IV on every piece
    private static final double ARMOUR = 20;
    private static final double TOUGHNESS = 12;
    private static final double PROTECTION = 0.64;
    private static final long[] SEEDS = { 1L, 1234L, -987654321L };
    private static final int FORT_RANGE = 8;
    private static final int DISTRICTS_PER_THEME = 4;
    private static final int SEARCH_RADIUS = 30;

    /** The strongest theme's garrisons on what they deal. */
    private static double feltPerRoom;
    private static double meanBlow;
    /**
     * All garrisons together on what they are: the brief set walking units above the Daedalus's mean health, not its strongest theme's, and a
     * theme's own elite share only wanders off the 25% it rolls with four districts.
     */
    private static Census garrisons;

    private static final class Census
    {
        double rooms;
        double fighters;
        double walkers;
        double health;
        double elites;
        double eliteCandidates;
        double blow;

        void count(double blow, boolean elite)
        {
            fighters++;
            this.blow += felt(blow * (elite ? DungeonBalance.ELITE_DAMAGE : 1));
        }

        void walker(double health, boolean elite)
        {
            walkers++;
            this.health += health * (elite ? DungeonBalance.ELITE_HEALTH : 1);
        }

        /** @return what all of a room's blows together take off a player, one each */
        double feltPerRoom()
        {
            return blow / rooms;
        }

        double meanHealth()
        {
            return health / walkers;
        }

        double meanBlow()
        {
            return blow / fighters;
        }

        double eliteShare()
        {
            return elites / eliteCandidates;
        }
    }

    /** @return what a blow takes off a player in full netherite with Protection IV, by vanilla's armour and enchantment sums */
    static double felt(double damage)
    {
        double armour = Math.clamp(Math.max(ARMOUR / 5, ARMOUR - 4 * damage / (TOUGHNESS + 8)), 0, 20);
        return damage * (1 - armour / 25) * (1 - PROTECTION);
    }

    @BeforeAll
    static void censusTheDaedalus()
    {
        garrisons = new Census();
        for (var theme : DaedalusTheme.values())
        {
            var census = new Census();
            int found = 0;
            for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS && found < DISTRICTS_PER_THEME; z++)
            {
                for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS && found < DISTRICTS_PER_THEME; x++)
                {
                    var pos = new DistrictPos(x, z);
                    if (DaedalusTheme.at(pos) != theme)
                        continue;
                    found++;
                    var plan = DistrictPlans.get(SEEDS[1], pos);
                    census.rooms += plan.garrisons().rooms().size();
                    for (var placement : plan.mobs().placements())
                    {
                        if (!placement.mob().isMob() || placement.garrison() == DaedalusMobPlan.NO_GARRISON)
                            continue;
                        // The Dragoon holds the room it guards alone
                        if (placement.mob() == DaedalusMob.KERNACIAN_DRAGOON)
                        {
                            census.rooms--;
                            continue;
                        }
                        // A warden is the district's head, to be weighed against a fort's head unit, not its garrisons
                        if (DaedalusWardens.isWarden(placement.mob()))
                            continue;
                        var stats = MobStats.ALL.get(placement.mob().name());
                        assertThat(stats).as("stats for %s", placement.mob()).isNotNull();
                        boolean elite = placement.elite() != null;
                        census.count(stats[1], elite);
                        garrisons.walker(stats[0], elite);
                        garrisons.eliteCandidates++;
                        if (elite)
                            garrisons.elites++;
                    }
                }
            }
            feltPerRoom = Math.max(feltPerRoom, census.feltPerRoom());
            meanBlow = Math.max(meanBlow, census.meanBlow());
        }
    }

    @Test
    void aFortFeltThroughNetheriteIsWhatTheMachinesWereTunedFor()
    {
        assertThat(felt(SecurityBalance.AUTOMATON_LANCE_DAMAGE)).as("an automaton's lance").isBetween(5.0, 5.5);
    }

    @Test
    void everyKindOfFortOutranksTheDaedalus()
    {
        var forts = new EnumMap<UnderwayNode, Census>(UnderwayNode.class);
        for (long seed : SEEDS)
        {
            for (int z = -FORT_RANGE; z <= FORT_RANGE; z++)
            {
                for (int x = -FORT_RANGE; x <= FORT_RANGE; x++)
                {
                    var pos = new DistrictPos(x, z);
                    if (Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    // A breached fort is empty by design, and a flooded one lost its lowest level
                    if (fort.ruin() == UnderwayRuin.BREACHED)
                        continue;
                    var census = forts.computeIfAbsent(fort.node(), node -> new Census());
                    count(fort, census);
                }
            }
        }
        assertThat(forts).containsOnlyKeys(UnderwayNode.values());
        forts.forEach((node, census) ->
        {
            assertThat(census.feltPerRoom()).as("%s blows felt from an occupied room, against %.2f from a garrison of the strongest theme", node, feltPerRoom)
                    .isGreaterThan(feltPerRoom);
            assertThat(census.meanBlow()).as("%s mean blow felt, against %.2f", node, meanBlow).isGreaterThan(meanBlow);
            assertThat(census.meanHealth()).as("%s mean health of walking units, against %.2f", node, garrisons.meanHealth()).isGreaterThan(garrisons.meanHealth());
            assertThat(census.eliteShare()).as("%s refit share, against %.2f", node, garrisons.eliteShare()).isGreaterThan(garrisons.eliteShare());
        });
    }

    private static void count(UnderwayFort fort, Census census)
    {
        var occupied = new boolean[fort.rooms().size()];
        for (var unit : fort.units())
        {
            var stats = UNITS.get(unit.kind());
            if (stats == null)
                continue;
            if (UnderwayRefits.canBeRefitted(unit.kind()))
            {
                census.eliteCandidates++;
                if (unit.refit() != null)
                    census.elites++;
            }
            int room = roomOf(fort, unit);
            if (room < 0)
                continue;
            occupied[room] = true;
            census.count(stats[1], unit.refit() != null);
            if (!unit.kind().isMounted() && unit.kind() != UnderwayUnitKind.SAPPER)
                census.walker(stats[0], unit.refit() != null);
        }
        for (boolean room : occupied)
        {
            if (room)
                census.rooms++;
        }
    }

    /** @return the room a unit stands in, hangs over or watches from a wall of, by its place in the fort's list, or -1 */
    private static int roomOf(UnderwayFort fort, UnderwayUnit unit)
    {
        var rooms = fort.rooms();
        for (int index = 0; index < rooms.size(); index++)
        {
            var room = rooms.get(index);
            if (unit.along() >= room.a0() - 1 && unit.along() <= room.a1() + 1 && unit.across() >= room.c0() - 1 && unit.across() <= room.c1() + 1
                && unit.y() >= room.floorY() && unit.y() <= room.floorY() + room.height() + 1)
                return index;
        }
        return -1;
    }
}
