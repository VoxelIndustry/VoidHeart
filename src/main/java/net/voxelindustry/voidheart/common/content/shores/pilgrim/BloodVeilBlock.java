package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.List;

/**
 * A veil of black blood falling over a throne hall's way in once its pilgrim is struck: a sheet hanging across the passage that nothing passes and nothing
 * breaks, lifted when the pilgrim falls or nobody is left alive in the hall. It falls course by course from the top of the arch down and lifts at once.
 */
public class BloodVeilBlock extends Block
{
    /** How many ticks apart each course of the veil falls. */
    public static final int COURSE_TICKS = 2;

    private static final int        BLOOD  = 0x1A0E10;
    private static final VoxelShape SHEET  = Block.box(0, 0, 7.5, 16, 16, 8.5);

    public BloodVeilBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHEET;
    }

    /** Whole, so nobody slips past the sheet at its edges. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.block();
    }

    /** How many courses a veil over these cells falls in, one for each height they span. */
    public static int courses(List<int[]> cells)
    {
        int top = cells.stream().mapToInt(cell -> cell[1]).max().orElse(0);
        int bottom = cells.stream().mapToInt(cell -> cell[1]).min().orElse(0);
        return top - bottom + 1;
    }

    /** Lets one course of the veil fall over a way in, counted from its top: the arch's crown first, the floor's course last. */
    public static void fallCourse(ServerLevel level, List<int[]> cells, int course)
    {
        int top = cells.stream().mapToInt(cell -> cell[1]).max().orElse(0);
        for (int[] cell : cells)
        {
            if (cell[1] != top - course)
                continue;
            var pos = new BlockPos(cell[0], cell[1], cell[2]);
            var there = level.getBlockState(pos);
            if (there.isAir() || there.is(ShoresContent.BLACK_BLOOD_POOL))
                level.setBlock(pos, ShoresContent.BLOOD_VEIL.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (course == 0)
        {
            int[] middle = cells.get(cells.size() / 2);
            level.playSound(null, middle[0] + 0.5, middle[1] + 0.5, middle[2] + 0.5, VoidHeartSounds.BLOOD_VEIL_FALL, SoundSource.HOSTILE, 2, 1);
        }
    }

    /** Lifts the veil off a way in at once, the blood splashing down where it hung. */
    public static void lift(ServerLevel level, List<int[]> cells)
    {
        boolean lifted = false;
        for (int[] cell : cells)
        {
            var pos = new BlockPos(cell[0], cell[1], cell[2]);
            if (!level.getBlockState(pos).is(ShoresContent.BLOOD_VEIL))
                continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(new DustParticleOptions(BLOOD, 1.6F), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.4, 0.4, 0.1, 0);
            lifted = true;
        }
        if (lifted)
        {
            int[] middle = cells.get(cells.size() / 2);
            level.playSound(null, middle[0] + 0.5, middle[1] + 0.5, middle[2] + 0.5, VoidHeartSounds.BLOOD_VEIL_LIFT, SoundSource.HOSTILE, 2, 1);
        }
    }
}
