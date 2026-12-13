package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class BreachShapeTest
{
    private static final long  SEED = 0x1234_5678_9ABCL;
    private static final float YAW  = 37;

    @Test
    void eachRibRootsInTheGroundAndArchesInOverTheTear()
    {
        for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
        {
            var blocks = RibPlan.rib(rib, YAW, SEED);
            assertThat(blocks).isNotEmpty();
            // Its mound comes first, in the ground
            assertThat(blocks.getFirst().dy()).isEqualTo(-1);
            assertThat(blocks).anyMatch(block -> block.part() == RibPlan.Part.MOUND);

            var top = blocks.stream().max((a, b) -> Integer.compare(a.dy(), b.dy())).orElseThrow();
            assertThat(top.dy() + 1F).isGreaterThan(InvasionBalance.TEAR_HEIGHT_LAST + InvasionBalance.TEAR_LIFT + 1);
            // Its top leans in over the tear, much nearer it than its root
            assertThat(blocks.stream().filter(block -> block.dy() >= top.dy() - 1).mapToDouble(block -> Math.hypot(block.dx(), block.dz())).min().orElseThrow())
                    .isLessThan(3.5);
            assertThat(blocks.stream().filter(block -> block.dy() == 0 && block.part() != RibPlan.Part.MOUND)
                    .allMatch(block -> Math.hypot(block.dx(), block.dz()) > 5)).isTrue();
            // Bare bone at the tip
            assertThat(top.part()).isEqualTo(RibPlan.Part.BONE);
        }
    }

    @Test
    void ribsRiseFromTheBottomUp()
    {
        var blocks = RibPlan.rib(0, YAW, SEED).stream().filter(block -> block.part() != RibPlan.Part.MOUND).toList();
        int lowHalf = blocks.subList(0, blocks.size() / 2).stream().mapToInt(RibPlan.Block::dy).sum();
        int highHalf = blocks.subList(blocks.size() / 2, blocks.size()).stream().mapToInt(RibPlan.Block::dy).sum();
        assertThat(highHalf).isGreaterThan(lowHalf);
    }

    @Test
    void ribsHoldTogetherWithoutGaps()
    {
        for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
        {
            var blocks = RibPlan.rib(rib, YAW, SEED);
            var placed = new HashSet<Long>();
            for (var block : blocks)
            {
                long key = key(block.dx(), block.dy(), block.dz());
                if (!placed.isEmpty() && block.part() != RibPlan.Part.MOUND)
                    assertThat(touches(placed, block)).as("rib %d block %s touches what was laid before it", rib, block).isTrue();
                placed.add(key);
            }
        }
    }

    @Test
    void theTearsFaceStaysClear()
    {
        // Nothing of any rib stands straight in front of or behind the tear, low enough to hide it
        double facingX = -Math.sin(Math.toRadians(YAW)), facingZ = Math.cos(Math.toRadians(YAW));
        for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
        {
            for (var block : RibPlan.rib(rib, YAW, SEED))
            {
                double along = (block.dx() + 0.5) * facingX + (block.dz() + 0.5) * facingZ;
                double across = Math.abs((block.dx() + 0.5) * facingZ - (block.dz() + 0.5) * facingX);
                if (block.dy() >= 0 && block.dy() < InvasionBalance.TEAR_HEIGHT_LAST && Math.abs(along) > 2)
                    assertThat(across).as("rib %d block %s", rib, block).isGreaterThan(1.5);
            }
        }
    }

    @Test
    void theFrontTakesNearestFirstButRaggedly()
    {
        var front = FleshFront.of(SEED, InvasionBalance.REACH_LAST);
        assertThat(front.dx(0)).isZero();
        assertThat(front.dz(0)).isZero();
        assertThat(front.within(0)).isGreaterThanOrEqualTo(1);
        assertThat(front.within(InvasionBalance.REACH_LAST)).isEqualTo(front.size());

        int at24 = front.within(24);
        // About a circle's worth of columns, give or take its lobes
        assertThat(at24).isBetween((int) (Math.PI * 24 * 24 * 0.75), (int) (Math.PI * 24 * 24 * 1.25));

        // Ragged: the farthest and nearest columns at the same reach differ by blocks
        double nearest = Double.MAX_VALUE, farthest = 0;
        for (int i = at24 - 200; i < at24; i++)
        {
            double distance = Math.hypot(front.dx(i), front.dz(i));
            nearest = Math.min(nearest, distance);
            farthest = Math.max(farthest, distance);
        }
        assertThat(farthest - nearest).isGreaterThan(4);

        // Every column once
        var seen = new HashSet<Long>();
        for (int i = 0; i < front.size(); i++)
            assertThat(seen.add(key(front.dx(i), 0, front.dz(i)))).isTrue();
    }

    @Test
    void theSameSeedTakesTheSameColumns()
    {
        var first = FleshFront.of(SEED, 20);
        var second = FleshFront.of(SEED, 20);
        assertThat(first.size()).isEqualTo(second.size());
        for (int i = 0; i < first.size(); i++)
        {
            assertThat(first.dx(i)).isEqualTo(second.dx(i));
            assertThat(first.dz(i)).isEqualTo(second.dz(i));
        }
    }

    @Test
    void thePaletteEatsWhatHasNoBodyAndTurnsTheRest()
    {
        assertThat(FleshPalette.of(traits(false, false, false, false, false, false, FleshPalette.Matter.SOIL))).isEqualTo(FleshPalette.Result.FLESH);
        assertThat(FleshPalette.of(traits(false, false, false, false, false, false, FleshPalette.Matter.STONE))).isEqualTo(FleshPalette.Result.GRISTLE);
        assertThat(FleshPalette.of(traits(false, false, false, false, false, false, FleshPalette.Matter.METAL))).isEqualTo(FleshPalette.Result.GRISTLE);
        assertThat(FleshPalette.of(traits(false, false, false, false, false, false, FleshPalette.Matter.WOOD))).isEqualTo(FleshPalette.Result.BONE);
        assertThat(FleshPalette.of(traits(false, false, false, false, false, false, FleshPalette.Matter.GLASS))).isEqualTo(FleshPalette.Result.MEMBRANE);
        // Leaves are eaten, whatever they sound like, as is anything with nothing to collide with
        assertThat(FleshPalette.of(traits(false, false, false, false, true, false, FleshPalette.Matter.SOIL))).isEqualTo(FleshPalette.Result.EATEN);
        assertThat(FleshPalette.of(traits(false, false, false, false, false, true, FleshPalette.Matter.WOOD))).isEqualTo(FleshPalette.Result.EATEN);
        // Air, water and its own flesh are left be
        assertThat(FleshPalette.of(traits(true, false, false, false, false, true, FleshPalette.Matter.SOIL))).isEqualTo(FleshPalette.Result.KEEP);
        assertThat(FleshPalette.of(traits(false, true, false, false, false, true, FleshPalette.Matter.SOIL))).isEqualTo(FleshPalette.Result.KEEP);
        assertThat(FleshPalette.of(traits(false, false, false, true, false, false, FleshPalette.Matter.SOIL))).isEqualTo(FleshPalette.Result.KEEP);
        // Bedrock and whatever holds a block entity, a wooden chest or a sign with nothing to collide with as much as a machine, are left whole under veins
        assertThat(FleshPalette.of(traits(false, false, true, false, false, false, FleshPalette.Matter.STONE))).isEqualTo(FleshPalette.Result.COVER);
        assertThat(FleshPalette.of(holding(false, FleshPalette.Matter.WOOD))).isEqualTo(FleshPalette.Result.COVER);
        assertThat(FleshPalette.of(holding(true, FleshPalette.Matter.WOOD))).isEqualTo(FleshPalette.Result.COVER);
        assertThat(FleshPalette.of(holding(false, FleshPalette.Matter.METAL))).isEqualTo(FleshPalette.Result.COVER);
        assertThat(FleshPalette.Result.COVER.changes()).isFalse();
        assertThat(FleshPalette.Result.EATEN.solid()).isFalse();
        assertThat(FleshPalette.Result.BONE.solid()).isTrue();
    }

    private static FleshPalette.Traits traits(boolean air, boolean liquid, boolean unbreakable, boolean flesh, boolean foliage, boolean bodiless,
            FleshPalette.Matter matter)
    {
        return new FleshPalette.Traits(air, liquid, unbreakable, false, flesh, foliage, bodiless, matter);
    }

    private static FleshPalette.Traits holding(boolean bodiless, FleshPalette.Matter matter)
    {
        return new FleshPalette.Traits(false, false, false, true, false, false, bodiless, matter);
    }

    private static boolean touches(HashSet<Long> placed, RibPlan.Block block)
    {
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1 && placed.contains(key(block.dx() + dx, block.dy() + dy, block.dz() + dz)))
                        return true;
        return false;
    }

    @Test
    void noRibsTipLiesPastItsReachFromTheCore()
    {
        for (long seed = 0; seed < 400; seed++)
            for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
            {
                var tip = RibPlan.rib(rib, seed * 37 % 360, seed * 0x9E3779B97F4A7C15L).getLast();
                assertThat(Math.sqrt(tip.dx() * tip.dx() + tip.dy() * tip.dy() + tip.dz() * tip.dz())).isLessThanOrEqualTo(RibPlan.TIP_REACH);
            }
    }

    private static long key(int x, int y, int z)
    {
        return ((long) (x & 0xFFFFF) << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
    }
}
