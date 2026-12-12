package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * One of the Tallyman's tally stones, a block of the hall's pale stone cut with tally marks on a stand of ashlar. Lit, its marks glow green and a player
 * marked by its keeper strikes their count off by standing at it; then it goes dark a while ({@link Tallyman}). Nothing breaks it.
 */
public class TallyStoneBlock extends Block
{
    public static final BooleanProperty LIT   = BooleanProperty.create("lit");
    /** The light a lit stone gives. */
    public static final int             LIGHT = 6;
    private static final int            GLINT = 0x9CF6B5;

    public TallyStoneBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT);
    }

    public static int light(BlockState state)
    {
        return state.getValue(LIT) ? LIGHT : 0;
    }

    /** A lit stone's marks glint now and then. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT) || random.nextInt(4) != 0)
            return;
        var side = net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(random);
        double x = pos.getX() + 0.5 + side.getStepX() * 0.52 + (side.getStepX() == 0 ? (random.nextDouble() - 0.5) * 0.7 : 0);
        double z = pos.getZ() + 0.5 + side.getStepZ() * 0.52 + (side.getStepZ() == 0 ? (random.nextDouble() - 0.5) * 0.7 : 0);
        level.addParticle(new DustParticleOptions(GLINT, 0.5F), x, pos.getY() + 0.2 + random.nextDouble() * 0.6, z, 0, 0.01, 0);
    }
}
