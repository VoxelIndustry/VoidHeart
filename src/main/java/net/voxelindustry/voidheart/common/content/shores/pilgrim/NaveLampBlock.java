package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One of the Lamplighter's lamps, a cage of verdigrised bronze on a stand of the hall's stone. Its flame is out, guttering or burning low to full, as
 * {@link LamplighterPattern} names them, and gives light by it. Its keeper snuffs it and a player kindles it again ({@link Lamplighter}); nothing breaks
 * it.
 */
public class NaveLampBlock extends Block
{
    public static final IntegerProperty FLAME = IntegerProperty.create("flame", LamplighterPattern.OUT, LamplighterPattern.FULL);

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 10, 13), Block.box(2.5, 10, 2.5, 13.5, 11.5, 13.5), Block.box(4.5, 11.5, 4.5, 11.5, 13, 11.5), Block.box(7, 13, 7, 9, 15, 9));
    /** Where its wick stands in the block, for smoke and sparks. */
    public static final double      WICK  = 3 / 16.0;

    public NaveLampBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FLAME, LamplighterPattern.FULL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FLAME);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    public static int light(BlockState state)
    {
        return LamplighterPattern.light(state.getValue(FLAME));
    }

    /** Whether it lights the floor round it: any flame does, a guttering one too until it is snuffed. */
    public static boolean lit(BlockState state)
    {
        return state.getValue(FLAME) > LamplighterPattern.OUT;
    }

    /** A guttering flame smokes. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(FLAME) == LamplighterPattern.GUTTERING && random.nextInt(2) == 0)
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.2, pos.getY() + WICK + 0.35,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.2, 0, 0.02, 0);
    }
}
