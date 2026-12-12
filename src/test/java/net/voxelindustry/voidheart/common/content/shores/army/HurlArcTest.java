package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HurlArcTest
{
    /** Flies a throw as the entity does, falling faster by gravity each tick before it moves, and returns where it is after the ticks the throw takes. */
    private static Vec3[] fly(Vec3 from, Vec3 to)
    {
        var motion = HurlArc.launch(from, to);
        int ticks = HurlArc.ticks(from, to);
        var path = new Vec3[ticks + 1];
        path[0] = from;
        var at = from;
        for (int tick = 1; tick <= ticks; tick++)
        {
            motion = motion.subtract(0, HurlArc.GRAVITY, 0);
            at = at.add(motion);
            path[tick] = at;
        }
        return path;
    }

    @Test
    void aThrowLandsWhereItWasAimed()
    {
        var from = new Vec3(0.5, 66.4, 0.5);
        for (var to : new Vec3[] { new Vec3(7.5, 64, 0.5), new Vec3(-10, 64, 14), new Vec3(16.2, 70, -16.8), new Vec3(3, 58, 23), new Vec3(0.5, 64, 24.5) })
        {
            var path = fly(from, to);
            var end = path[path.length - 1];
            assertThat(end.x).as("x landing at %s", to).isCloseTo(to.x, within(1.0E-6));
            assertThat(end.y).as("y landing at %s", to).isCloseTo(to.y, within(1.0E-6));
            assertThat(end.z).as("z landing at %s", to).isCloseTo(to.z, within(1.0E-6));
        }
    }

    @Test
    void aNearThrowTakesTheLeastTimeAndAFarOneCrossesTheGroundAtItsPace()
    {
        var from = new Vec3(0.5, 66.4, 0.5);
        assertThat(HurlArc.ticks(from, new Vec3(7.5, 64, 0.5))).isEqualTo(12);
        assertThat(HurlArc.ticks(from, new Vec3(0.5, 60, 24.5))).isEqualTo(30);
        assertThat(HurlArc.ticks(from, new Vec3(12.5, 70, 16.5))).isEqualTo(25);
    }

    @Test
    void aThrowArcsOverTheGroundBetweenAndNeverRisesOutOfSight()
    {
        var from = new Vec3(0, 66, 0);
        for (double range = HurlArc.REACH_LEAST; range <= HurlArc.REACH_MOST; range += 1)
        {
            var to = new Vec3(range, 64, 0);
            var path = fly(from, to);
            double highest = Double.NEGATIVE_INFINITY;
            for (var at : path)
                highest = Math.max(highest, at.y);
            // Lobbed, bowing well over the straight line from the hands to the target at its middle, but never so high a player loses it overhead
            var middle = path[path.length / 2];
            double line = from.y + (to.y - from.y) * (middle.x - from.x) / (to.x - from.x);
            assertThat(middle.y - line).as("bow at range %.0f", range).isGreaterThan(0.8);
            assertThat(highest - from.y).as("rise at range %.0f", range).isLessThan(8);
            // And it crosses the ground at its pace, so a player sees it coming from as far as it is thrown
            assertThat(path.length - 1).isGreaterThanOrEqualTo(HurlArc.LEAST);
        }
    }
}
