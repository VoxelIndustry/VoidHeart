package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.world.phys.Vec3;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks a way found on its own terms: each leg through open air, sampled finely, and each glance on an iron face looking into open air. */
public final class RicochetChecks
{
    private static final double STEP = 0.05;
    private static final double ENDS = 0.04;

    private RicochetChecks()
    {
    }

    public static void checkPath(RicochetPath.Grid grid, RicochetPath.Path path, String what)
    {
        var points = path.points();
        for (int leg = 1; leg < points.size(); leg++)
        {
            var from = points.get(leg - 1);
            var to = points.get(leg);
            double length = from.distanceTo(to);
            var heading = to.subtract(from).normalize();
            for (double along = ENDS; along < length - ENDS; along += STEP)
            {
                var point = from.add(heading.scale(along));
                var kind = grid.at((int) Math.floor(point.x), (int) Math.floor(point.y), (int) Math.floor(point.z));
                assertThat(kind).as("the block at %s on leg %d of %s", point, leg, what).isEqualTo(RicochetPath.Kind.OPEN);
            }
        }
        for (var glance : path.glances())
        {
            assertThat(grid.at(glance.x(), glance.y(), glance.z())).as("the block of the glance at %s in %s", glance.at(), what).isEqualTo(RicochetPath.Kind.IRON);
            int[] front = { glance.x(), glance.y(), glance.z() };
            front[glance.axis()] += glance.sign();
            assertThat(grid.at(front[0], front[1], front[2])).as("the block before the glance at %s in %s", glance.at(), what).isEqualTo(RicochetPath.Kind.OPEN);
            int[] iron = { glance.x(), glance.y(), glance.z() };
            double face = glance.sign() > 0 ? iron[glance.axis()] + 1 : iron[glance.axis()];
            assertThat(RicochetPath.get(glance.at(), glance.axis())).as("the glance at %s lies on its face in %s", glance.at(), what).isEqualTo(face);
        }
    }

    public static double distanceToSegment(Vec3 point, Vec3 from, Vec3 to)
    {
        var way = to.subtract(from);
        double t = Math.clamp(point.subtract(from).dot(way) / way.lengthSqr(), 0, 1);
        return point.distanceTo(from.add(way.scale(t)));
    }
}
