package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A root cell: soil the glebe has grown through, which goes back to dirt when the glebe lets it go. A bulb breaks the soil over it, swelling as it ripens,
 * and its outline takes the bulb in. It hides its neighbours' faces as soil does but lets light in, since its growth above it is lit from its own block.
 */
public class GlebeRootBlock extends GlebeCellBlock
{
    private static final VoxelShape[] SHAPES = new VoxelShape[GlebeFoliage.BULB_HEIGHT.length];

    static
    {
        for (int stage = 0; stage < SHAPES.length; stage++)
            SHAPES[stage] = Shapes.or(Shapes.block(), Block.box(3, 16, 3, 13, 16 + GlebeFoliage.BULB_HEIGHT[stage], 13));
    }

    public GlebeRootBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(STAGE)];
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state)
    {
        return Shapes.block();
    }

    @Override
    protected int getLightDampening(BlockState state)
    {
        return 1;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.block();
    }

    /** Whatever walks over a root meets its temper, since nothing stands inside it. */
    @Override
    public void stepOn(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.Entity entity)
    {
        if (level instanceof ServerLevel server)
            GlebeTempers.touch(server, pos, entity);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return true;
    }
}
