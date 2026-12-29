package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part;
import net.voxelindustry.voidheart.common.content.glebe.GraftedStem.Grown;
import net.voxelindustry.voidheart.common.content.glebe.GraftedStem.Perch;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;

class GraftedStemTest
{
    private static final List<Allele> HABITS  = List.of(Allele.CARPET, Allele.CREEPER, Allele.STALK, Allele.ROOT, Allele.CANOPY);
    private static final List<Allele> TEMPERS = List.of(Allele.INERT, Allele.THORNED, Allele.SNARING, Allele.SOPORIFIC, Allele.HUNGRY, Allele.NOURISHING);
    private static final Perch        BACK    = new Perch(6, 15, 0, false);
    private static final Perch        NAPE    = new Perch(4, 10, 3.5F, true);
    /** Every host's: a cow's, a sheep's in fleece and shorn, a pig's and an upright one's. */
    private static final List<Perch>  PERCHES = List.of(BACK, new Perch(5.75F, 13, 0, false), new Perch(4, 13, 0, false), new Perch(5, 13, 0, false), NAPE);

    private static void each(BiConsumer<String, Grown> does)
    {
        for (var habit : HABITS)
            for (var temper : TEMPERS)
                for (var perch : PERCHES)
                    for (int variation = 0; variation < GraftedStem.VARIATIONS; variation++)
                        does.accept(habit.name() + " " + temper.name() + " " + variation + " on " + perch, GraftedStem.grow(habit, temper, Allele.NOTHING, variation, perch));
    }

    @Test
    void everyPartIsWhole()
    {
        each((of, grown) ->
        {
            for (var parts : List.of(grown.bed(), grown.stem()))
            {
                for (var part : parts)
                {
                    for (var corner : part.corners())
                        for (float at : corner)
                            assertTrue(Float.isFinite(at) && Math.abs(at) < 40, of + " reaches " + Arrays.toString(corner));
                    assertFalse(part.faces().isEmpty(), of);
                    part.faces().values().forEach(face ->
                    {
                        for (float texel : new float[] { face.u0(), face.v0(), face.u1(), face.v1() })
                            assertTrue(texel >= 0 && texel <= 16.01F, of + " takes texel " + texel + " of " + face.texture());
                    });
                }
            }
        });
    }

    @Test
    void theBudIsBorneByItsStem()
    {
        each((of, grown) ->
        {
            double nearest = grown.stem().stream().filter(GraftedStemTest::solid).mapToDouble(part -> Math.min(distance(foot(part), grown.tip()), distance(end(part), grown.tip()))).min().orElseThrow();
            assertTrue(nearest < 1.5, of + " leaves its bud " + nearest + " off its stem");
        });
    }

    @Test
    void theBudClearsItsHostsHead()
    {
        each((of, grown) ->
        {
            var tip = grown.tip();
            // Over a hanging head on a back; over it, or past its side, on a nape
            if (of.contains("upright=true"))
                assertTrue(tip[1] >= 13 || Math.abs(tip[0]) >= 7, of + " holds its bud in its host's head, at " + Arrays.toString(tip));
            else
                assertTrue(tip[1] >= 7, of + " holds its bud too low, at " + Arrays.toString(tip));
        });
    }

    @Test
    void eachHabitHasItsOwnOutline()
    {
        for (int variation = 0; variation < GraftedStem.VARIATIONS; variation++)
        {
            for (var perch : List.of(BACK, NAPE))
            {
                var carpet = GraftedStem.grow(Allele.CARPET, Allele.INERT, Allele.NOTHING, variation, perch);
                var creeper = GraftedStem.grow(Allele.CREEPER, Allele.INERT, Allele.NOTHING, variation, perch);
                var stalk = GraftedStem.grow(Allele.STALK, Allele.INERT, Allele.NOTHING, variation, perch);
                var root = GraftedStem.grow(Allele.ROOT, Allele.INERT, Allele.NOTHING, variation, perch);
                var canopy = GraftedStem.grow(Allele.CANOPY, Allele.INERT, Allele.NOTHING, variation, perch);
                assertTrue(top(carpet) + 5 < Math.min(top(stalk), Math.min(top(root), top(canopy))), "a carpet lies low");
                assertTrue(creeper.tip()[2] > 10, "a creeper reaches out ahead");
                for (var other : List.of(carpet, stalk, root, canopy))
                    assertTrue(other.tip()[2] < 6, "only a creeper does");
                assertTrue(top(root) > root.tip()[1] + 5, "a root's limbs stand over its bud");
                assertTrue(top(canopy) > canopy.tip()[1] + 5, "a canopy's roof does");
                assertTrue(stalk.bed().isEmpty(), "a stalk leaves its host's back bare");
                assertTrue(carpet.bed().size() > 12, "a carpet covers it");
            }
        }
    }

    @Test
    void whatLiesOnABackHangsPastItsEdgesOnBothSides()
    {
        for (var habit : List.of(Allele.CARPET, Allele.CREEPER, Allele.ROOT))
        {
            for (int variation = 0; variation < GraftedStem.VARIATIONS; variation++)
            {
                var corners = GraftedStem.grow(habit, Allele.INERT, Allele.NOTHING, variation, BACK).bed().stream().flatMap(part -> part.corners().stream()).toList();
                for (int way : new int[] { 1, -1 })
                    assertTrue(corners.stream().anyMatch(corner -> corner[0] * way > BACK.half() && corner[1] < -2), habit.name() + " " + variation + " leaves a flank bare");
            }
        }
    }

    @Test
    void aTemperShowsOnEveryHabit()
    {
        each((of, grown) ->
        {
            boolean marked = grown.stem().stream().anyMatch(part -> GlebeFoliage.MARKS.contains(part.tint()));
            assertEquals(!of.contains(Allele.INERT.name() + " "), marked, of);
        });
    }

    @Test
    void aSeedAlwaysGrowsTheSame()
    {
        for (var habit : HABITS)
            for (int variation = 0; variation < GraftedStem.VARIATIONS; variation++)
            {
                var first = GraftedStem.grow(habit, Allele.THORNED, Allele.NOTHING, variation, BACK);
                var second = GraftedStem.grow(habit, Allele.THORNED, Allele.NOTHING, variation, BACK);
                assertArrayEquals(first.tip(), second.tip());
                assertEquals(top(first), top(second));
                assertEquals(first.stem().size(), second.stem().size());
            }
    }

    @Test
    void whatItYieldsHangsFromIt()
    {
        for (var habit : HABITS)
            for (var perch : PERCHES)
                for (int variation = 0; variation < GraftedStem.VARIATIONS; variation++)
                {
                    var bare = GraftedStem.grow(habit, Allele.INERT, Allele.NOTHING, variation, perch);
                    assertTrue(bare.hung().isEmpty(), "a strain that yields nothing bears nothing");
                    for (var yield : List.of(Allele.GLOW, Allele.FRUIT, Allele.SAP, Allele.ESSENCE, Allele.SHADE, Allele.SPORES, Allele.ARMED))
                    {
                        var of = habit.name() + " " + yield.name() + " " + variation + " on " + perch;
                        var grown = GraftedStem.grow(habit, Allele.INERT, yield, variation, perch);
                        assertArrayEquals(bare.tip(), grown.tip(), of + " grows another way for what it bears");
                        // On a back a carpet's stands among its leaves
                        boolean stands = habit == Allele.CARPET && !perch.upright();
                        assertEquals(stands, grown.hung().isEmpty(), of);
                        var borne = stands ? grown.bed() : grown.hung().stream().flatMap(piece -> piece.parts().stream()).toList();
                        assertTrue(borne.stream().anyMatch(part -> part.tint() == GlebeFoliage.Tint.YIELD), of + " shows nothing of it");
                        // A burr stands up on a vine of its own
                        if (stands && yield != Allele.ARMED)
                            assertTrue(borne.stream().filter(part -> part.tint() == GlebeFoliage.Tint.YIELD).flatMap(part -> part.corners().stream())
                                    .mapToDouble(corner -> corner[1]).min().orElseThrow() < 3, of + " floats over its leaves");
                        for (var piece : grown.hung())
                        {
                            assertEquals(habit == Allele.CARPET, piece.stays(), of);
                            assertTrue(distance(piece.at(), grown.tip()) > 5, of + " hangs in its bud's way");
                            assertTrue(piece.parts().stream().flatMap(part -> part.corners().stream()).mapToDouble(corner -> corner[1]).average().orElseThrow() < 0, of + " doesn't hang");
                            if (!piece.stays())
                                assertTrue(grown.stem().stream().filter(GraftedStemTest::solid).anyMatch(part -> Math.min(distance(foot(part), piece.at()), distance(end(part), piece.at())) < 0.6),
                                        of + " hangs from nothing");
                        }
                    }
                }
    }

    private static float top(Grown grown)
    {
        return (float) grown.stem().stream().flatMap(part -> part.corners().stream()).mapToDouble(corner -> corner[1]).max().orElseThrow();
    }

    /** A box, not a sheet. */
    private static boolean solid(Part part)
    {
        return part.from()[0] < part.to()[0] && part.from()[1] < part.to()[1] && part.from()[2] < part.to()[2] && part.faces().containsKey(Direction.NORTH);
    }

    private static float[] foot(Part part)
    {
        return middle(part, 0);
    }

    private static float[] end(Part part)
    {
        return middle(part, 2);
    }

    /** The middle of its bottom or, by the bit that is its y, its top. */
    private static float[] middle(Part part, int bit)
    {
        var corners = part.corners();
        var middle = new float[3];
        for (int i : new int[] { 0, 1, 4, 5 })
            for (int axis = 0; axis < 3; axis++)
                middle[axis] += corners.get(i | bit)[axis] / 4;
        return middle;
    }

    private static double distance(float[] a, float[] b)
    {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }
}
