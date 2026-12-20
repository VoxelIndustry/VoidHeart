package net.voxelindustry.voidheart.common.content.beam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BeamResolverTest
{
    private static final EssenceType FIERY = new EssenceType(Identifier.fromNamespaceAndPath("voidheart", "fiery"), "x", null, null);
    private static final EssenceType STILLNESS = new EssenceType(Identifier.fromNamespaceAndPath("voidheart", "stillness"), "x", null, null);

    private static final BlockPos FORGE = new BlockPos(0, 64, 0);

    private FakeView view;

    @BeforeEach
    void setUp()
    {
        // These tests pin down the old forges, which keep their rules; the new frame's are further down
        view = new FakeView(ForgeFrame.OLD);
    }

    @Test
    void resolve_givenItemPillarOnTwoPairTrack_thenUnattunedTwo()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        var pillar = view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.unattuned(2));
        assertThat(resolution.itemSources()).containsExactly(pillar);
        assertThat(resolution.totalPairs()).isEqualTo(2);
        assertThat(resolution.segments()).hasSize(1);
        assertThat(resolution.collectorContributions()).isEmpty();
    }

    @Test
    void resolve_givenFocusWithPillarAndCollectorTracks_thenSumsAttunedBeams()
    {
        var focus = FORGE.north();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(focus, Direction.SOUTH);

        view.track(focus, Direction.NORTH, 2);
        view.emitter(focus, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        var fieryCollector = view.collectorMid(focus, Direction.NORTH, 0, FIERY);

        view.track(focus, Direction.EAST, 2);
        var stillnessCollector = view.collectorEmitter(focus, Direction.EAST, 7, STILLNESS);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result().amount(FIERY)).isGreaterThanOrEqualTo(2);
        assertThat(resolution.result().amount(STILLNESS)).isGreaterThanOrEqualTo(2);
        assertThat(resolution.result().unattuned()).isZero();
        assertThat(resolution.collectorContributions()).containsOnlyKeys(fieryCollector, stillnessCollector);
        assertThat(resolution.totalPairs()).isEqualTo(4);
    }

    @Test
    void resolve_givenFocusWithThreeInputs_thenMergesAllBeams()
    {
        var focus = FORGE.north();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(focus, Direction.SOUTH);

        view.track(focus, Direction.NORTH, 1);
        view.emitter(focus, Direction.NORTH, 4, BeamNodeKind.PILLAR);

        view.track(focus, Direction.EAST, 1);
        view.collectorEmitter(focus, Direction.EAST, 4, FIERY);

        view.track(focus, Direction.WEST, 1);
        view.collectorEmitter(focus, Direction.WEST, 4, STILLNESS);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result().unattuned()).isEqualTo(1);
        assertThat(resolution.result().amount(FIERY)).isEqualTo(1);
        assertThat(resolution.result().amount(STILLNESS)).isEqualTo(1);
        assertThat(resolution.collectorContributions()).hasSize(2);
    }

    @Test
    void resolve_givenTwoMidTrackCollectors_thenNearestToEndpointWins()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 3);
        view.emitter(FORGE, Direction.NORTH, 10, BeamNodeKind.PILLAR);
        var nearest = view.collectorMid(FORGE, Direction.NORTH, 0, FIERY);
        view.collectorMid(FORGE, Direction.NORTH, 2, STILLNESS);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.of(FIERY, 3));
        assertThat(resolution.collectorContributions()).containsOnlyKeys(nearest);
        assertThat(resolution.collectorContributions().get(nearest)).isEqualTo(3);
        assertThat(resolution.segments()).hasSize(2);
        assertThat(resolution.segments().get(1).composition()).isEqualTo(BeamComposition.of(FIERY, 3));
    }

    @Test
    void resolve_givenConduitsBothDirections_thenConduitBothDirection()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.emitter(FORGE, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        view.kinds.put(FORGE.below().south(), BeamNodeKind.CONDUIT);

        assertError(FormationError.CONDUIT_BOTH_DIRECTION);
    }

    @Test
    void resolve_givenNoConduitAroundForge_thenNoMonolithAround()
    {
        view.kinds.put(FORGE, BeamNodeKind.FORGE);
        view.axes.put(FORGE, Direction.Axis.Z);

        assertError(FormationError.NO_MONOLITH_AROUND);
    }

    @Test
    void resolve_givenCollectorAbovePillar_thenRetunesTheWholeTrack()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var pillar = view.emitter(FORGE, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        collector(pillar.above(), FIERY);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.of(FIERY, 1));
        assertThat(resolution.collectorContributions()).containsOnlyKeys(pillar.above());
        assertThat(resolution.segments()).hasSize(1);
    }

    @Test
    void resolve_givenCollectorAnywhereInsideTheTrack_thenRetunesWithIt()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        // Beside the beam, down among the conduits, over the beam and on a monolith
        for (var spot : new BlockPos[]{view.at(FORGE, Direction.NORTH, 2, 1, 0), view.at(FORGE, Direction.NORTH, 1, -2, -1),
                view.at(FORGE, Direction.NORTH, 4, 0, 2), view.at(FORGE, Direction.NORTH, 6, 2, 3)})
        {
            collector(spot, STILLNESS);

            var resolution = BeamResolver.resolve(view, FORGE);

            assertThat(resolution.error()).as("collector at %s", spot).isEmpty();
            assertThat(resolution.result()).as("collector at %s", spot).isEqualTo(BeamComposition.of(STILLNESS, 2));
            assertThat(resolution.collectorContributions()).as("collector at %s", spot).containsOnlyKeys(spot);
            view.kinds.remove(spot);
        }
    }

    @Test
    void resolve_givenCollectorOneBehindThePillar_thenRetunesWithIt()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.emitter(FORGE, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        var behind = view.at(FORGE, Direction.NORTH, 5, -1, 1);
        collector(behind, FIERY);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.of(FIERY, 1));
        assertThat(resolution.collectorContributions()).containsOnlyKeys(behind);
    }

    @Test
    void resolve_givenCollectorBesideAnEmittingCollector_thenTheEmitterKeepsTheBeam()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var emitter = view.collectorEmitter(FORGE, Direction.NORTH, 4, FIERY);
        // With no item source the resolution fails, but keeps the track it walked. Over the emitter and one past it, both farther from the forge than the emitter
        collector(view.at(FORGE, Direction.NORTH, 4, 0, 3), STILLNESS);
        collector(view.at(FORGE, Direction.NORTH, 5, 1, 1), STILLNESS);

        var track = BeamResolver.resolve(view, FORGE).tracks().getFirst();

        assertThat(track.collector()).isEqualTo(emitter);
    }

    @Test
    void resolve_givenCollectorOutOfReach_thenBeamStaysUntuned()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.emitter(FORGE, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        // Two behind the pillar, three to the side and two over the monoliths
        collector(view.at(FORGE, Direction.NORTH, 6, 0, 0), FIERY);
        collector(view.at(FORGE, Direction.NORTH, 2, 3, 0), FIERY);
        collector(view.at(FORGE, Direction.NORTH, 3, 0, 4), FIERY);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.unattuned(1));
        assertThat(resolution.collectorContributions()).isEmpty();
    }

    @Test
    void resolve_givenCollectorInTheBeamsPath_thenItIsLeftOut()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.emitter(FORGE, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        collector(view.at(FORGE, Direction.NORTH, 2, 0, 0), FIERY);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.unattuned(1));
    }

    @Test
    void resolve_givenCollectorOverAConduitMidTrack_thenRetunesRatherThanEndingTheTrack()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        var overConduit = view.at(FORGE, Direction.NORTH, 4, 0, 1);
        collector(overConduit, FIERY);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.of(FIERY, 2));
        assertThat(resolution.totalPairs()).isEqualTo(2);
    }

    private void collector(BlockPos pos, EssenceType aspect)
    {
        view.kinds.put(pos, BeamNodeKind.COLLECTOR);
        view.aspects.put(pos, aspect);
    }

    @Test
    void resolve_givenTwoItemPillars_thenMultipleItemSources()
    {
        var focus = FORGE.north();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(focus, Direction.SOUTH);

        view.track(focus, Direction.NORTH, 1);
        view.emitter(focus, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        view.track(focus, Direction.EAST, 1);
        view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);

        assertError(FormationError.MULTIPLE_ITEM_SOURCES);
    }

    @Test
    void resolve_givenOnlyCollectors_thenNoItemSource()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.collectorEmitter(FORGE, Direction.NORTH, 4, FIERY);

        assertError(FormationError.NO_ITEM_SOURCE);
    }

    @Test
    void resolve_givenPillarOnePastItsSlot_thenTooFarAndMarksTheSlot()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var pillar = view.emitter(FORGE, Direction.NORTH, 5, BeamNodeKind.PILLAR);

        var fault = assertFault(FormationError.END_TOO_FAR);
        assertThat(fault.at()).isEqualTo(pillar);
        assertThat(fault.expected()).isEqualTo(FORGE.north(4));
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.PILLAR);
    }

    @Test
    void resolve_givenFocusFacingWrongWay_thenInvalidFocusOrientation()
    {
        var focus = FORGE.north();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(focus, Direction.NORTH);

        assertError(FormationError.INVALID_FOCUS_ORIENTATION);
    }

    @Test
    void resolve_givenFociRing_thenBeamLoopAndTerminates()
    {
        var a = FORGE.north();
        var g = a.east(4);
        var e1 = g.north();
        var d = e1.west(4);

        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(a, Direction.SOUTH);

        view.track(a, Direction.EAST, 1);
        view.focus(g, Direction.WEST);

        view.track(g, Direction.NORTH, 0);
        view.focus(e1, Direction.SOUTH);

        view.track(e1, Direction.WEST, 1);
        view.focus(d, Direction.EAST);

        view.track(d, Direction.SOUTH, 0);

        assertError(FormationError.BEAM_LOOP);
    }

    @Test
    void resolve_givenMissingMonolith_thenTooFewMonolithAtIt()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        var missing = view.at(FORGE, Direction.NORTH, 6, 2, 1);
        view.kinds.remove(missing);

        var fault = assertFault(FormationError.TOO_FEW_MONOLITH);
        assertThat(fault.at()).isEqualTo(missing);
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.MONOLITH);
    }

    @Test
    void tracks_givenFocusWithPillarAndCollectorBranches_thenOffersSlotsOnlyWhereACollectorWouldTuneItsOwnBeam()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.WEST, 2);
        view.emitter(focus, Direction.WEST, 7, BeamNodeKind.PILLAR);
        view.track(focus, Direction.EAST, 2);
        var fiery = view.collectorEmitter(focus, Direction.EAST, 7, FIERY);

        var tracks = BeamResolver.resolve(view, FORGE).tracks();

        assertThat(tracks).hasSize(3);
        var main = tracks.stream().filter(track -> track.origin().equals(FORGE)).findFirst().orElseThrow();
        var west = tracks.stream().filter(track -> track.direction() == Direction.WEST).findFirst().orElseThrow();
        var east = tracks.stream().filter(track -> track.direction() == Direction.EAST).findFirst().orElseThrow();
        // Over the forge's own track a collector would retune the joined beam whole
        assertThat(main.collectorSlots()).isEmpty();
        assertThat(west.collectorSlots()).containsExactly(focus.west(3).above(3), focus.west(6).above(3));
        assertThat(east.collector()).isEqualTo(fiery);
        assertThat(east.collectorSlots()).isEmpty();
        assertThat(west.relaySpots()).isEmpty();
        assertThat(east.relaySpots()).first().isEqualTo(fiery.above());
    }

    @Test
    void relaySpots_givenCollectorOverAPair_thenStartsOnTheMonolithsFlankingIt()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        var collector = view.collectorMid(FORGE, Direction.NORTH, 1, STILLNESS);

        var track = BeamResolver.resolve(view, FORGE).tracks().getFirst();

        assertThat(track.relaySpots()).startsWith(collector.east(2), collector.west(2));
    }

    @Test
    void resolve_givenFocusBranchWithNothingAtItsEnd_thenLeavesItUnused()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);
        // A branch with conduits and monoliths but no pillar, focus or collector at its end
        view.track(focus, Direction.WEST, 2);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.unattuned(2));
        assertThat(resolution.totalPairs()).isEqualTo(2);
        assertThat(resolution.collectorContributions()).isEmpty();
        assertThat(resolution.tracks()).extracting(BeamTrack::direction).containsExactlyInAnyOrder(Direction.EAST, Direction.NORTH);
    }

    @Test
    void resolve_givenFocusBranchEmitterOffItsPairs_thenTooFarOnThatBranch()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);
        view.track(focus, Direction.WEST, 1);
        var collector = view.collectorEmitter(focus, Direction.WEST, 5, FIERY);

        var fault = assertFault(FormationError.END_TOO_FAR);
        assertThat(fault.at()).isEqualTo(collector);
        assertThat(fault.expected()).isEqualTo(focus.west(4).above());
        assertThat(fault.track()).isEqualTo(Direction.WEST);
        // A fault ends only its own branch, so the east one and the forge's own track are still walked for the slot hints
        assertThat(BeamResolver.resolve(view, FORGE).tracks()).extracting(BeamTrack::direction).containsExactly(Direction.EAST, Direction.NORTH);
    }

    @Test
    void resolve_givenBothFocusBranchesOffTheirSlots_thenReportsEachInInputOrder()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        var east = view.emitter(focus, Direction.EAST, 5, BeamNodeKind.PILLAR);
        view.track(focus, Direction.WEST, 1);
        var west = view.collectorEmitter(focus, Direction.WEST, 5, FIERY);

        var faults = BeamResolver.resolve(view, FORGE).faults();

        assertThat(faults).extracting(FormationFault::error).containsExactly(FormationError.END_TOO_FAR, FormationError.END_TOO_FAR);
        assertThat(faults).extracting(FormationFault::at).containsExactly(east, west);
        assertThat(faults).extracting(FormationFault::track).containsExactly(Direction.EAST, Direction.WEST);
    }

    @Test
    void resolve_givenTwoColumnBlocksMissing_thenAFaultForEach()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        var low = FORGE.north(3).east(2);
        var high = FORGE.north(6).west(2).above(2);
        view.kinds.remove(low);
        view.kinds.remove(high);

        var faults = BeamResolver.resolve(view, FORGE).faults();

        assertThat(faults).extracting(FormationFault::at).containsExactly(low, high);
        assertThat(faults).extracting(FormationFault::error).containsOnly(FormationError.TOO_FEW_MONOLITH);
    }

    @Test
    void resolve_givenAPairsMiddleConduitMissing_thenOneFaultForIt()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.emitter(FORGE, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        var middle = FORGE.north(3).below();
        view.kinds.remove(middle);

        // It is both the track's line and the pair's row, and is only told once
        var faults = BeamResolver.resolve(view, FORGE).faults();

        assertThat(faults).hasSize(1);
        assertThat(faults.getFirst().at()).isEqualTo(middle);
        assertThat(faults.getFirst().error()).isEqualTo(FormationError.CONDUIT_MISSING);
    }

    @Test
    void resolve_givenFocusOffItsSlot_thenItsBranchesAreStillLookedOver()
    {
        var focus = FORGE.north(5);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.kinds.put(FORGE.north(4).below(), BeamNodeKind.CONDUIT);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        var east = view.emitter(focus, Direction.EAST, 5, BeamNodeKind.PILLAR);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.faults()).extracting(FormationFault::error).containsExactly(FormationError.END_TOO_FAR, FormationError.END_TOO_FAR);
        assertThat(resolution.faults()).extracting(FormationFault::at).containsExactly(focus, east);
        assertThat(resolution.foci()).containsExactly(new BeamResolution.Focus(focus, Direction.SOUTH));
    }

    @Test
    void resolve_givenFocusBesideItsSlot_thenItsBranchesAreStillLookedOver()
    {
        var focus = FORGE.north(4).west();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.WEST, 1);
        var west = view.emitter(focus, Direction.WEST, 5, BeamNodeKind.PILLAR);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.faults()).extracting(FormationFault::error).containsExactly(FormationError.END_BESIDE, FormationError.END_TOO_FAR);
        assertThat(resolution.faults()).extracting(FormationFault::at).containsExactly(focus, west);
        assertThat(resolution.foci()).containsExactly(new BeamResolution.Focus(focus, Direction.SOUTH));
    }

    @Test
    void resolve_givenTrackEndingBesideAFocusAnotherTrackEnds_thenOnlyTheNearMiss()
    {
        // The first focus's north input leads nowhere, and its near miss is the focus its east input reaches through a third
        var first = FORGE.north(4);
        var third = first.east();
        var second = third.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(first, Direction.SOUTH);
        view.track(first, Direction.NORTH, 1);
        view.track(first, Direction.EAST, 0);
        view.focus(third, Direction.WEST);
        view.track(third, Direction.NORTH, 1);
        view.focus(second, Direction.SOUTH);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.faults()).extracting(FormationFault::error).containsExactly(FormationError.END_BESIDE);
        assertThat(resolution.faults()).extracting(FormationFault::at).containsExactly(second);
        assertThat(resolution.foci()).extracting(BeamResolution.Focus::pos).containsExactlyInAnyOrder(first, third, second);
    }

    @Test
    void resolve_givenStructureFaultAndNoItemSource_thenOnlyTheStructureFault()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.collectorEmitter(FORGE, Direction.NORTH, 4, FIERY);
        var column = FORGE.north(3).east(2).above();
        view.kinds.remove(column);

        var faults = BeamResolver.resolve(view, FORGE).faults();

        assertThat(faults).extracting(FormationFault::at).containsExactly(column);
    }

    @Test
    void resolve_givenFocusWithAnInputLeadingNowhere_thenValidAndKeepsItIdle()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);
        view.track(focus, Direction.WEST, 0);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.isValid()).isTrue();
        assertThat(resolution.foci()).containsExactly(new BeamResolution.Focus(focus, Direction.SOUTH));
        assertThat(resolution.idleInputs()).containsExactly(new BeamResolution.Input(focus, Direction.WEST));
    }

    @Test
    void resolve_givenFocusWithASoundAndAnIdleInput_thenKeepsEachLegAndHowItEnds()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        var pillar = view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);
        view.track(focus, Direction.WEST, 0);

        var legs = BeamResolver.resolve(view, FORGE).legs();

        assertThat(legs).containsExactly(
                new BeamResolution.Leg(focus, Direction.EAST, 4, BeamResolution.LegEnd.SOUND, pillar),
                new BeamResolution.Leg(focus, Direction.WEST, 1, BeamResolution.LegEnd.IDLE, null),
                new BeamResolution.Leg(FORGE, Direction.NORTH, 4, BeamResolution.LegEnd.SOUND, focus));
    }

    @Test
    void resolve_givenPillarsOffTheirSlots_thenTheirLegsEndBrokenWhereTheyStand()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var pillar = view.emitter(FORGE, Direction.NORTH, 4, BeamNodeKind.PILLAR).north().east();
        view.kinds.remove(FORGE.north(4));
        view.kinds.put(pillar, BeamNodeKind.PILLAR);

        var legs = BeamResolver.resolve(view, FORGE).legs();

        // One past its slot and one aside, a near miss, out as far as it stands
        assertThat(legs).containsExactly(new BeamResolution.Leg(FORGE, Direction.NORTH, 5, BeamResolution.LegEnd.BROKEN, pillar));
    }

    @Test
    void resolve_givenEveryColumnOfALongTrackMissing_thenKeepsAtMostTheCap()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 10);
        view.emitter(FORGE, Direction.NORTH, 31, BeamNodeKind.PILLAR);
        view.kinds.entrySet().removeIf(entry -> entry.getValue() == ForgeFrame.OLD.column() && entry.getKey().getZ() < 0);

        var faults = BeamResolver.resolve(view, FORGE).faults();

        assertThat(faults).hasSize(BeamResolver.MAX_FAULTS);
        assertThat(faults.getFirst().at()).isEqualTo(FORGE.north(3).west(2));
    }

    @Test
    void resolve_givenForgeTrackWithNothingAtItsEnd_thenLeadsNowhereAndMarksTheSlot()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);

        var fault = assertFault(FormationError.TRACK_LEADS_NOWHERE);
        assertThat(fault.at()).isEqualTo(FORGE.north(4));
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.PILLAR);
    }

    @Test
    void resolve_givenNoConduitUnderTheForgesFrontOrBack_thenNoTrack()
    {
        view.forge(FORGE);

        var fault = assertFault(FormationError.NO_TRACK);
        assertThat(fault.at()).isEqualTo(FORGE.below().north());
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.CONDUIT);
    }

    @Test
    void resolve_givenConduitMissingFromTheLine_thenConduitMissingAtIt()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        var missing = view.at(FORGE, Direction.NORTH, 5, 0, -1);
        view.kinds.remove(missing);

        var fault = assertFault(FormationError.CONDUIT_MISSING);
        assertThat(fault.at()).isEqualTo(missing);
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.CONDUIT);
    }

    @Test
    void resolve_givenNothingAtTheEndAndAConduitMissingMidway_thenTheSlotStaysPastTheLastPair()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.kinds.remove(view.at(FORGE, Direction.NORTH, 2, 0, -1));

        var fault = assertFault(FormationError.TRACK_LEADS_NOWHERE);
        assertThat(fault.at()).isEqualTo(FORGE.north(7));
    }

    @Test
    void resolve_givenPillarBesideItsSlot_thenBesideAndMarksTheSlot()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var pillar = view.emitter(FORGE, Direction.NORTH, 5, BeamNodeKind.PILLAR).relative(Direction.EAST);
        view.kinds.remove(FORGE.north(5));
        view.kinds.put(pillar, BeamNodeKind.PILLAR);

        var fault = assertFault(FormationError.END_BESIDE);
        assertThat(fault.at()).isEqualTo(pillar);
        assertThat(fault.expected()).isEqualTo(FORGE.north(4));
    }

    @Test
    void resolve_givenPillarOverItsSlot_thenTooHigh()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var pillar = FORGE.north(4).above();
        view.kinds.put(pillar, BeamNodeKind.PILLAR);

        var fault = assertFault(FormationError.END_TOO_HIGH);
        assertThat(fault.at()).isEqualTo(pillar);
        assertThat(fault.expected()).isEqualTo(FORGE.north(4));
    }

    @Test
    void resolve_givenFocusBesideItsSlot_thenBesideNamingTheFocus()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var focus = FORGE.north(4).west();
        view.focus(focus, Direction.SOUTH);

        var fault = assertFault(FormationError.END_BESIDE);
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.FOCUS);
        assertThat(fault.track()).isEqualTo(Direction.NORTH);
    }

    @Test
    void resolve_givenPillarPastTheLongestTrack_thenTooFar()
    {
        view.forge(FORGE);
        var pairs = ForgeFrame.OLD.maxTrackPairs();
        view.track(FORGE, Direction.NORTH, pairs);
        var pillar = FORGE.north(ForgeFrame.OLD.maxTrackLength() + 1);
        view.kinds.put(pillar, BeamNodeKind.PILLAR);

        var fault = assertFault(FormationError.END_TOO_FAR);
        assertThat(fault.at()).isEqualTo(pillar);
        assertThat(fault.expected()).isEqualTo(FORGE.north(3 * pairs + 1));
    }

    @Test
    void resolve_givenCollectorOverAGapOffTheSlots_thenCollectorOverGapAtTheGap()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        collector(view.at(FORGE, Direction.NORTH, 5, 0, 1), FIERY);
        var gap = view.at(FORGE, Direction.NORTH, 5, 0, -1);
        view.kinds.remove(gap);

        var fault = assertFault(FormationError.COLLECTOR_OVER_GAP);
        assertThat(fault.at()).isEqualTo(gap);
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.CONDUIT);
    }

    @Test
    void resolve_givenCollectorOverAGapOnASlot_thenCollectorOverGapRatherThanNoItemSource()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        collector(view.at(FORGE, Direction.NORTH, 4, 0, 1), FIERY);
        var gap = view.at(FORGE, Direction.NORTH, 4, 0, -1);
        view.kinds.remove(gap);

        var fault = assertFault(FormationError.COLLECTOR_OVER_GAP);
        assertThat(fault.at()).isEqualTo(gap);
    }

    @Test
    void resolve_givenCollectorEndingATrackOverAConduit_thenCollectorOverConduit()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        collector(view.at(FORGE, Direction.NORTH, 4, 0, 1), FIERY);
        var under = view.at(FORGE, Direction.NORTH, 4, 0, -1);
        view.kinds.put(under, BeamNodeKind.CONDUIT);

        var fault = assertFault(FormationError.COLLECTOR_OVER_CONDUIT);
        assertThat(fault.at()).isEqualTo(under);
    }

    @Test
    void resolve_givenFocusBranchWithAPairAndItsPillarBeside_thenBesideRatherThanUnused()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);
        view.track(focus, Direction.WEST, 1);
        var astray = focus.west(4).north();
        view.kinds.put(astray, BeamNodeKind.PILLAR);

        var fault = assertFault(FormationError.END_BESIDE);
        assertThat(fault.at()).isEqualTo(astray);
        assertThat(fault.expected()).isEqualTo(focus.west(4));
    }

    @Test
    void resolve_givenFocusInputWithNoPairAndAPillarBesideIt_thenLeavesItUnused()
    {
        var focus = FORGE.north(4);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);
        // A single conduit under the west input, as a track crossing there lays, with a pillar standing near it
        view.track(focus, Direction.WEST, 0);
        view.kinds.put(focus.west().north(), BeamNodeKind.PILLAR);

        assertThat(BeamResolver.resolve(view, FORGE).error()).isEmpty();
    }

    @Test
    void resolve_givenTwoPillarsOnAnOldForge_thenMarksTheSecond()
    {
        var focus = FORGE.north();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.NORTH, 1);
        view.emitter(focus, Direction.NORTH, 4, BeamNodeKind.PILLAR);
        view.track(focus, Direction.EAST, 1);
        var second = view.emitter(focus, Direction.EAST, 4, BeamNodeKind.PILLAR);

        assertThat(assertFault(FormationError.MULTIPLE_ITEM_SOURCES).at()).isEqualTo(second);
    }

    @Test
    void codec_givenAPlacedFault_thenRoundTrips()
    {
        var fault = FormationFault.moved(FormationError.END_BESIDE, FORGE.north(4).east(), FORGE.north(4), BeamNodeKind.FOCUS, Direction.NORTH);

        var encoded = FormationFault.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, fault).getOrThrow();

        assertThat(FormationFault.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow()).isEqualTo(fault);
    }

    @Test
    void codec_givenAnErrorNoLongerKnown_thenFails()
    {
        var json = com.google.gson.JsonParser.parseString("{\"error\": \"NO_PILLAR_AT_END\"}");

        assertThat(FormationFault.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).result()).isEmpty();
    }

    private void assertError(FormationError expected)
    {
        assertFault(expected);
    }

    private FormationFault assertFault(FormationError expected)
    {
        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.isValid()).isFalse();
        assertThat(resolution.error()).contains(expected);
        return resolution.fault().orElseThrow();
    }

    @Test
    void resolve_givenOldForgeWithConduitColumns_thenTakesThemForMonoliths()
    {
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        view.kinds.replaceAll((pos, kind) -> kind == BeamNodeKind.MONOLITH ? BeamNodeKind.CONDUIT : kind);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.totalPairs()).isEqualTo(2);
    }

    @Test
    void graven_givenPillarOnTwoPairTrack_thenPairsEveryFourBlocks()
    {
        view = new FakeView(ForgeFrame.GRAVEN);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        var pillar = view.emitter(FORGE, Direction.NORTH, 9, BeamNodeKind.PILLAR);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.result()).isEqualTo(BeamComposition.unattuned(2));
        assertThat(resolution.itemSources()).containsExactly(pillar);
        assertThat(resolution.tracks().getFirst().pairTops()).containsExactly(FORGE.north(4).above(3), FORGE.north(8).above(3));
    }

    @Test
    void graven_givenPillarAtTheOldPitchsSlot_thenTooCloseAndMarksTheSlotPastThePair()
    {
        view = new FakeView(ForgeFrame.GRAVEN);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 2);
        view.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);

        var fault = assertFault(FormationError.END_TOO_CLOSE);
        assertThat(fault.expected()).isEqualTo(FORGE.north(9));
    }

    @Test
    void graven_givenPairsLaidAtTheOldPitch_thenWrongPitch()
    {
        var old = new FakeView(ForgeFrame.OLD);
        old.forge(FORGE);
        old.track(FORGE, Direction.NORTH, 2);
        old.emitter(FORGE, Direction.NORTH, 7, BeamNodeKind.PILLAR);
        view = new FakeView(ForgeFrame.GRAVEN);
        old.kinds.forEach((pos, kind) -> view.kinds.put(pos, kind == BeamNodeKind.MONOLITH ? BeamNodeKind.CONDUIT : kind));
        view.axes.putAll(old.axes);

        var fault = assertFault(FormationError.WRONG_PITCH);
        assertThat(fault.at()).isEqualTo(view.at(FORGE, Direction.NORTH, 3, -2, 0));
    }

    @Test
    void graven_givenMonolithColumns_thenMonolithInColumnAtIt()
    {
        view = new FakeView(ForgeFrame.GRAVEN);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        view.emitter(FORGE, Direction.NORTH, 5, BeamNodeKind.PILLAR);
        view.kinds.put(FORGE.north(4).east(2), BeamNodeKind.MONOLITH);

        var fault = assertFault(FormationError.MONOLITH_IN_COLUMN);
        assertThat(fault.at()).isEqualTo(FORGE.north(4).east(2));
        assertThat(fault.subject()).isEqualTo(BeamNodeKind.CONDUIT);
    }

    @Test
    void graven_givenPillarAtEachBranchOfAFocus_thenEachIsAnItemSource()
    {
        view = new FakeView(ForgeFrame.GRAVEN);
        var focus = FORGE.north();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.NORTH, 1);
        var north = view.emitter(focus, Direction.NORTH, 5, BeamNodeKind.PILLAR);
        view.track(focus, Direction.EAST, 1);
        var east = view.emitter(focus, Direction.EAST, 5, BeamNodeKind.PILLAR);
        view.track(focus, Direction.WEST, 2);
        var west = view.emitter(focus, Direction.WEST, 9, BeamNodeKind.PILLAR);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.itemSources()).containsExactlyInAnyOrder(north, east, west);
        assertThat(resolution.totalPairs()).isEqualTo(4);
    }

    /** A pillar can stand right against a focus's input face, on a branch of no pairs, over the one conduit that opens the face. */
    @Test
    void graven_givenPillarRightBehindFocus_thenItIsAnItemSource()
    {
        view = new FakeView(ForgeFrame.GRAVEN);
        var focus = FORGE.north();
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 0);
        view.focus(focus, Direction.SOUTH);
        view.track(focus, Direction.EAST, 1);
        var east = view.emitter(focus, Direction.EAST, 5, BeamNodeKind.PILLAR);
        var behind = view.emitter(focus, Direction.NORTH, 1, BeamNodeKind.PILLAR);
        view.kinds.put(behind.below(), BeamNodeKind.CONDUIT);

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.itemSources()).containsExactlyInAnyOrder(east, behind);
        assertThat(resolution.totalPairs()).isEqualTo(1);
    }

    /**
     * Two tracks crossing in the middle of each other's gaps share the conduit where they meet and the four columns round it, and each still resolves
     * whole. The first focus sends a long branch north; a chain of foci west of it turns back east and crosses that branch six blocks up, the middle of its
     * second gap, six blocks along its own.
     */
    @Test
    void graven_givenTwoTracksCrossingMidGap_thenBothResolve()
    {
        view = new FakeView(ForgeFrame.GRAVEN);
        view.forge(FORGE);
        view.track(FORGE, Direction.NORTH, 1);
        var first = FORGE.north(5);
        view.focus(first, Direction.SOUTH);
        view.track(first, Direction.NORTH, 3);
        var longPillar = view.emitter(first, Direction.NORTH, 13, BeamNodeKind.PILLAR);

        view.track(first, Direction.WEST, 0);
        var a = first.west();
        view.focus(a, Direction.EAST);
        view.track(a, Direction.WEST, 1);
        var b = a.west(5);
        view.focus(b, Direction.EAST);
        view.track(b, Direction.NORTH, 0);
        var c = b.north();
        view.focus(c, Direction.SOUTH);
        view.track(c, Direction.NORTH, 1);
        var d = c.north(5);
        view.focus(d, Direction.SOUTH);
        view.track(d, Direction.EAST, 3);
        var crossingPillar = view.emitter(d, Direction.EAST, 13, BeamNodeKind.PILLAR);

        var crossing = first.north(6).below();
        assertThat(crossing).isEqualTo(d.east(6).below());

        var resolution = BeamResolver.resolve(view, FORGE);

        assertThat(resolution.error()).isEmpty();
        assertThat(resolution.itemSources()).containsExactlyInAnyOrder(longPillar, crossingPillar);
        assertThat(resolution.structureBlocks()).contains(crossing);
        assertThat(resolution.totalPairs()).isEqualTo(9);
    }

    private static class FakeView implements BeamWorldView
    {
        final ForgeFrame frame;
        final Map<BlockPos, BeamNodeKind> kinds = new HashMap<>();
        final Map<BlockPos, EssenceType> aspects = new HashMap<>();
        final Map<BlockPos, Direction> facings = new HashMap<>();
        final Map<BlockPos, Direction.Axis> axes = new HashMap<>();

        FakeView(ForgeFrame frame)
        {
            this.frame = frame;
        }

        BlockPos at(BlockPos origin, Direction d, int f, int r, int y)
        {
            return origin.relative(d, f).relative(d.getClockWise(), r).above(y);
        }

        void forge(BlockPos pos)
        {
            kinds.put(pos, BeamNodeKind.FORGE);
            axes.put(pos, Direction.Axis.Z);
            pair(pos, Direction.NORTH, 0);
            kinds.put(pos.below(), BeamNodeKind.CONDUIT);
        }

        void focus(BlockPos pos, Direction facing)
        {
            kinds.put(pos, BeamNodeKind.FOCUS);
            facings.put(pos, facing);
        }

        void track(BlockPos origin, Direction d, int segments)
        {
            kinds.put(at(origin, d, 1, 0, -1), BeamNodeKind.CONDUIT);
            var pitch = frame.pitch();
            for (var i = 0; i < segments; i++)
            {
                for (var f = pitch * i + 1; f <= pitch * (i + 1); f++)
                    kinds.put(at(origin, d, f, 0, -1), BeamNodeKind.CONDUIT);
                pair(origin, d, pitch * (i + 1));
            }
        }

        BlockPos emitter(BlockPos origin, Direction d, int f, BeamNodeKind kind)
        {
            var pos = at(origin, d, f, 0, 0);
            kinds.put(pos, kind);
            return pos;
        }

        BlockPos collectorEmitter(BlockPos origin, Direction d, int f, EssenceType aspect)
        {
            var pos = at(origin, d, f, 0, 1);
            kinds.put(pos, BeamNodeKind.COLLECTOR);
            aspects.put(pos, aspect);
            return pos;
        }

        BlockPos collectorMid(BlockPos origin, Direction d, int pairIndex, EssenceType aspect)
        {
            var pos = at(origin, d, frame.pitch() * (pairIndex + 1), 0, 3);
            kinds.put(pos, BeamNodeKind.COLLECTOR);
            aspects.put(pos, aspect);
            return pos;
        }

        private void pair(BlockPos origin, Direction d, int f)
        {
            for (var r = -2; r <= 2; r++)
                kinds.put(at(origin, d, f, r, -1), BeamNodeKind.CONDUIT);
            for (var y = 0; y <= 2; y++)
            {
                kinds.put(at(origin, d, f, -2, y), frame.column());
                kinds.put(at(origin, d, f, 2, y), frame.column());
            }
        }

        @Override
        public BeamNodeKind kindAt(BlockPos pos)
        {
            return kinds.getOrDefault(pos, BeamNodeKind.OTHER);
        }

        @Override
        public EssenceType collectorAspect(BlockPos pos)
        {
            return aspects.get(pos);
        }

        @Override
        public Direction focusFacing(BlockPos pos)
        {
            return facings.get(pos);
        }

        @Override
        public Direction.Axis forgeAxis(BlockPos pos)
        {
            return axes.get(pos);
        }

        @Override
        public ForgeFrame forgeFrame(BlockPos pos)
        {
            return frame;
        }
    }
}
