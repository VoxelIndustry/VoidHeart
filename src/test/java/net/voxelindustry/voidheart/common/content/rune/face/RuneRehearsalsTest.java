package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Glyphs;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneRehearsalsTest
{
    private static final Vec3 MIDDLE = new Vec3(0.5, 1, 0.5);
    private static final Vec3 OUT    = new Vec3(0.5, 1.5, 0.5);

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<RuneRehearsals.Mark> marks(Glyph... glyphs)
    {
        var rune = RunePacking.pack(List.of(glyphs), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        assertThat(rune).as("%s packs on a face", List.of(glyphs)).isNotNull();
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.FACE);
        assertThat(cast).as("%s reads on a face", List.of(glyphs)).isNotNull();
        return RuneRehearsals.marks(cast, RuneTempering.of(cast, false), rune.single(GlyphRole.TRIGGER).orElse(null), rune.single(GlyphRole.TARGET).orElse(null),
                MIDDLE, OUT);
    }

    private static List<Float> radii(List<RuneRehearsals.Mark> marks, int kind)
    {
        return marks.stream().filter(mark -> mark.kind() == kind).map(RuneRehearsals.Mark::radius).toList();
    }

    @Test
    void approachingTouch_wakesWithinItsRadiusAndActsWithinTouchReach()
    {
        var marks = marks(FIERY, TOUCH, APPROACH);
        assertThat(radii(marks, RuneRehearsals.WAKES)).containsExactly((float) RuneBalance.APPROACH_RADIUS);
        assertThat(radii(marks, RuneRehearsals.ACTS)).containsExactly((float) RuneBalance.FACE_TOUCH_REACH);
        assertThat(marks.stream().filter(mark -> mark.kind() == RuneRehearsals.WAKES).findFirst().orElseThrow().centre()).isEqualTo(MIDDLE);
    }

    @Test
    void treadBurst_showsOnlyHowFarItBursts()
    {
        var marks = marks(STILLNESS, BURST, TREAD);
        assertThat(radii(marks, RuneRehearsals.WAKES)).isEmpty();
        var rune = RunePacking.pack(List.of(STILLNESS, BURST, TREAD), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.FACE);
        assertThat(radii(marks, RuneRehearsals.ACTS)).containsExactly((float) RuneOutcome.reach(cast, RuneTempering.of(cast, false)).radius());
    }

    @Test
    void gazingBolt_wakesFarAndShowsNoActingRing()
    {
        var marks = marks(SUFFERING, BOLT, GAZE);
        assertThat(radii(marks, RuneRehearsals.WAKES)).containsExactly((float) RuneBalance.GAZE_RANGE);
        assertThat(radii(marks, RuneRehearsals.ACTS)).isEmpty();
    }

    @Test
    void blockTarget_showsTheBlocksNotRings()
    {
        assertThat(marks(FIERY, BEAM, SIGNAL, BLOCK)).isEmpty();
    }

    private static RuneRehearsals.Fire fire(int node, Glyph form, float reach)
    {
        return new RuneRehearsals.Fire(node, Glyphs.rawId(form), new Vec3(node * 4 + 0.5, 1, 0.5), new Vec3(0, 1, 0), reach, 0xFF8A3D, 2, 0, 0,
                Optional.empty(), 0, List.of());
    }

    private static LaidComplex.Node node(Glyph... glyphs)
    {
        var rune = RunePacking.pack(List.of(glyphs), RuneCarrier.COMPLEX_NODE, SlateSize.LESSER, RuneCarrier.COMPLEX_NODE.largest());
        assertThat(rune).as("%s packs on a node", List.of(glyphs)).isNotNull();
        return new LaidComplex.Node(rune, List.of(new RuneFace(BlockPos.ZERO, Direction.UP)));
    }

    @Test
    void loneRune_wakesAtTheStartOfTheLoop()
    {
        var complex = new LaidComplex(-1, List.of(node(FIERY, BEAM, SIGNAL)), List.of());
        var fires = RuneRehearsals.timed(List.of(fire(0, BEAM, 8)), complex);
        assertThat(fires).singleElement().satisfies(fire ->
        {
            assertThat(fire.shape()).isEqualTo(BEAM);
            assertThat(fire.delay()).isEqualTo(RuneRehearsals.WAKE_TICKS).isPositive();
            assertThat(fire.fedFrom()).isEmpty();
        });
    }

    @Test
    void answeringRune_wakesOnceTheMessageFromWhatFeedsItArrives()
    {
        var link = List.of(new RuneFace(new BlockPos(1, 0, 0), Direction.UP), new RuneFace(new BlockPos(2, 0, 0), Direction.UP),
                new RuneFace(new BlockPos(3, 0, 0), Direction.UP), new RuneFace(new BlockPos(4, 0, 0), Direction.UP),
                new RuneFace(new BlockPos(5, 0, 0), Direction.UP), new RuneFace(new BlockPos(6, 0, 0), Direction.UP));
        var complex = new LaidComplex(-1, List.of(node(STILLNESS, BURST, TIDE), node(FIERY, TOUCH, ANSWER)), List.of(new LaidComplex.Line(0, 1, link)));
        var fires = RuneRehearsals.timed(List.of(fire(0, BURST, 2), fire(1, TOUCH, 4)), complex);
        assertThat(fires).hasSize(2);
        var feeding = fires.get(0);
        var answering = fires.get(1);
        assertThat(answering.delay()).as("woken after the burst lands and the message runs the six-face link")
                .isEqualTo(feeding.landsAt() + link.size()).isGreaterThan(feeding.delay());
        assertThat(answering.fedFrom()).contains(feeding.from());
        assertThat(answering.feed()).isEqualTo(link.size());
    }

    @Test
    void answeringRune_withNothingFeedingIt_neverFires()
    {
        var complex = new LaidComplex(-1, List.of(node(FIERY, TOUCH, ANSWER)), List.of());
        assertThat(RuneRehearsals.timed(List.of(fire(0, TOUCH, 4)), complex)).isEmpty();
    }

    @Test
    void nodeWithNoTrigger_answersAsTheLaidComplexDoes()
    {
        var link = List.of(new RuneFace(new BlockPos(1, 0, 0), Direction.UP));
        var complex = new LaidComplex(-1, List.of(node(STILLNESS, BURST, TIDE), node(FIERY, TOUCH)), List.of(new LaidComplex.Line(0, 1, link)));
        var fires = RuneRehearsals.timed(List.of(fire(0, BURST, 2), fire(1, TOUCH, 4)), complex);
        assertThat(fires).hasSize(2);
        assertThat(fires.get(1).delay()).as("woken by the burst, not at the start").isGreaterThan(fires.get(0).landsAt());
        assertThat(fires.get(1).fedFrom()).contains(fires.get(0).from());
    }

    @Test
    void longAnsweringChain_withStillWaits_playsPastTheOldCapAndFitsItsLoop()
    {
        var link = List.of(new RuneFace(new BlockPos(1, 0, 0), Direction.UP), new RuneFace(new BlockPos(2, 0, 0), Direction.UP));
        int length = 6;
        var nodes = new ArrayList<LaidComplex.Node>();
        var lines = new ArrayList<LaidComplex.Line>();
        nodes.add(node(STILLNESS, BURST, TIDE));
        for (int node = 1; node < length; node++)
        {
            nodes.add(node(FIERY, TOUCH, ANSWER));
            lines.add(new LaidComplex.Line(node - 1, node, link));
        }
        var complex = new LaidComplex(-1, nodes, lines);
        var waiting = new ArrayList<RuneRehearsals.Fire>();
        for (int node = 0; node < length; node++)
        {
            var fire = fire(node, node == 0 ? BURST : TOUCH, 4);
            // Each Still: it gathers before it acts
            waiting.add(new RuneRehearsals.Fire(fire.node(), fire.form(), fire.from(), fire.dir(), fire.reach(), fire.rgb(), fire.glyph(),
                    RuneBalance.STILL_WAIT_TICKS, 0, Optional.empty(), 0, List.of()));
        }
        var fires = RuneRehearsals.timed(waiting, complex);
        assertThat(fires).hasSize(length);
        int loop = RuneRehearsals.loopTicks(fires);
        assertThat(fires.getLast().endsAt()).as("the last of the chain still plays").isGreaterThan(120).isLessThan(loop);
        for (var fire : fires)
            assertThat(fire.endsAt()).isLessThan(loop);
    }

    @Test
    void answeringRune_wakesOnTheEarliestMessage_evenOneTimedLater()
    {
        var far = new ArrayList<RuneFace>();
        for (int step = 1; step <= 20; step++)
            far.add(new RuneFace(new BlockPos(step, 0, 0), Direction.UP));
        var near = List.of(new RuneFace(new BlockPos(0, 0, 1), Direction.UP));
        // The rune answering is listed before the one that reaches it sooner, so a single pass would time it by the far line
        var complex = new LaidComplex(-1, List.of(node(STILLNESS, BURST, TIDE), node(FIERY, TOUCH, ANSWER), node(FIERY, TOUCH, ANSWER)),
                List.of(new LaidComplex.Line(0, 1, far), new LaidComplex.Line(0, 2, near), new LaidComplex.Line(2, 1, near)));
        var fires = RuneRehearsals.timed(List.of(fire(0, BURST, 2), fire(1, TOUCH, 4), fire(2, TOUCH, 4)), complex);
        assertThat(fires).hasSize(3);
        var root = fires.get(0);
        var relay = fires.get(2);
        var answering = fires.get(1);
        assertThat(answering.delay()).as("woken by the relay's message, sooner than the far line's").isEqualTo(relay.landsAt() + RuneRehearsals.LEAST_FEED)
                .isLessThan(root.landsAt() + far.size());
        assertThat(answering.fedFrom()).contains(relay.from());
    }

    @Test
    void itemTouch_showsTheBoxInFrontRatherThanARing()
    {
        var rune = RunePacking.pack(List.of(FIERY, TOUCH, SIGNAL, ITEM), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.FACE);
        var front = new AABB(0, 1, 0, 1, 2, 1);
        var marks = RuneRehearsals.marks(cast, RuneTempering.of(cast, false), SIGNAL, ITEM, MIDDLE, OUT, front);
        assertThat(marks).filteredOn(mark -> mark.kind() == RuneRehearsals.ROOM).singleElement().satisfies(mark ->
        {
            assertThat(mark.centre()).isEqualTo(front.getCenter());
            assertThat(mark.size()).isEqualTo(new Vec3(1, 1, 1));
        });
        assertThat(radii(marks, RuneRehearsals.ACTS)).isEmpty();
    }

    @Test
    void forms_landBeforeTheyAreGone()
    {
        for (var form : List.of(TOUCH, BOLT, BEAM, CHAIN, BURST, GULLET, WARD))
            assertThat(RuneRehearsals.lands(form, 10)).as("%s", form).isPositive().isLessThanOrEqualTo(RuneRehearsals.lasts(form, 10));
        assertThat(RuneRehearsals.lands(BOLT, 11)).as("a bolt flies at its speed").isEqualTo((int) Math.ceil(11 / RuneRehearsals.BOLT_SPEED));
    }

    @Test
    void itemTarget_showsTheRoomItGathersFrom()
    {
        assertThat(radii(marks(FIERY, TOUCH, SIGNAL, ITEM), RuneRehearsals.ACTS)).containsExactly((float) RuneBalance.TARGET_ITEM_RADIUS);
    }

    @Test
    void itemBurst_gathersFarAround()
    {
        assertThat(radii(marks(FIERY, BURST, SIGNAL, ITEM), RuneRehearsals.ACTS)).containsExactly(RuneBalance.TARGET_ITEM_BURST_BLOCKS + 0.5F);
    }
}
