package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/** How an Espalier gets about: any way along its plane or across it without turning, and never under a roof its crown wouldn't clear. */
final class EspalierWalk
{
    private EspalierWalk()
    {
    }

    /** Goes where it is told whichever way it faces. */
    static final class Control extends MoveControl<Espalier>
    {
        Control(Espalier tree)
        {
            super(tree);
        }

        @Override
        public void tick()
        {
            if (operation != Operation.MOVE_TO)
            {
                mob.setSpeed(0);
                mob.setXxa(0);
                return;
            }
            operation = Operation.WAIT;
            double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ(), far = Math.sqrt(dx * dx + dz * dz);
            float speed = (float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
            mob.setSpeed(speed);
            if (far < 1.0E-3)
            {
                mob.setZza(0);
                mob.setXxa(0);
                return;
            }
            float cos = Mth.cos(mob.getYRot() * Mth.DEG_TO_RAD), sin = Mth.sin(mob.getYRot() * Mth.DEG_TO_RAD);
            mob.setZza((float) ((dz * cos - dx * sin) / far) * speed);
            mob.setXxa((float) ((dx * cos + dz * sin) / far) * speed);
        }
    }

    static final class Navigation extends GroundPathNavigation
    {
        Navigation(Espalier tree, Level level)
        {
            super(tree, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes)
        {
            nodeEvaluator = new Evaluator();
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    /** Its box is only as tall as its trunk stands clear of leaves, which it goes through; anything harder over that shuts its way. */
    private static final class Evaluator extends WalkNodeEvaluator
    {
        private static final int TALL = Mth.ceil(EspalierShape.EYE);

        @Override
        public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob)
        {
            var type = super.getPathTypeOfMob(context, x, y, z, mob);
            if (type == PathType.BLOCKED || type == PathType.OPEN)
                return type;
            var at = new BlockPos.MutableBlockPos();
            for (int up = entityHeight; up < TALL; up++)
            {
                at.set(x, y + up, z);
                var state = context.getBlockState(at);
                if (!state.is(BlockTags.LEAVES) && !state.getCollisionShape(context.level(), at).isEmpty())
                    return PathType.BLOCKED;
            }
            return type;
        }
    }
}
