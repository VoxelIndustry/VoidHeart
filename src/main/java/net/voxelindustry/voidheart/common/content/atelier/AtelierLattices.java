package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where a tube lattice's blocks stand and how it is put up and taken down. Its blocks run from its master to the right of its front, seen from
 * in front of it, and up.
 */
public final class AtelierLattices
{
    private AtelierLattices()
    {
    }

    public static BlockPos cell(BlockPos master, Direction facing, int column, int row)
    {
        return master.relative(facing.getClockWise(), column).above(row);
    }

    /** @return the world place of a point in the lattice's own space, whose origin is the master block's lower corner on its left */
    public static Vec3 world(BlockPos master, Direction facing, double x, double y, double z)
    {
        var right = facing.getClockWise();
        double offset = x - 0.5;
        return new Vec3(master.getX() + 0.5 + offset * right.getStepX() + z * facing.getStepX(), master.getY() + y,
                master.getZ() + 0.5 + offset * right.getStepZ() + z * facing.getStepZ());
    }

    /**
     * Puts a lattice up, shut, its master last so it finds the rest standing. Closing, it starts from open and first moves anyone standing in its
     * doorway out to the side they stand on.
     */
    public static void place(Level level, BlockPos master, TubeLatticeBlock block, Direction facing, boolean closing)
    {
        var lattice = block.lattice();
        if (closing)
            pushOut(level, new AABB(world(master, facing, 0, 0, -0.5), world(master, facing, lattice.width, lattice.height, 0.5)), world(master, facing, 0, 0, 0), facing);
        var body = block.defaultBlockState().setValue(TubeLatticeBlock.FACING, facing);
        for (int column = 0; column < lattice.width; column++)
        {
            for (int row = 0; row < lattice.height; row++)
            {
                if (column != 0 || row != 0)
                    level.setBlock(cell(master, facing, column, row), body, Block.UPDATE_ALL);
            }
        }
        level.setBlock(master, body.setValue(TubeLatticeBlock.MASTER, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(master) instanceof TubeLatticeTile tile)
        {
            if (closing)
                tile.close(level.getGameTime());
            else
                tile.standShut();
        }
    }

    /** Clears the doorway, the master last. */
    public static void remove(Level level, BlockPos master, BlockState state)
    {
        if (!(state.getBlock() instanceof TubeLatticeBlock block))
            return;
        var facing = state.getValue(TubeLatticeBlock.FACING);
        var lattice = block.lattice();
        for (int column = 0; column < lattice.width; column++)
        {
            for (int row = 0; row < lattice.height; row++)
            {
                var at = cell(master, facing, column, row);
                if ((column != 0 || row != 0) && level.getBlockState(at).is(block))
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(master, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** @return the master of the nearest lattice of that kind within reach, or null */
    public static BlockPos find(Level level, BlockPos near, int reach, TubeLatticeBlock kind)
    {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var at : BlockPos.betweenClosed(near.offset(-reach, -reach, -reach), near.offset(reach, reach, reach)))
        {
            var state = level.getBlockState(at);
            if (!state.is(kind) || !state.getValue(TubeLatticeBlock.MASTER))
                continue;
            double distance = at.distSqr(near);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = at.immutable();
            }
        }
        return best;
    }

    /**
     * Moves whoever stands in a doorway out of it, to the side they stand on.
     *
     * @param plane any point on the doorway's middle, across which its sides are told apart
     */
    static void pushOut(Level level, AABB box, Vec3 plane, Direction facing)
    {
        for (Entity entity : level.getEntities((Entity) null, box, entity -> !entity.isSpectator()))
        {
            var side = entity.position().subtract(plane);
            double ahead = side.x * facing.getStepX() + side.z * facing.getStepZ();
            var away = ahead >= 0 ? facing : facing.getOpposite();
            double push = 1 - Math.abs(ahead) + entity.getBbWidth() / 2;
            entity.teleportTo(entity.getX() + away.getStepX() * push, entity.getY(), entity.getZ() + away.getStepZ() * push);
        }
    }
}
