package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds the way a walled-in machine would take if it could kick through what may be broken, and the first wall on it. What nothing breaks, as the fort's
 * shell, its doors and shutters, still bars it, and open ground is always taken over a wall where there is any.
 */
public final class BreachPath
{
    /** How many blocks further a machine walks rather than kick through one. */
    private static final float WALL_COST = 8;

    /**
     * A wall to kick.
     *
     * @param stand where the machine stands to kick it, the lowest corner of the blocks it takes up
     * @param way   the way it kicks
     * @param wall  the blocks in the way there, highest first
     */
    public record Breach(BlockPos stand, Direction way, List<BlockPos> wall)
    {
    }

    private BreachPath()
    {
    }

    /** @return the first wall between a machine and a place, or null if kicking through walls doesn't bring it there or there is none in the way */
    public static @Nullable Breach find(ServerLevel level, Mob mob, BlockPos to, boolean opensDoors)
    {
        var evaluator = new Evaluator();
        evaluator.setCanFloat(true);
        var path = path(level, mob, to, opensDoors, evaluator);
        if (path == null || !path.canReach())
            return null;
        for (int i = 1; i < path.getNodeCount(); i++)
        {
            var wall = evaluator.walls.get(path.getNodePos(i));
            if (wall == null)
                continue;
            var stand = path.getNodePos(i - 1);
            var node = path.getNodePos(i);
            var way = Direction.getApproximateNearest(node.getX() - stand.getX(), 0, node.getZ() - stand.getZ());
            return new Breach(stand, way, wall);
        }
        return null;
    }

    /**
     * Asked apart from the machine's own navigation, which would take the place for where it is going and hold on to the path it follows now.
     *
     * @return whether a machine can walk to a place without kicking anything down
     */
    public static boolean isOpen(ServerLevel level, Mob mob, BlockPos to, boolean opensDoors)
    {
        var evaluator = new WalkNodeEvaluator();
        evaluator.setCanFloat(mob.getNavigation().canFloat());
        var path = path(level, mob, to, opensDoors, evaluator);
        return path != null && path.canReach();
    }

    private static @Nullable Path path(ServerLevel level, Mob mob, BlockPos to, boolean opensDoors, WalkNodeEvaluator evaluator)
    {
        evaluator.setCanPassDoors(true);
        evaluator.setCanOpenDoors(opensDoors);
        float range = (float) mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        int around = (int) range + 8;
        var from = mob.blockPosition();
        var region = new PathNavigationRegion(level, from.offset(-around, -around, -around), from.offset(around, around, around));
        return new PathFinder(evaluator, (int) (range * 16)).findPath(region, mob, Set.of(to), range, 1, 1);
    }

    /** @return whether a block stands in a machine's way and gives to a kick */
    public static boolean gives(BlockGetter level, BlockPos pos, BlockState state)
    {
        return state.getDestroySpeed(level, pos) >= 0 && !state.getCollisionShape(level, pos).isEmpty();
    }

    /** Walks as any machine does, and through walls that give where it can't. */
    static final class Evaluator extends WalkNodeEvaluator
    {
        /** The blocks in the way at each place that takes a kick to stand in, and the nodes there. */
        private final Map<BlockPos, List<BlockPos>> walls = new HashMap<>();
        private final Map<BlockPos, Node>           nodes = new HashMap<>();
        /** The places the search has gone on from. Opened again, one could be come to from a place it led to, and the way back would go round forever. */
        private final Set<Node> expanded = new HashSet<>();
        /** Set while it looks for a step up onto a block, which it never kicks the one over it to take. */
        private boolean climbing;

        @Override
        public int getNeighbors(Node[] neighbors, Node pos)
        {
            expanded.add(pos);
            return super.getNeighbors(neighbors, pos);
        }

        @Override
        protected @Nullable Node findAcceptedNode(int x, int y, int z, int jumpSize, double nodeHeight, Direction travelDirection, PathType blockPathTypeCurrent)
        {
            if (climbing)
                return super.findAcceptedNode(x, y, z, jumpSize, nodeHeight, travelDirection, blockPathTypeCurrent);
            var pos = new BlockPos(x, y, z);
            var known = nodes.get(pos);
            if (known != null)
                return known;
            // Where it stands may be a wall it will have kicked through by then, which no longer holds it back
            climbing = true;
            var open = super.findAcceptedNode(x, y, z, jumpSize, nodeHeight, travelDirection, PathType.WALKABLE);
            climbing = false;
            if (open != null && open.costMalus >= 0 && !open.closed)
                return open;
            // The place it starts from may be blocked itself, but is no wall to come back to
            var node = getNode(x, y, z);
            if (expanded.contains(node))
                return open;
            var wall = wallAt(pos);
            if (wall.isEmpty())
                return open;
            node.type = PathType.WALKABLE;
            node.costMalus = WALL_COST;
            // Closed so far only as a place nobody walks into, such as a shut door
            node.closed = false;
            nodes.put(pos, node);
            walls.put(pos, wall);
            return node;
        }

        /** Vanilla lets a mob in a blocked place go on through others, too deep a fall among them. What it may go through here is a wall, which has a cost. */
        @Override
        protected boolean isNeighborValid(@Nullable Node neighbor, Node current)
        {
            return neighbor != null && !neighbor.closed && neighbor.costMalus >= 0;
        }

        /** It kicks straight ahead, so it comes at a wall square on. */
        @Override
        protected boolean isDiagonalValid(@Nullable Node diagonal)
        {
            return false;
        }

        /** @return what has to go for the machine to stand at a place, highest first, or nothing if some of it never gives or it would not stand there */
        private List<BlockPos> wallAt(BlockPos pos)
        {
            var level = currentContext.level();
            var wall = new ArrayList<BlockPos>();
            for (int dy = entityHeight - 1; dy >= 0; dy--)
            {
                for (int dx = 0; dx < entityWidth; dx++)
                {
                    for (int dz = 0; dz < entityDepth; dz++)
                    {
                        var at = pos.offset(dx, dy, dz);
                        var type = getPathType(currentContext, at.getX(), at.getY(), at.getZ());
                        if (mob.getPathfindingMalus(type) >= 0 || type == PathType.DOOR_WOOD_CLOSED && canOpenDoors())
                            continue;
                        if (!gives(level, at, level.getBlockState(at)))
                            return List.of();
                        wall.add(at);
                    }
                }
            }
            var floor = pos.below();
            return level.getBlockState(floor).getCollisionShape(level, floor).isEmpty() ? List.of() : List.copyOf(wall);
        }
    }
}
