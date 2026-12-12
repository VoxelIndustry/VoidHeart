package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block of the grille across the Precentor's gatehouse: a lattice of pale stone bars that nothing breaks, lifted course by course from the bottom by
 * {@link PrecentorGate} for whoever may pass and let down again once they have.
 */
public class PrecentorGrilleBlock extends Block
{
    /** The bars' depth across the passage, the shape picked and outlined. */
    private static final VoxelShape BARS = Block.box(0, 0, 6, 16, 16, 10);

    public PrecentorGrilleBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return BARS;
    }

    /** Whole, so nobody slips through between the bars or past them at the arch's sides. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.block();
    }
}
