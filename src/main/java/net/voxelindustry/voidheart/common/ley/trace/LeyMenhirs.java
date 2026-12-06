package net.voxelindustry.voidheart.common.ley.trace;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.VoidHeartTicker;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import net.voxelindustry.voidheart.common.ley.LeyLatticeGenerator;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Raises the standing stones of {@link LeyMenhirPlan} on the ley lines crossing a chunk the first time it is generated, each on a patch
 * of ley-seared ground. Land generated before them keeps what it had. Stones only stand on ground the world made, never in water or on
 * what a player or a structure built.
 */
public final class LeyMenhirs
{
    private static final int MAX_STEP = 1;

    private LeyMenhirs()
    {
    }

    public static void onChunkGenerated(ServerLevel level, LevelChunk chunk)
    {
        var lattice = LeyLattice.get(level);
        if (lattice.isEmpty())
            return;
        var pos = chunk.getPos();
        // Placing blocks from inside the chunk load callback is unsafe, wait a tick
        VoidHeartTicker.addDelayedTask(level.getServer(), 1, () -> raise(level, lattice.get(), pos));
    }

    private static void raise(ServerLevel level, LeyLattice lattice, ChunkPos chunk)
    {
        // A chunk generated at the edge of what is loaded may already have unloaded, and it would not be new the next time it loads
        level.getChunk(chunk.x(), chunk.z());

        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        int reach = (int) LeyLatticeGenerator.MAX_EDGE_LENGTH;
        var seen = new HashSet<String>();
        for (var region : lattice.regionsAround(minX + 8, minZ + 8, reach, true))
        {
            for (var edge : region.edges())
            {
                if (edge.distanceSq(minX + 8, minZ + 8) > 24 * 24 || !seen.add(edge.from() + ":" + edge.to()))
                    continue;
                for (var menhir : LeyMenhirPlan.along(edge))
                {
                    if (menhir.x() >> 4 == chunk.x() && menhir.z() >> 4 == chunk.z())
                        raise(level, menhir);
                }
            }
        }
    }

    /**
     * Raises one stone on its seared ground where the land takes it, a step at a time, stopping where it does not.
     */
    public static void raise(ServerLevel level, LeyMenhirPlan.Menhir menhir)
    {
        // Ground this stone sears itself stays ground for its fallen piece, though seared blocks laid by anyone else are not
        var seared = new HashSet<BlockPos>();
        var foot = ground(level, menhir.x(), menhir.z(), seared);
        if (foot == null)
            return;

        for (var cell : LeyMenhirPlan.searedPatch(menhir))
        {
            var ground = ground(level, cell[0], cell[1], seared);
            if (ground == null || Math.abs(ground.getY() - foot.getY()) > MAX_STEP)
                continue;
            var searedState = seared(level.getBlockState(ground));
            if (searedState == null)
                continue;
            level.setBlock(ground, searedState, Block.UPDATE_ALL);
            seared.add(ground);
            clearPlant(level, ground.above());
        }

        var stone = VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR.defaultBlockState();
        for (int y = 1; y <= menhir.height(); y++)
        {
            if (!level.getBlockState(foot.above(y)).canBeReplaced())
                return;
            level.setBlock(foot.above(y), stone, Block.UPDATE_ALL);
        }

        if (menhir.fall() == null)
            return;
        var lying = stone.setValue(RotatedPillarBlock.AXIS, menhir.fall().getAxis());
        for (int i = 1; i <= menhir.fallen(); i++)
        {
            var column = foot.relative(menhir.fall(), i);
            var ground = ground(level, column.getX(), column.getZ(), seared);
            if (ground == null || Math.abs(ground.getY() - foot.getY()) > MAX_STEP || !level.getBlockState(ground.above()).canBeReplaced())
                return;
            level.setBlock(ground.above(), lying, Block.UPDATE_ALL);
        }
    }

    /**
     * The top block of natural ground in a column, or null where it is water, a tree or something built.
     */
    private static @Nullable BlockPos ground(ServerLevel level, int x, int z, Set<BlockPos> searedHere)
    {
        var pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        if (level.getBlockState(pos).is(Blocks.SNOW))
            pos = pos.below();
        var state = level.getBlockState(pos);
        if (!state.getFluidState().isEmpty() || !state.isFaceSturdy(level, pos, Direction.UP))
            return null;
        return isNatural(state) || seared(state) != null || searedHere.contains(pos) ? pos : null;
    }

    private static @Nullable BlockState seared(BlockState ground)
    {
        if (ground.is(BlockTags.SUBSTRATE_OVERWORLD))
            return VoidHeartBlocks.LEY_SEARED_SOIL.defaultBlockState();
        if (ground.is(BlockTags.SAND))
            return VoidHeartBlocks.LEY_SEARED_SAND.defaultBlockState();
        if (ground.is(BlockTags.BASE_STONE_OVERWORLD))
            return VoidHeartBlocks.LEY_SEARED_STONE.defaultBlockState();
        return null;
    }

    private static boolean isNatural(BlockState state)
    {
        return state.is(BlockTags.TERRACOTTA) || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.CLAY);
    }

    private static void clearPlant(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!state.isAir() && state.canBeReplaced() && state.getFluidState().isEmpty())
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}
