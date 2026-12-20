package net.voxelindustry.voidheart.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution.Leg;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution.LegEnd;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ForgeTraceTest
{
    private static final BlockPos FORGE = new BlockPos(0, 64, 0);
    private static final BlockPos FOCUS = FORGE.north(4);

    private static ForgeTrace.Plan plan(List<Leg> legs, FormationFault... faults)
    {
        return ForgeTrace.plan(BeamResolution.failed(List.of(faults), List.of(), ForgeFrame.OLD, List.of(), List.of(), legs), FORGE);
    }

    private static Leg forgeToFocus()
    {
        return new Leg(FORGE, Direction.NORTH, 4, LegEnd.SOUND, FOCUS);
    }

    @Test
    void plan_givenBranchesPastAFocus_thenTheyLeaveAsTheForgesSparkArrives()
    {
        var east = new Leg(FOCUS, Direction.EAST, 4, LegEnd.SOUND, FOCUS.east(4));
        var west = new Leg(FOCUS, Direction.WEST, 2, LegEnd.IDLE, null);

        // The walk lists a focus's legs before the one reaching it
        var runs = plan(List.of(east, west, forgeToFocus())).runs();

        var arrival = 4 / ForgeTrace.SPEED;
        assertThat(runs.get(2).start()).isZero();
        assertThat(runs.get(0).start()).isCloseTo(arrival, within(1e-4F));
        assertThat(runs.get(1).start()).isCloseTo(arrival, within(1e-4F));
        assertThat(runs.get(1).end()).isEqualTo(LegEnd.IDLE);
    }

    @Test
    void plan_givenAFaultOnWhatEndsASoundLeg_thenItEndsBroken()
    {
        var pillar = FORGE.north(4);
        var leg = new Leg(FORGE, Direction.NORTH, 4, LegEnd.SOUND, pillar);

        var runs = plan(List.of(leg), FormationFault.at(FormationError.MULTIPLE_ITEM_SOURCES, pillar, BeamNodeKind.PILLAR)).runs();

        assertThat(runs.getFirst().end()).isEqualTo(LegEnd.BROKEN);
    }

    @Test
    void plan_givenAColumnMissingAlongALeg_thenItSputtersAsTheSparkPasses()
    {
        var column = FORGE.north(3).east(2).above();
        var leg = new Leg(FORGE, Direction.NORTH, 7, LegEnd.SOUND, FORGE.north(7));

        var marks = plan(List.of(leg), FormationFault.at(FormationError.TOO_FEW_MONOLITH, column, BeamNodeKind.MONOLITH)).marks();

        assertThat(marks).hasSize(1);
        assertThat(marks.getFirst().flare()).isFalse();
        assertThat(marks.getFirst().time()).isCloseTo(3 / ForgeTrace.SPEED, within(1e-4F));
    }

    @Test
    void plan_givenAFaultNoLegReaches_thenItFlaresAtOnce()
    {
        var front = FORGE.north().below();

        var marks = plan(List.of(), FormationFault.at(FormationError.NO_TRACK, front, BeamNodeKind.CONDUIT)).marks();

        assertThat(marks).containsExactly(new ForgeTrace.Mark(front, 0, true));
    }

    @Test
    void plan_givenABrokenLegsEnd_thenItIsNoMarkOfItsOwn()
    {
        var pillar = FORGE.north(5);
        var leg = new Leg(FORGE, Direction.NORTH, 5, LegEnd.BROKEN, pillar);

        var plan = plan(List.of(leg), FormationFault.moved(FormationError.END_TOO_FAR, pillar, FORGE.north(4), BeamNodeKind.PILLAR, Direction.NORTH));

        assertThat(plan.marks()).isEmpty();
        assertThat(plan.runs().getFirst().end()).isEqualTo(LegEnd.BROKEN);
    }

    @Test
    void plan_givenALongBuild_thenThePulseOutlastsItsLastEnd()
    {
        var east = new Leg(FOCUS, Direction.EAST, 31, LegEnd.SOUND, FOCUS.east(31));

        var plan = plan(List.of(east, forgeToFocus()));

        var last = plan.runs().getFirst().arrival();
        assertThat(plan.period()).isGreaterThanOrEqualTo((int) Math.ceil(last) + ForgeTrace.END_TICKS + ForgeTrace.PAUSE_TICKS);
        assertThat(plan(List.of(forgeToFocus())).period()).isEqualTo(ForgeTrace.MIN_PERIOD);
    }
}
