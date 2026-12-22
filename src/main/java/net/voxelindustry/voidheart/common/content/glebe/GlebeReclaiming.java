package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.invasion.Breaches;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.RibPlan;
import org.jspecify.annotations.Nullable;

import java.util.function.LongToIntFunction;

/**
 * A ripe Overgrows strain living on seep takes ground back from the flesh beside it, a column at a time, as {@link Glebe#reclaimers} picks its cells: the
 * flesh in the ground turns to dirt, as deep as it was taken, and the veins over it go, leaving the glebe soil to spread onto. The breach takes such ground
 * again like any other it lost. The ground its ribs stand in is never given back, nor its raft on the water, so no glebe closes a breach.
 */
final class GlebeReclaiming
{
    private GlebeReclaiming()
    {
    }

    /** The most blocks taking one column back changes: its ground, and what grew on it. */
    static final int COLUMN = FleshBlocks.DEPTH + 1;

    /** Takes the column beside a cell picked for it back, and says how many blocks that changed: none when the cell is gone or no flesh lies on the side tried. */
    static int reclaim(ServerLevel level, GlebeState state, long position)
    {
        var cell = state.glebe().cell(position);
        if (cell == null)
            return 0;
        var genome = state.glebe().planting(cell.planting()).genome();
        // Another strain may have taken the cell while it waited its turn
        if (genome.expressed(Locus.RIVALRY) != Allele.OVERGROWS || genome.expressed(Locus.FEED) != Allele.SEEP)
            return 0;
        var surface = surfaceBeside(level, foot(BlockPos.of(position), genome.expressed(Locus.HABIT)), Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom()));
        return surface == null ? 0 : turn(level, surface);
    }

    /** Has the cells waiting take their columns back, first come first, while the budget still holds a whole column; the rest wait on. */
    static void drain(LongLinkedOpenHashSet waiting, int budget, LongToIntFunction reclaim)
    {
        while (budget >= COLUMN && !waiting.isEmpty())
            budget -= reclaim.applyAsInt(waiting.removeFirstLong());
    }

    /** Where the ground under a cell of the habit ends, the block over it: the cell itself, but for a canopy's hanging and a root's lying in the soil. */
    private static BlockPos foot(BlockPos cell, Allele habit)
    {
        return switch (habit.kind())
        {
            case CANOPY -> cell.below(LevelGlebeGround.CANOPY_HEIGHT - 1);
            case ROOT -> cell.above();
            default -> cell;
        };
    }

    /** The top of the flesh in the ground on that side, no more than a block higher or lower, or null where none lies open or it isn't to be taken. */
    private static @Nullable BlockPos surfaceBeside(ServerLevel level, BlockPos foot, Direction side)
    {
        var beside = foot.relative(side);
        if (!level.isLoaded(beside) || ribbed(level, beside))
            return null;
        for (int up = 0; up >= -2; up--)
        {
            var at = beside.above(up);
            if (GlebeFeeds.inGround(level.getBlockState(at)))
                return opensOver(level.getBlockState(at.above())) ? at : null;
        }
        return null;
    }

    private static boolean ribbed(ServerLevel level, BlockPos pos)
    {
        var breach = Breaches.nearest(level, pos.getX() + 0.5, pos.getZ() + 0.5);
        if (breach == null)
            return false;
        double dx = pos.getX() - breach.x();
        double dz = pos.getZ() - breach.z();
        return dx * dx + dz * dz <= RibPlan.GROUND_REACH * RibPlan.GROUND_REACH;
    }

    private static boolean growth(BlockState state)
    {
        return state.is(InvasionContent.BREACH_VEIN) || state.is(InvasionContent.BREACH_PUSTULE);
    }

    private static boolean opensOver(BlockState state)
    {
        return state.isAir() || growth(state);
    }

    private static int turn(ServerLevel level, BlockPos surface)
    {
        var flesh = level.getBlockState(surface);
        int changed = 0;
        if (growth(level.getBlockState(surface.above())))
        {
            level.setBlock(surface.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            changed++;
        }
        var at = surface;
        for (int depth = 0; depth < FleshBlocks.DEPTH && GlebeFeeds.inGround(level.getBlockState(at)); depth++, changed++, at = at.below())
            level.setBlock(at, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, flesh), surface.getX() + 0.5, surface.getY() + 1.1, surface.getZ() + 0.5, 12,
                0.3, 0.1, 0.3, 0.05);
        level.playSound(null, surface, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.8F, 0.6F + level.getRandom().nextFloat() * 0.2F);
        return changed;
    }
}
