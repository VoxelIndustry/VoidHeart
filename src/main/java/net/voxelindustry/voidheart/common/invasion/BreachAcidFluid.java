package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * The bile a breach's tentacles pour into their hollows: murky green-yellow, faintly glowing, bubbling and steaming. It never makes more of itself, runs
 * only a block or two, and can't be picked up.
 */
public abstract class BreachAcidFluid extends FlowingFluid
{
    private static final int MIST_COLOR = 0xB8C83A;

    @Override
    public Fluid getFlowing()
    {
        return InvasionContent.ACID_FLOWING;
    }

    @Override
    public Fluid getSource()
    {
        return InvasionContent.ACID;
    }

    @Override
    public Item getBucket()
    {
        return Items.AIR;
    }

    @Override
    protected boolean canConvertToSource(ServerLevel level)
    {
        return false;
    }

    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state)
    {
        Block.dropResources(state, level, pos, state.hasBlockEntity() ? level.getBlockEntity(pos) : null);
    }

    @Override
    protected int getSlopeFindDistance(LevelReader level)
    {
        return 2;
    }

    @Override
    protected int getDropOff(LevelReader level)
    {
        return 3;
    }

    @Override
    public int getTickDelay(LevelReader level)
    {
        return 15;
    }

    @Override
    protected float getExplosionResistance()
    {
        return 100;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction)
    {
        return direction == Direction.DOWN && !isSame(fluid);
    }

    @Override
    public boolean isSame(Fluid fluid)
    {
        return fluid == InvasionContent.ACID || fluid == InvasionContent.ACID_FLOWING;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state)
    {
        return InvasionContent.BREACH_ACID.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    /**
     * Whether the pool at a spot belongs to a gathering breach and so churns, answered by the client, which alone knows the stages from afar.
     */
    public static java.util.function.Predicate<BlockPos> CHURNING = pos -> false;
    // How many times as often a churning pool bubbles
    private static final int CHURN = 4;

    /**
     * Slow bubbles rise and pop on its surface, with a little sickly mist hanging over it, many more over a gathering breach's pools.
     */
    @Override
    protected void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random)
    {
        if (!state.isSource() || !level.getBlockState(pos.above()).isAir())
            return;
        // A gathering breach's pools digest, and churn: they bubble several times as often
        if (CHURNING.test(pos))
            for (int i = 0; i < CHURN - 1; i++)
                if (random.nextInt(14) == 0)
                    level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + random.nextDouble(), pos.getY() + 0.9, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
        if (random.nextInt(14) == 0)
        {
            level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + random.nextDouble(), pos.getY() + 0.9, pos.getZ() + random.nextDouble(), 0, 0.01, 0);
            if (random.nextInt(4) == 0)
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.15F,
                        0.5F + random.nextFloat() * 0.3F, false);
        }
        if (random.nextInt(30) == 0)
            level.addParticle(new DustParticleOptions(MIST_COLOR, 1.6F), pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(),
                    0, 0.02, 0);
    }

    public static class Source extends BreachAcidFluid
    {
        @Override
        public int getAmount(FluidState state)
        {
            return 8;
        }

        @Override
        public boolean isSource(FluidState state)
        {
            return true;
        }
    }

    public static class Flowing extends BreachAcidFluid
    {
        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder)
        {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public int getAmount(FluidState state)
        {
            return state.getValue(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state)
        {
            return false;
        }
    }
}
