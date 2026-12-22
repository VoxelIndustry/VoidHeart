package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A weed come up between two strains of one planter, twined of both and tinted by what each feeds on. The glebe's saved data keeps the cross it carries,
 * which a sickle cuts it for; broken otherwise, it is lost.
 */
public class HedgeCrossBlock extends VegetationBlock
{
    /** The feeds of the two strains it came up between, as their places in {@link Allele#of}, which tint its two halves. */
    public static final IntegerProperty MOTHER = IntegerProperty.create("mother", 0, Allele.of(Locus.FEED).size() - 1);
    public static final IntegerProperty FATHER = IntegerProperty.create("father", 0, Allele.of(Locus.FEED).size() - 1);

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public HedgeCrossBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(MOTHER, 0).setValue(FATHER, 0));
    }

    static BlockState between(Genome mother, Genome father)
    {
        var feeds = Allele.of(Locus.FEED);
        return GlebeContent.HEDGE_CROSS.defaultBlockState().setValue(MOTHER, feeds.indexOf(mother.expressed(Locus.FEED)))
                .setValue(FATHER, feeds.indexOf(father.expressed(Locus.FEED)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(MOTHER, FATHER);
    }

    /** It stands wherever a cell lay, built floors by a Trellis included. */
    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos)
    {
        return state.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved)
    {
        if (!level.getBlockState(pos).is(this) && GlebeState.growsIn(level))
            GlebeState.get(level).hedgeGone(pos);
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }
}
