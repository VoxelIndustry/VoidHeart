package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody.Stage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.abomination.AbominationPart.*;
import static org.assertj.core.api.Assertions.assertThat;

class LineRunTest
{
    private static final BlockPos DRUM = new BlockPos(0, 3, 0);

    /** Rail laid from the drum eastward, with stations at places along it. */
    private static final class Laid implements LinePath.Rails
    {
        final Map<BlockPos, LinePath.Length> lengths = new HashMap<>();

        Laid straight(int cells, Map<Integer, Station> stations)
        {
            for (int i = 1; i < cells; i++)
            {
                var pos = DRUM.east(i);
                var station = stations.get(i);
                lengths.put(pos, new LinePath.Length(Direction.EAST, Direction.WEST, station, station == null ? null : pos.below(3)));
            }
            return this;
        }

        @Override
        public LinePath.Length at(BlockPos pos)
        {
            return lengths.get(pos);
        }

        @Override
        public boolean isLoaded(BlockPos pos)
        {
            return true;
        }

        LinePath path()
        {
            return LinePath.walk(this, DRUM, Direction.EAST);
        }
    }

    private static final class Fed implements LineRun.Works
    {
        final List<HungBody> fired = new ArrayList<>();
        /** What each station's arms have moulds for, by the station's place, any at all where nothing is said. */
        final Map<Integer, Set<AbominationPart>> moulds = new HashMap<>();
        boolean dry, full, leaving, uncultured, unarmed;

        Fed moulds(int cell, AbominationPart... parts)
        {
            moulds.put(cell, Set.of(parts));
            return this;
        }

        @Override
        public boolean moulded(LinePath.Stop arms, AbominationDesign design, AbominationPart part)
        {
            return !moulds.containsKey(arms.cell()) || moulds.get(arms.cell()).contains(part);
        }

        @Override
        public boolean cultured(LinePath.Stop vat, AbominationDesign design)
        {
            return !uncultured;
        }

        @Override
        public boolean pays(LinePath.Stop stop, HungBody body)
        {
            return !dry && !(full && stop.station() == Station.KILN && body.worked() == 0) && !(unarmed && stop.station() == Station.ARMOURY);
        }

        @Override
        public HeldArms arm(LinePath.Stop armoury)
        {
            return HeldArms.NONE;
        }

        @Override
        public boolean takes(LinePath.Stop stop)
        {
            return !leaving || stop.station() != Station.KILN;
        }

        @Override
        public void fired(LinePath.Stop kiln, HungBody body)
        {
            fired.add(body);
        }
    }

    private static AbominationDesign design(FrameSize size, AbominationPart... parts)
    {
        return new AbominationDesign(size, FrameForm.FLESH, BloodTier.QUICKENED, List.of(parts), Set.of(), Calling.GUARDIAN, 11);
    }

    private static final Map<Integer, Station> ONE_OF_EACH = Map.of(5, Station.PRESS, 10, Station.VAT, 15, Station.ARMS, 20, Station.KILN);

    private static void neverCrowded(LinePath path, LineRun run)
    {
        var places = run.bodies().stream().sorted((a, b) -> path.place(b.at()) - path.place(a.at())).toList();
        for (int i = 1; i < places.size(); i++)
            assertThat(path.place(places.get(i - 1).at()) - path.place(places.get(i).at())).isGreaterThanOrEqualTo(Math.max(places.get(i).room(), places.get(i - 1).room()));
    }

    /** Beats until so many have been fired, the drum bringing out hooks whenever there is room. */
    private static int beatsFor(LinePath path, AbominationDesign design, int count)
    {
        var run = new LineRun();
        var fed = new Fed();
        for (int beat = 1; beat < 20_000; beat++)
        {
            run.beat(path, fed);
            run.start(path, design, Stage.HOOKS);
            neverCrowded(path, run);
            if (fed.fired.size() >= count)
                return beat;
        }
        throw new AssertionError("Only " + fed.fired.size() + " came out");
    }

    @Test
    void theChainFollowsCornersToTheKiln()
    {
        var laid = new Laid().straight(6, Map.of());
        var corner = DRUM.east(6);
        laid.lengths.put(corner, new LinePath.Length(Direction.WEST, Direction.SOUTH, null, null));
        laid.lengths.put(corner.south(), new LinePath.Length(Direction.NORTH, Direction.SOUTH, null, null));
        laid.lengths.put(corner.south(2), new LinePath.Length(Direction.NORTH, Direction.SOUTH, Station.KILN, corner.south(2).below(3)));
        laid.lengths.put(corner.south(3), new LinePath.Length(Direction.NORTH, Direction.SOUTH, null, null));
        var path = laid.path();
        assertThat(path.cells()).hasSize(9).last().isEqualTo(corner.south(2));
        assertThat(path.way(5)).isEqualTo(Direction.EAST);
        assertThat(path.way(6)).isEqualTo(Direction.SOUTH);
        assertThat(path.stops()).singleElement().satisfies(stop -> assertThat(stop.cell()).isEqualTo(8));
        assertThat(path.stopAtFoot(corner.south(2).below(3))).isNotNull();
    }

    @Test
    void aRingOfRailEndsWhereItBegan()
    {
        var laid = new Laid().straight(3, Map.of());
        laid.lengths.put(DRUM.east(3), new LinePath.Length(Direction.WEST, Direction.SOUTH, null, null));
        laid.lengths.put(DRUM.east(3).south(), new LinePath.Length(Direction.NORTH, Direction.WEST, null, null));
        laid.lengths.put(DRUM.east(2).south(), new LinePath.Length(Direction.EAST, Direction.NORTH, null, null));
        assertThat(laid.path().cells()).hasSize(6);
    }

    @Test
    void aLineSaysWhatItLacks()
    {
        var fed = new Fed();
        var plain = hooks(design(FrameSize.MEDIUM));
        var armed = hooks(design(FrameSize.MEDIUM, CLAWS));
        assertThat(new Laid().straight(22, ONE_OF_EACH).path().unmet(armed, 0, fed)).isNull();
        var armless = new Laid().straight(22, Map.of(5, Station.PRESS, 10, Station.VAT, 20, Station.KILN)).path();
        assertThat(armless.unmet(plain, 0, fed)).isNull();
        assertThat(armless.unmet(armed, 0, fed).needs()).isEqualTo(Station.ARMS);
        assertThat(new Laid().straight(22, Map.of(5, Station.VAT, 10, Station.PRESS, 20, Station.KILN)).path().unmet(plain, 0, fed).needs()).isEqualTo(Station.VAT);
        fed.uncultured = true;
        assertThat(new Laid().straight(22, ONE_OF_EACH).path().unmet(armed, 0, fed).needs()).isEqualTo(Station.VAT);
    }

    private static HungBody hooks(AbominationDesign design)
    {
        return new HungBody(0, design, Stage.HOOKS, 0, DRUM.east(), DRUM, 0);
    }

    private static final Map<Integer, Station> TWO_ARMS = Map.of(5, Station.PRESS, 10, Station.VAT, 15, Station.ARMS, 20, Station.ARMS, 25, Station.KILN);

    @Test
    void partsAreSewnOnInTheOrderTheArmsHaveMouldsForThem()
    {
        var path = new Laid().straight(27, TWO_ARMS).path();
        var fed = new Fed().moulds(15, HORNS, POUCH).moulds(20, CLAWS, HORNS);
        var design = design(FrameSize.MEDIUM, CLAWS, SPINES, HORNS, POUCH);
        assertThat(path.ordered(design, fed).parts()).containsExactly(HORNS, POUCH, CLAWS, SPINES);
        assertThat(path.unmet(hooks(path.ordered(design, fed)), 0, fed)).satisfies(stuck ->
        {
            assertThat(stuck.needs()).isEqualTo(Station.ARMS);
            assertThat(stuck.design().parts().get(stuck.parts())).isEqualTo(SPINES);
        });
        assertThat(path.ordered(design, new Fed())).isSameAs(design);
    }

    @Test
    void armsWithOutTheMouldLetABodyGoOnToThoseThatHaveIt()
    {
        var path = new Laid().straight(27, TWO_ARMS).path();
        var fed = new Fed().moulds(15, HORNS, POUCH).moulds(20, CLAWS);
        var design = path.ordered(design(FrameSize.MEDIUM, CLAWS, HORNS, POUCH), fed);
        assertThat(fired(path, design, fed)).containsOnly(design);
    }

    private static List<AbominationDesign> fired(LinePath path, AbominationDesign design, Fed fed)
    {
        var run = new LineRun();
        for (int beat = 0; beat < 2_000; beat++)
        {
            run.beat(path, fed);
            run.start(path, design, Stage.HOOKS);
            neverCrowded(path, run);
        }
        assertThat(fed.fired).hasSizeGreaterThan(10);
        return fed.fired.stream().map(HungBody::design).toList();
    }

    @Test
    void aBodyNeverPassesUpTheOnlyMouldsForWhatItLacks()
    {
        // The second arms could give it its claws, and only the first its horns
        var path = new Laid().straight(27, TWO_ARMS).path();
        var fed = new Fed().moulds(15, CLAWS, HORNS).moulds(20, CLAWS);
        assertThat(fired(path, design(FrameSize.MEDIUM, CLAWS, HORNS), fed)).isNotEmpty();
    }

    @Test
    void aBodyWhoseMouldWasTakenAwayWaitsForItWhereItIs()
    {
        var path = new Laid().straight(22, ONE_OF_EACH).path();
        var run = new LineRun();
        var fed = new Fed();
        run.start(path, design(FrameSize.MEDIUM, CLAWS), Stage.BLED);
        fed.moulds(15);
        for (int beat = 0; beat < 60; beat++)
            run.beat(path, fed);
        assertThat(run.at(path.cells().get(15))).isNotNull();
        fed.moulds(15, CLAWS);
        for (int beat = 0; beat < 80; beat++)
            run.beat(path, fed);
        assertThat(fed.fired).hasSize(1);
    }

    @Test
    void aMediumBodyWithFourPartsComesOutEveryEightySeconds()
    {
        var path = new Laid().straight(22, ONE_OF_EACH).path();
        var design = design(FrameSize.MEDIUM, CLAWS, HORNS, SPINES, POUCH);
        int first = beatsFor(path, design, 1);
        int eleventh = beatsFor(path, design, 11);
        assertThat((eleventh - first) / 10.0).isBetween(80.0, 84.0);
    }

    @Test
    void aSecondPairOfArmsHalvesTheWait()
    {
        var one = new Laid().straight(26, ONE_OF_EACH).path();
        var two = new Laid().straight(27, Map.of(5, Station.PRESS, 10, Station.VAT, 15, Station.ARMS, 20, Station.ARMS, 25, Station.KILN)).path();
        var design = design(FrameSize.MEDIUM, CLAWS, HORNS, SPINES, POUCH);
        double alone = (beatsFor(one, design, 11) - beatsFor(one, design, 1)) / 10.0;
        double shared = (beatsFor(two, design, 11) - beatsFor(two, design, 1)) / 10.0;
        assertThat(shared).isLessThan(alone * 0.65);
    }

    @Test
    void largeBodiesKeepTheirDistance()
    {
        var path = new Laid().straight(22, ONE_OF_EACH).path();
        assertThat(beatsFor(path, design(FrameSize.LARGE, CARAPACE, HORNS), 4)).isPositive();
    }

    @Test
    void aStarvedStationHoldsWhatHangsInItAndTheLineStandsStill()
    {
        var path = new Laid().straight(22, ONE_OF_EACH).path();
        var run = new LineRun();
        var fed = new Fed();
        fed.dry = true;
        run.start(path, design(FrameSize.MEDIUM), Stage.HOOKS);
        for (int beat = 0; beat < 20; beat++)
            run.beat(path, fed);
        assertThat(run.running()).isFalse();
        assertThat(run.bodies()).singleElement().satisfies(body -> assertThat(path.place(body.at())).isEqualTo(5));
        long struck = run.beats();
        run.beat(path, fed);
        assertThat(run.beats()).isEqualTo(struck);
        fed.dry = false;
        assertThat(run.beat(path, fed)).isTrue();
    }

    @Test
    void aKilnWithNoRoomInTheRanksHoldsTheLineUntilThereIs()
    {
        var path = new Laid().straight(22, ONE_OF_EACH).path();
        var run = new LineRun();
        var fed = new Fed();
        fed.full = true;
        for (int beat = 0; beat < 600; beat++)
        {
            run.beat(path, fed);
            run.start(path, design(FrameSize.MEDIUM), Stage.HOOKS);
        }
        assertThat(run.running()).isFalse();
        assertThat(fed.fired).isEmpty();
        assertThat(run.at(path.cells().get(20))).isNotNull().satisfies(body -> assertThat(body.worked()).isZero());
        fed.full = false;
        for (int beat = 0; beat <= 41; beat++)
            run.beat(path, fed);
        assertThat(fed.fired).hasSize(1);
    }

    @Test
    void nothingIsCarriedIntoTheKilnWhileSomebodyIsOnTheWayOut()
    {
        var path = new Laid().straight(22, ONE_OF_EACH).path();
        var run = new LineRun();
        var fed = new Fed();
        fed.leaving = true;
        run.start(path, design(FrameSize.MEDIUM), Stage.HOOKS);
        for (int beat = 0; beat < 120; beat++)
            run.beat(path, fed);
        assertThat(run.bodies()).singleElement().satisfies(body -> assertThat(path.place(body.at())).isEqualTo(19));
        fed.leaving = false;
        run.beat(path, fed);
        assertThat(run.at(path.cells().get(20))).isNotNull();
    }

    @Test
    void aLineWithNoKilnFillsUpAndStops()
    {
        var path = new Laid().straight(20, Map.of(5, Station.ARMS, 10, Station.ARMS)).path();
        var run = new LineRun();
        for (int beat = 0; beat < 800; beat++)
        {
            run.beat(path, new Fed());
            run.start(path, design(FrameSize.MEDIUM, CLAWS, HORNS), Stage.BLED);
        }
        assertThat(run.running()).isFalse();
        assertThat(run.bodies()).hasSizeGreaterThanOrEqualTo(7);
        neverCrowded(path, run);
    }

    private static AbominationDesign upright(AbominationPart... parts)
    {
        return new AbominationDesign(FrameSize.MEDIUM, FrameForm.FLESH, BloodTier.QUICKENED, List.of(parts), Set.of(), Calling.GUARDIAN, 11, null, BodyShape.BIPED);
    }

    private static final Map<Integer, Station> WITH_ARMOURY = Map.of(5, Station.PRESS, 10, Station.VAT, 15, Station.ARMOURY, 20, Station.ARMS, 25, Station.KILN);

    private static Fed worked(Map<Integer, Station> stations, AbominationDesign design)
    {
        var path = new Laid().straight(27, stations).path();
        var fed = new Fed();
        assertThat(path.unmet(hooks(design), 0, fed)).isNull();
        fired(path, design, fed);
        return fed;
    }

    @Test
    void uprightBodiesAreArmedOnceAndBeastsGoBy()
    {
        assertThat(worked(WITH_ARMOURY, upright(CLAWS)).fired).allMatch(body -> body.arms() != null && body.parts() == 1);
        assertThat(worked(WITH_ARMOURY, design(FrameSize.MEDIUM, CLAWS)).fired).allMatch(body -> body.arms() == null);
        // One past the arms does as well, and a second has nothing left to give
        assertThat(worked(Map.of(5, Station.PRESS, 10, Station.VAT, 15, Station.ARMS, 20, Station.ARMOURY, 25, Station.KILN), upright(CLAWS)).fired).allMatch(body -> body.arms() != null);
    }

    @Test
    void aBodyWithNoBloodYetIsGivenNothingAndNoLineNeedsAnArmoury()
    {
        assertThat(worked(Map.of(5, Station.PRESS, 10, Station.ARMOURY, 15, Station.VAT, 20, Station.ARMS, 25, Station.KILN), upright(CLAWS)).fired).allMatch(body -> body.arms() == null);
        assertThat(worked(TWO_ARMS, upright(CLAWS)).fired).allMatch(body -> body.arms() == null);
    }

    @Test
    void anArmouryWithNothingLeftHoldsTheBodyUntilThereIs()
    {
        var path = new Laid().straight(27, WITH_ARMOURY).path();
        var run = new LineRun();
        var fed = new Fed();
        fed.unarmed = true;
        run.start(path, upright(), Stage.BLED);
        for (int beat = 0; beat < 60; beat++)
            run.beat(path, fed);
        assertThat(run.at(path.cells().get(15))).isNotNull().satisfies(body -> assertThat(body.worked()).isZero());
        fed.unarmed = false;
        for (int beat = 0; beat < 80; beat++)
            run.beat(path, fed);
        assertThat(fed.fired).singleElement().satisfies(body -> assertThat(body.arms()).isNotNull());
    }

    @Test
    void aBrokenRailLeavesTheRestHangingUntilItIsMended()
    {
        var laid = new Laid().straight(22, ONE_OF_EACH);
        var path = laid.path();
        var run = new LineRun();
        var fed = new Fed();
        run.start(path, design(FrameSize.MEDIUM), Stage.BLED);
        for (int beat = 0; beat < 7; beat++)
            run.beat(path, fed);
        var hung = run.bodies().getFirst().at();
        var gap = laid.lengths.remove(DRUM.east(4));
        for (int beat = 0; beat < 5; beat++)
            run.beat(laid.path(), fed);
        assertThat(run.bodies().getFirst().at()).isEqualTo(hung);
        laid.lengths.put(DRUM.east(4), gap);
        run.beat(laid.path(), fed);
        assertThat(run.bodies().getFirst().at()).isEqualTo(hung.east());
        assertThat(run.dropUnhung(body -> false)).isTrue();
        assertThat(run.bodies()).isEmpty();
    }
}
