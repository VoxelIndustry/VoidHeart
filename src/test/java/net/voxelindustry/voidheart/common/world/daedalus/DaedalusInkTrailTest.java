package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class DaedalusInkTrailTest
{
    private static final long[] SEEDS = { 0L, 1234L, -987654321L };
    private static final int PER_SEED = 6;

    private static ArrayList<DistrictPlan> gated(long seed)
    {
        var plans = new ArrayList<DistrictPlan>();
        for (int x = 0; plans.size() < PER_SEED; x++)
        {
            var plan = DistrictPlanner.generate(seed, new DistrictPos(x, x % 5));
            if (plan.shroudGate() != null)
                plans.add(plan);
        }
        return plans;
    }

    @Test
    void aDistrictWithoutAGateHasNoInk()
    {
        for (int x = 0, checked = 0; checked < 3; x++)
        {
            var plan = DistrictPlanner.generate(0, new DistrictPos(x, 0));
            if (plan.shroudGate() != null)
                continue;
            assertTrue(plan.inkTrail().isEmpty());
            checked++;
        }
    }

    @Test
    void trailsReachFarThroughTheDistrictAndThickenAtTheGate()
    {
        for (long seed : SEEDS)
        {
            for (var plan : gated(seed))
            {
                var where = plan.pos + " seed " + seed;
                var stains = plan.inkTrail();
                assertEquals(stains, DaedalusInkTrail.of(plan), where);
                assertTrue(stains.stream().mapToInt(DaedalusInkTrail.Stain::steps).max().orElse(0) > 60, "No trail runs far in " + where);
                assertTrue(stains.stream().anyMatch(stain -> stain.size() == DaedalusInkTrail.Size.POOLED), where);
                for (var stain : stains)
                {
                    if (stain.size() == DaedalusInkTrail.Size.POOLED)
                        assertTrue(stain.steps() <= DaedalusInkTrail.NEAR, where);
                    if (stain.size() == DaedalusInkTrail.Size.FAINT)
                        assertTrue(stain.steps() > DaedalusInkTrail.MIDDLE, where);
                }

                var canvases = new DaedalusAllicium.Canvases(plan);
                var spots = new HashSet<Long>();
                for (var stain : stains)
                {
                    assertTrue(spots.add(DaedalusInkTrail.key(stain.x(), stain.y(), stain.z())), "Two stains in one block in " + where);
                    assertEquals(DaedalusMaterial.AIR, canvases.get(stain.x(), stain.y(), stain.z()), where);
                    assertFalse(DaedalusWeeds.inside(DaedalusWeeds.kept(plan), stain.x(), stain.y(), stain.z()), "Ink where nothing may lie in " + where);
                }
            }
        }
    }

    @Test
    void theStainsCanBeWalkedToFromTheGatesAltarWithoutAJump()
    {
        for (var plan : gated(1234L))
        {
            var canvas = new DaedalusCanvas(DistrictPos.SIZE, DistrictPos.SIZE);
            canvas.reset(plan.pos.originX(), plan.pos.originZ());
            DistrictPainter.paint(plan, canvas);
            var walker = new DaedalusWalker(canvas, false);
            var gate = plan.shroudGate();
            walker.walkFrom(gate.worldX(0, ShroudGate.ALTAR_DEPTH + 1), gate.y(), gate.worldZ(0, ShroudGate.ALTAR_DEPTH + 1));
            for (var stain : plan.inkTrail())
            {
                if (stain.face() == 0)
                    assertTrue(walker.hasReachedWithin(stain.x() - 1, stain.y(), stain.z() - 1, stain.x() + 1, stain.y(), stain.z() + 1), plan.pos + " " + stain);
            }
        }
    }
}
