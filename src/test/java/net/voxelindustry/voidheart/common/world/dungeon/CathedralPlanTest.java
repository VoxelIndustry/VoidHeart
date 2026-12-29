package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.cathedral.CenserSwing;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * In whole Cathedrals: every censer hangs from a vault with a clear swing over open air, every broken lancet faces an open room, and every votive rack
 * stands on a floor with room over it. Across all of them, each hazard turns up.
 */
class CathedralPlanTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    static Stream<Arguments> cathedrals()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < 4; seed++)
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.CATHEDRAL, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 7919L * seed + 11)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("cathedrals")
    void everyCenser_swingsClearUnderItsVault(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var censer : plan.censers())
        {
            int x = censer[0], anchor = censer[1], z = censer[2];
            var swings = Direction.values()[censer[3]];
            assertThat(grid.material(x, anchor, z)).isEqualTo(CENSER);
            assertThat(swings.getAxis().isHorizontal()).isTrue();

            int foot = anchor - 1;
            while (grid.material(x, foot - 1, z).isPassable())
                foot--;
            double length = anchor - (foot + CenserSwing.BOB_HEIGHT);
            assertThat(length).as("chain of the censer at %d %d %d in %s", x, anchor, z, blueprint).isBetween(CenserSwing.MIN_LENGTH, CenserSwing.MOST_LENGTH);
            double amplitude = CenserSwing.clearAmplitude((cx, cy, cz) -> !grid.isInside(cx, cy, cz) || !grid.material(cx, cy, cz).isOpen(), x + 0.5, anchor,
                    z + 0.5, swings.getStepX(), swings.getStepZ(), length);
            assertThat(amplitude).as("swing of the censer at %d %d %d in %s", x, anchor, z, blueprint).isPositive();
        }
    }

    @ParameterizedTest
    @MethodSource("cathedrals")
    void everyLancet_facesAnOpenRoom_andEveryRack_standsOnTheFloor(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var lancet : plan.brokenLancets())
        {
            var into = Direction.values()[lancet[3]];
            assertThat(grid.material(lancet[0], lancet[1], lancet[2])).isEqualTo(BROKEN_LANCET);
            assertThat(grid.material(lancet[0] + into.getStepX(), lancet[1], lancet[2] + into.getStepZ()).isOpen())
                    .as("the room before the lancet at %d %d %d in %s", lancet[0], lancet[1], lancet[2], blueprint).isTrue();
        }
        for (var rack : plan.votiveRacks())
        {
            assertThat(grid.material(rack[0], rack[1], rack[2])).isEqualTo(VOTIVE_RACK);
            assertThat(FoundryHazards.isPlainFloor(grid.material(rack[0], rack[1] - 1, rack[2]))).as("floor under the rack in %s", blueprint).isTrue();
            assertThat(grid.material(rack[0], rack[1] + 1, rack[2]).isOpen()).as("room over the rack in %s", blueprint).isTrue();
        }
    }

    @Test
    void cathedrals_holdEveryHazard()
    {
        int censers = 0, lancets = 0, racks = 0;
        for (var arguments : cathedrals().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            censers += plan.censers().size();
            lancets += plan.brokenLancets().size();
            racks += plan.votiveRacks().size();
        }
        System.out.println("[Cathedral] " + censers + " censers, " + lancets + " broken lancets, " + racks + " votive racks");
        assertThat(censers).isPositive();
        assertThat(lancets).isPositive();
        assertThat(racks).isPositive();
    }

    @Test
    void aSwing_isSlowerOnALongerChain_andStaysWithinItsAmplitude()
    {
        assertThat(CenserSwing.period(12)).isGreaterThan(CenserSwing.period(6));
        long seed = CenserSwing.seed(net.minecraft.core.BlockPos.ZERO);
        double most = 0;
        for (int time = 0; time < CenserSwing.period(8) * 2; time++)
            most = Math.max(most, Math.abs(CenserSwing.angle(seed, time, 8, 40)));
        assertThat(Math.toDegrees(most)).isBetween(39.0, 40.0001);
    }
}
