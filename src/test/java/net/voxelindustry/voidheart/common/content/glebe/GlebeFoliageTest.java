package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GlebeFoliageTest
{
    private static final List<Allele> YIELDS = Allele.of(Locus.YIELD);

    private interface Habit
    {
        List<Part> grow(int stage, int shape, Allele yield);
    }

    /** Every habit's growth, its stalk both inside a column and topping it. */
    private static final List<Habit> HABITS = List.of(GlebeFoliage::carpet, GlebeFoliage::rootGrowth, (stage, shape, yield) -> GlebeFoliage.stalk(stage,
            shape, yield, false), (stage, shape, yield) -> GlebeFoliage.stalk(stage, shape, yield, true), GlebeFoliage::creeperWall,
            GlebeFoliage::creeperCeiling, GlebeFoliage::canopy);

    /** Every habit's great head, in the same order but for the segment inside a stalk's column, which has none. */
    private static final List<java.util.function.IntFunction<List<Part>>> GREAT = List.of(GlebeFoliage::greatCarpet, GlebeFoliage::greatRoot,
            GlebeFoliage::greatStalk, GlebeFoliage::greatCreeperWall, GlebeFoliage::greatCreeperCeiling, GlebeFoliage::greatCanopy);

    /** Every habit's great bloom, in the same order. */
    private static final List<java.util.function.IntFunction<List<Part>>> BLOOMS = List.of(GlebeFoliage::bloomCarpet, GlebeFoliage::bloomRoot,
            GlebeFoliage::bloomStalk, GlebeFoliage::bloomCreeperWall, GlebeFoliage::bloomCreeperCeiling, GlebeFoliage::bloomCanopy);

    /** The shoot a sport gives away its odd plant by, for every habit, and the one topping a stalk. */
    private static final List<java.util.function.IntFunction<List<Part>>> ODD = List.of(GlebeFoliage::oddCarpet, GlebeFoliage::oddRoot,
            GlebeFoliage::oddStalk, GlebeFoliage::oddStalkTop, GlebeFoliage::oddCreeperWall, GlebeFoliage::oddCreeperCeiling, GlebeFoliage::oddCanopy);

    private interface Marks
    {
        List<Part> mark(int stage, int shape, GlebeFoliage.Tint temper);
    }

    /** Every habit's marks, in the same order as {@link #HABITS}. */
    private static final List<Marks> MARKS = List.of(GlebeFoliage::carpetMarks, GlebeFoliage::rootMarks, (stage, shape, temper) -> GlebeFoliage.stalkMarks(stage,
            shape, false, temper), (stage, shape, temper) -> GlebeFoliage.stalkMarks(stage, shape, true, temper), GlebeFoliage::creeperWallMarks,
            GlebeFoliage::creeperCeilingMarks, GlebeFoliage::canopyMarks);

    private static List<List<Part>> every(Marks marks)
    {
        var all = new ArrayList<List<Part>>();
        for (int stage = 0; stage <= 2; stage++)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
                for (var temper : GlebeFoliage.MARKS)
                    all.add(marks.mark(stage, shape, temper));
        return all;
    }

    private static List<List<Part>> everyGreat()
    {
        return everyShape(GREAT);
    }

    private static List<List<Part>> everyShape(List<java.util.function.IntFunction<List<Part>>> heads)
    {
        var all = new ArrayList<List<Part>>();
        for (var great : heads)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
                all.add(great.apply(shape));
        return all;
    }

    /** What a bower hangs on its Trellis: its vines, and each drop of dew. */
    private static List<List<Part>> bower()
    {
        var all = new ArrayList<List<Part>>();
        all.add(GlebeFoliage.bowerVines());
        for (int drop = 0; drop < GlebeBalance.DEW_HOLDS; drop++)
            all.add(GlebeFoliage.bowerDew(drop));
        return all;
    }

    private static List<List<Part>> every(Habit habit)
    {
        var all = new ArrayList<List<Part>>();
        for (int stage = 0; stage <= 2; stage++)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
                for (var yield : YIELDS)
                    all.add(habit.grow(stage, shape, yield));
        return all;
    }

    private static float top(List<Part> parts)
    {
        float top = Float.NEGATIVE_INFINITY;
        for (var part : parts)
            for (var corner : part.corners())
                top = Math.max(top, corner[1]);
        return top;
    }

    @Test
    void everyPartStaysWithinAModelsBoundsAndItsReach()
    {
        var all = new ArrayList<List<Part>>();
        HABITS.forEach(habit -> all.addAll(every(habit)));
        MARKS.forEach(marks -> all.addAll(every(marks)));
        all.add(GlebeFoliage.trunk());
        all.addAll(bower());
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            all.add(GlebeFoliage.undergrowth(shape));
            all.add(GlebeFoliage.hedgeCross(shape));
            for (var odd : ODD)
                all.add(odd.apply(shape));
        }
        for (var parts : all)
            for (var part : parts)
            {
                for (int axis = 0; axis < 3; axis++)
                {
                    assertThat(part.from()[axis]).isBetween(-16F, 32F);
                    assertThat(part.to()[axis]).isBetween(-16F, 32F);
                }
                for (var corner : part.corners())
                {
                    assertThat(corner[0]).as(part.toString()).isBetween(-GlebeFoliage.HUNG_REACH, 16 + GlebeFoliage.REACH);
                    assertThat(corner[2]).as(part.toString()).isBetween(-GlebeFoliage.HUNG_REACH, 16 + GlebeFoliage.REACH);
                    assertThat(corner[1]).isBetween(-16F, 32F);
                }
            }
    }

    /** Only a canopy's burr, hung at its cell's corner, reaches past what every other growth keeps within. */
    @Test
    void onlyAHungBurrReachesFurther()
    {
        for (var habit : HABITS.subList(0, HABITS.size() - 1))
            for (var parts : every(habit))
                for (var part : parts)
                    for (var corner : part.corners())
                        assertThat(Math.min(corner[0], corner[2])).isGreaterThanOrEqualTo(-GlebeFoliage.REACH);
    }

    /** A great plant reaches further, over its clump, but no further than a model may, and about two blocks across. */
    @Test
    void aGreatPlantIsAboutTwoBlocksAcross()
    {
        for (var parts : everyGreat())
        {
            float least = Float.MAX_VALUE, most = -Float.MAX_VALUE;
            for (var part : parts)
            {
                for (int axis = 0; axis < 3; axis++)
                {
                    assertThat(part.from()[axis]).isBetween(-16F, 32F);
                    assertThat(part.to()[axis]).isBetween(-16F, 32F);
                }
                for (var corner : part.corners())
                {
                    assertThat(corner[0]).isBetween(-GlebeFoliage.GREAT_REACH, 16 + GlebeFoliage.GREAT_REACH);
                    assertThat(corner[2]).isBetween(-GlebeFoliage.GREAT_REACH, 16 + GlebeFoliage.GREAT_REACH);
                    least = Math.min(least, corner[0]);
                    most = Math.max(most, corner[0]);
                }
            }
            assertThat(most - least).isBetween(24F, 42F);
            assertThat(parts.stream().filter(part -> part.tint() == GlebeFoliage.Tint.NONE && part.faces().values().stream()
                    .anyMatch(face -> face.texture().equals(GlebeFoliage.GREAT_THORNS.sheet())))).hasSize(12);
        }
    }

    /** A great bloom opens about a block and a half across, lit at its heart, and no further than a model may reach. */
    @Test
    void aGreatBloomOpensOverItsClump()
    {
        for (var parts : everyShape(BLOOMS))
        {
            for (var part : parts)
            {
                for (int axis = 0; axis < 3; axis++)
                {
                    assertThat(part.from()[axis]).isBetween(-16F, 32F);
                    assertThat(part.to()[axis]).isBetween(-16F, 32F);
                }
                for (var corner : part.corners())
                {
                    assertThat(corner[0]).isBetween(-GlebeFoliage.GREAT_REACH, 16 + GlebeFoliage.GREAT_REACH);
                    assertThat(corner[2]).isBetween(-GlebeFoliage.GREAT_REACH, 16 + GlebeFoliage.GREAT_REACH);
                }
            }
            var petals = parts.stream().filter(part -> part.light() == GlebeFoliage.PETAL_LIGHT).toList();
            assertThat(petals).hasSize(16).allMatch(part -> part.tint() == GlebeFoliage.Tint.YIELD);
            float across = 0;
            for (int axis = 0; axis < 3; axis++)
            {
                float least = Float.MAX_VALUE, most = -Float.MAX_VALUE;
                for (var petal : petals)
                    for (var corner : petal.corners())
                    {
                        least = Math.min(least, corner[axis]);
                        most = Math.max(most, corner[axis]);
                    }
                across = Math.max(across, most - least);
            }
            assertThat(across).isBetween(24F, 36F);
            assertThat(parts.stream().filter(part -> part.light() == GlebeFoliage.CRYSTAL_LIGHT)).hasSize(6);
        }
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
            assertThat(GlebeFoliage.bloomCarpet(shape)).allSatisfy(part -> assertThat(part.corners()).allMatch(corner -> corner[1] > -0.5F));
    }

    /** A part laid in a frame turns the way the frame does, whichever way that points: a burr's cup, thorns and tuft stay in line. */
    @Test
    void aHeadsTuftStandsOverItsCupWhicheverWayItPoints()
    {
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            float[] wall = towards(GlebeFoliage.creeperWall(2, shape, Allele.ARMED));
            assertThat(wall[2]).as("out of the wall").isGreaterThan(0.9F);
            float[] ceiling = towards(GlebeFoliage.creeperCeiling(2, shape, Allele.ARMED));
            assertThat(ceiling[1]).as("down from the ceiling").isLessThan(-0.9F);
            float[] canopy = towards(GlebeFoliage.canopy(2, shape, Allele.ARMED));
            assertThat(canopy[1]).as("down from the roof").isLessThan(-0.9F);
            float[] root = towards(GlebeFoliage.rootGrowth(2, shape, Allele.ARMED));
            assertThat(root[1]).as("up from the bulb").isGreaterThan(0.9F);
        }
    }

    /** The way from a burr's cup to its tuft. */
    private static float[] towards(List<Part> parts)
    {
        var tuft = parts.stream().filter(part -> part.tint() == GlebeFoliage.Tint.YIELD).findFirst().orElseThrow();
        var cup = parts.stream().filter(part -> part.faces().values().stream().anyMatch(face -> face.texture().equals(GlebeFoliage.THISTLE)
                && face.u0() == GlebeFoliage.CUP.u() && face.v0() == GlebeFoliage.CUP.v())).findFirst().orElseThrow();
        var from = middle(cup);
        var to = middle(tuft);
        float length = (float) Math.sqrt(Math.pow(to[0] - from[0], 2) + Math.pow(to[1] - from[1], 2) + Math.pow(to[2] - from[2], 2));
        return new float[] { (to[0] - from[0]) / length, (to[1] - from[1]) / length, (to[2] - from[2]) / length };
    }

    private static float[] middle(Part part)
    {
        var middle = new float[3];
        for (var corner : part.corners())
            for (int axis = 0; axis < 3; axis++)
                middle[axis] += corner[axis] / 8;
        return middle;
    }

    @Test
    void aCarpetKeepsAboveItsGround()
    {
        for (var parts : every((Habit) GlebeFoliage::carpet))
            for (var part : parts)
                for (var corner : part.corners())
                    assertThat(corner[1]).isGreaterThan(-0.5F);
    }

    /** Every temper shows itself on every habit once grown, in marks of its own, more of them ripe, none on a sprout. */
    @Test
    void everyTemperMarksEveryHabitOnceGrown()
    {
        for (var marks : MARKS)
            for (var temper : GlebeFoliage.MARKS)
                for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
                {
                    assertThat(marks.mark(0, shape, temper)).isEmpty();
                    var grown = marks.mark(1, shape, temper);
                    var ripe = marks.mark(2, shape, temper);
                    assertThat(grown).isNotEmpty().allMatch(part -> part.tint() == temper);
                    assertThat(ripe).allMatch(part -> part.tint() == temper).hasSizeGreaterThan(grown.size());
                }
        for (var temper : Allele.of(Locus.TEMPER))
            assertThat(GlebeFoliage.Tint.of(temper) == null).as(temper.name()).isEqualTo(temper == Allele.INERT);
    }

    /** Marks standing in a bed rise over its leaves, and those on a wall stay out of it. */
    @Test
    void marksStandClearOfWhatBearsThem()
    {
        for (var temper : GlebeFoliage.MARKS)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
            {
                assertThat(top(GlebeFoliage.carpetMarks(2, shape, temper))).as(temper + " on a carpet").isBetween(6F, 13F);
                assertThat(top(GlebeFoliage.canopyMarks(2, shape, temper))).as(temper + " on a canopy").isGreaterThan(19.5F);
                for (int stage = 1; stage <= 2; stage++)
                {
                    for (var part : GlebeFoliage.carpetMarks(stage, shape, temper))
                        assertThat(part.corners()).allMatch(corner -> corner[1] > -0.5F);
                    for (var part : GlebeFoliage.creeperWallMarks(stage, shape, temper))
                        assertThat(part.corners()).as(temper + " in the wall").allMatch(corner -> corner[2] > -0.1F);
                }
            }
    }

    /** A wall creeper, drawn on the north wall, grows out of it, what it yields jutting outward rather than into the stone. */
    @Test
    void aWallCreeperGrowsOutOfItsWall()
    {
        for (var parts : every((Habit) GlebeFoliage::creeperWall))
            for (var part : parts)
                for (var corner : part.corners())
                    assertThat(corner[2]).isGreaterThan(-0.1F);
    }

    /** A face takes as many texels as it is long, so a pixel of a sprite stays a pixel of the block. */
    @Test
    void noFaceStretchesItsSprite()
    {
        var all = new ArrayList<List<Part>>();
        HABITS.forEach(habit -> all.addAll(every(habit)));
        MARKS.forEach(marks -> all.addAll(every(marks)));
        all.addAll(everyGreat());
        all.addAll(everyShape(BLOOMS));
        all.add(GlebeFoliage.trunk());
        all.addAll(bower());
        all.add(GlebeFoliage.swollenTrunk());
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            all.add(GlebeFoliage.undergrowth(shape));
            all.add(GlebeFoliage.hedgeCross(shape));
            for (var odd : ODD)
                all.add(odd.apply(shape));
        }
        for (var parts : all)
            for (var part : parts)
                for (var entry : part.faces().entrySet())
                {
                    var face = entry.getValue();
                    var axis = entry.getKey().getAxis();
                    float width = axis == Direction.Axis.X ? part.to()[2] - part.from()[2] : part.to()[0] - part.from()[0];
                    float height = axis == Direction.Axis.Y ? part.to()[2] - part.from()[2] : part.to()[1] - part.from()[1];
                    assertThat(Math.abs(face.u1() - face.u0())).as(face.texture()).isCloseTo(width, org.assertj.core.data.Offset.offset(1e-4F));
                    assertThat(Math.abs(face.v1() - face.v0())).as(face.texture()).isCloseTo(height, org.assertj.core.data.Offset.offset(1e-4F));
                    for (float uv : new float[] { face.u0(), face.v0(), face.u1(), face.v1() })
                        assertThat(uv).isBetween(0F, 16F);
                }
    }

    @Test
    void aCarpetStandsTallerAtEachStageAndShinHighRipe()
    {
        float[][] bounds = { { 2, 3.5F }, { 4, 6 }, { 7, 9 } };
        for (int stage = 0; stage <= 2; stage++)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
            {
                float top = top(GlebeFoliage.carpet(stage, shape, Allele.NOTHING));
                assertThat(top).as("stage " + stage + " shape " + shape).isBetween(bounds[stage][0], bounds[stage][1]);
                assertThat(top).isLessThanOrEqualTo(GlebeFoliage.CARPET_HEIGHT[stage] + 1);
            }
    }

    /**
     * What a ripe strain yields is added to the same plant, so strains of one habit differ only in it, and every yield shows in some shape of every
     * habit; a wall creeper leaves it out of one, so a wall of them never lines up in rows. A carpet's Armed cell is a head, drawn as one thistle instead.
     */
    @Test
    void aYieldOnlyAddsToTheRipePlant()
    {
        for (Habit habit : HABITS)
        {
            for (var yield : YIELDS)
            {
                if (yield == Allele.ARMED && habit == HABITS.getFirst())
                    continue;
                boolean shown = false;
                for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
                {
                    var bare = habit.grow(2, shape, Allele.NOTHING);
                    var ripe = habit.grow(2, shape, yield);
                    assertThat(ripe.size()).isGreaterThanOrEqualTo(bare.size());
                    for (int i = 0; i < bare.size(); i++)
                        assertThat(ripe.get(i).from()).containsExactly(bare.get(i).from());
                    shown |= ripe.size() > bare.size();
                }
                assertThat(shown).as(yield.name()).isEqualTo(yield != Allele.NOTHING);
            }
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
                for (int stage = 0; stage < 2; stage++)
                    assertThat(habit.grow(stage, shape, Allele.FRUIT)).hasSameSizeAs(habit.grow(stage, shape, Allele.NOTHING));
        }
    }

    /**
     * A root is a full block, so the game lights a face of its growth lying flat on an axis from the block that face looks at: below or beside it, soil.
     * Only flat tops, lit from above, and faces that light themselves may lie on an axis.
     */
    @Test
    void aRootsGrowthIsLitFromItsOwnBlock()
    {
        var grown = every((Habit) GlebeFoliage::rootGrowth);
        grown.addAll(every((Marks) GlebeFoliage::rootMarks));
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            grown.add(GlebeFoliage.greatRoot(shape));
            grown.add(GlebeFoliage.bloomRoot(shape));
            grown.add(GlebeFoliage.oddRoot(shape));
        }
        for (var parts : grown)
            for (var part : parts)
                for (var face : part.faces().keySet())
                {
                    var normal = part.normal(face);
                    boolean onAxis = Math.abs(normal[0]) > 0.9999F || Math.abs(normal[1]) > 0.9999F || Math.abs(normal[2]) > 0.9999F;
                    if (!onAxis || part.light() > 0)
                        continue;
                    assertThat(normal[1]).as("a face lying on an axis over a root that isn't a top: " + face).isGreaterThan(0.9999F);
                }
    }

    @Test
    void aRootsBulbStandsProudOfItsSoilAsTallAsItsOutline()
    {
        for (int stage = 0; stage <= 2; stage++)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
            {
                float bulb = 0;
                float lowest = Float.MAX_VALUE;
                for (var part : GlebeFoliage.rootGrowth(stage, shape, Allele.NOTHING))
                {
                    for (var corner : part.corners())
                        lowest = Math.min(lowest, corner[1]);
                    if (part.faces().values().stream().anyMatch(face -> face.texture().equals(GlebeFoliage.BULB)))
                        bulb = Math.max(bulb, part.to()[1] - 16);
                }
                assertThat(bulb).isEqualTo(GlebeFoliage.BULB_HEIGHT[stage]);
                assertThat(lowest).as("growth sinking into its soil").isGreaterThan(15.4F);
            }
    }

    /** Every shape of a stalk stands the same cane up the middle of its block, so a column's segments, each shaped at random, meet. */
    @Test
    void aStalksCaneMeetsTheSegmentsAboveAndBelow()
    {
        for (int stage = 0; stage <= 2; stage++)
            for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
                for (boolean top : new boolean[] { false, true })
                {
                    var cane = GlebeFoliage.stalk(stage, shape, Allele.NOTHING, top).getFirst();
                    assertThat(cane.from()).containsExactly(7, 0, 7);
                    assertThat(cane.to()).containsExactly(9, top ? 12 : 16, 9);
                    assertThat(cane.yaw()).isZero();
                }
    }

    /** A head stands over what grows round it, a grown carpet or its stalk's crown, bristling with thorns of their own colour. */
    @Test
    void anArmedHeadStandsOverItsBed()
    {
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            var carpet = GlebeFoliage.carpet(2, shape, Allele.ARMED);
            assertThat(top(carpet)).as("carpet " + shape).isBetween(GlebeFoliage.CARPET_HEIGHT[2] + 3F, 16F);
            var stalk = GlebeFoliage.stalk(2, shape, Allele.ARMED, true);
            assertThat(top(stalk)).as("stalk " + shape).isGreaterThan(top(GlebeFoliage.stalk(2, shape, Allele.NOTHING, true)));
            for (var head : List.of(carpet, stalk))
                assertThat(head.stream().filter(part -> part.tint() == GlebeFoliage.Tint.NONE)).hasSize(3);
        }
    }

    /** The root wound round a trunk ends a block up where it began, so stacked segments wind one root. */
    @Test
    void aTrunksRootRunsOnFromSegmentToSegment()
    {
        var rods = GlebeFoliage.trunk().stream().filter(part -> part.faces().values().stream().anyMatch(face -> face.u0() == GlebeFoliage.ROOTLET.u()
                && face.texture().equals(GlebeFoliage.STEMS))).toList();
        assertThat(rods).hasSize(4);
        float[] start = rods.getFirst().origin();
        var last = rods.getLast();
        var end = GlebeFoliage.turn(new float[] { last.origin()[0], last.to()[1], last.origin()[2] }, last.origin(), last.pitch(), last.yaw(), 0);
        assertThat(end[0]).isCloseTo(start[0], org.assertj.core.data.Offset.offset(1e-3F));
        assertThat(end[1]).isCloseTo(start[1] + 16, org.assertj.core.data.Offset.offset(1e-3F));
        assertThat(end[2]).isCloseTo(start[2], org.assertj.core.data.Offset.offset(1e-3F));
    }

    /** Undergrowth lies low round what stands in its block, its rosettes rooted clear of the cane or post in the middle and tinted by its carpet. */
    @Test
    void undergrowthLiesLowAndClearOfTheMiddle()
    {
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            var parts = GlebeFoliage.undergrowth(shape);
            assertThat(top(parts)).isBetween(4F, 6F);
            for (var part : parts)
            {
                assertThat(part.tint()).isEqualTo(GlebeFoliage.Tint.UNDER);
                if (part.pitch() == 0)
                    continue;
                float x = part.origin()[0], z = part.origin()[2];
                assertThat(x > 11 || x < 5 || z > 11 || z < 5).as("a rosette rooted under the middle at " + x + ", " + z).isTrue();
            }
        }
    }

    /** A sport's shoot stands out of the plant it sprang on: untinted, taller than a ripe carpet or bulb, and hanging lower than a canopy's fronds. */
    @Test
    void aSportsShootStandsOutOfItsPlant()
    {
        for (int shape = 0; shape < GlebeFoliage.SHAPES; shape++)
        {
            for (var odd : ODD)
                assertThat(odd.apply(shape)).allMatch(part -> part.tint() == GlebeFoliage.Tint.NONE);
            assertThat(top(GlebeFoliage.oddCarpet(shape))).isBetween(GlebeFoliage.CARPET_HEIGHT[2] + 3, 16F);
            assertThat(top(GlebeFoliage.oddRoot(shape))).isGreaterThan(16 + GlebeFoliage.BULB_HEIGHT[2]);
            assertThat(top(GlebeFoliage.oddStalkTop(shape))).isGreaterThan(top(GlebeFoliage.stalk(2, shape, Allele.NOTHING, true)) + 2);
            float under = Float.MAX_VALUE;
            for (var part : GlebeFoliage.oddCanopy(shape))
                for (var corner : part.corners())
                    under = Math.min(under, corner[1]);
            assertThat(under).isLessThan(5F);
            assertThat(top(GlebeFoliage.oddCanopy(shape))).isGreaterThan(18F);
            for (var part : GlebeFoliage.oddCarpet(shape))
                for (var corner : part.corners())
                    assertThat(corner[1]).isGreaterThan(-0.5F);
            for (var part : GlebeFoliage.oddRoot(shape))
                for (var corner : part.corners())
                    assertThat(corner[1]).isGreaterThan(15.4F);
            for (var part : GlebeFoliage.oddCreeperWall(shape))
                for (var corner : part.corners())
                    assertThat(corner[2]).isGreaterThan(-0.1F);
        }
    }
}
