package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.FlyNodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields;
import net.voxelindustry.voidheart.common.content.shores.transport.TransportWard;
import net.voxelindustry.voidheart.common.energy.ley.LeyWards;

import java.util.ArrayList;
import java.util.List;

/**
 * Paths that go around the reach of every Ley Ward keeping the mob's kind out, as wraiths go around salt, creatures of the void around the transport
 * wrecked on the Shores, and Footmen around disruption fields. The wards are gathered once per search, since a
 * node's type is asked thousands of times in one. Wards the mob already stands in are left out, so it can always walk out of one.
 */
public final class WardedPaths
{
    /** How far round a field's edge a path keeps, so that cutting its corners doesn't run into it. */
    private static final double FIELD_BERTH = 1;

    private WardedPaths()
    {
    }

    public static GroundPathNavigation ground(Mob mob, Level level)
    {
        return new GroundPathNavigation(mob, level)
        {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes)
            {
                nodeEvaluator = new Walk();
                return new PathFinder(nodeEvaluator, maxVisitedNodes);
            }
        };
    }

    public static FlyingPathNavigation flying(Mob mob, Level level)
    {
        return new FlyingPathNavigation(mob, level)
        {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes)
            {
                nodeEvaluator = new Fly();
                return new PathFinder(nodeEvaluator, maxVisitedNodes);
            }
        };
    }

    /** A reach a path may not enter. */
    private interface Kept
    {
        boolean contains(double x, double y, double z);
    }

    private static List<Kept> keeping(Mob mob)
    {
        var wards = LeyWards.keepingOut(mob);
        var transport = mob instanceof VoidMonster ? TransportWard.around(mob.level(), mob.position()) : null;
        var fields = mob instanceof Footman ? DisruptionFields.in(mob.level()) : List.<DisruptionFields.Field>of();
        if (wards.isEmpty() && transport == null && fields.isEmpty())
            return List.of();
        var keeps = new ArrayList<Kept>();
        for (var ward : wards)
            keeps.add(ward::contains);
        if (transport != null)
            keeps.add((x, y, z) -> transport.wards(x, z));
        for (var field : fields)
        {
            if (!field.holds(mob.position()))
                keeps.add((x, y, z) -> field.middle().distanceToSqr(x, y, z) <= Mth.square(field.radius() + FIELD_BERTH));
        }
        return keeps;
    }

    private static boolean kept(List<Kept> keeps, int x, int y, int z)
    {
        for (var keep : keeps)
        {
            if (keep.contains(x + 0.5, y + 0.5, z + 0.5))
                return true;
        }
        return false;
    }

    private static final class Walk extends WalkNodeEvaluator
    {
        private List<Kept> keeps = List.of();

        @Override
        public void prepare(PathNavigationRegion region, Mob mob)
        {
            super.prepare(region, mob);
            keeps = keeping(mob);
        }

        @Override
        public void done()
        {
            super.done();
            keeps = List.of();
        }

        @Override
        public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob)
        {
            if (!keeps.isEmpty() && kept(keeps, x, y, z))
                return PathType.BLOCKED;
            return super.getPathTypeOfMob(context, x, y, z, mob);
        }
    }

    private static final class Fly extends FlyNodeEvaluator
    {
        private List<Kept> keeps = List.of();

        @Override
        public void prepare(PathNavigationRegion region, Mob mob)
        {
            super.prepare(region, mob);
            keeps = keeping(mob);
        }

        @Override
        public void done()
        {
            super.done();
            keeps = List.of();
        }

        @Override
        public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob)
        {
            if (!keeps.isEmpty() && kept(keeps, x, y, z))
                return PathType.BLOCKED;
            return super.getPathTypeOfMob(context, x, y, z, mob);
        }
    }
}
