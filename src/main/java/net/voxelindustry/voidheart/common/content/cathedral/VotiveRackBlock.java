package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An iron rack of votive candles. While it burns, a Fallen Elder near it raises more Novices, and faster ({@link VotiveRacks}); the flames bend toward
 * the Elder and flare blue as it draws on them. A player snuffs it with an empty hand, and a snuffed rack stays dark.
 */
public class VotiveRackBlock extends Block
{
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** The block event that flares the rack toward an Elder; its parameter is the way to the Elder, in 256ths of a turn. */
    public static final int FLARE = 1;
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 4, 3, 4, 5), Block.box(13, 0, 4, 14, 4, 5), Block.box(2, 0, 11, 3, 4, 12), Block.box(13, 0, 11, 14, 4, 12),
            Block.box(2, 4, 4, 14, 5, 12), Block.box(2, 5, 4, 14, 6, 5), Block.box(3, 5, 5, 12.5, 8, 10.5));
    /** Where the candle tips stand on the rack, in sixteenths: x, y, z. */
    private static final double[][] WICKS = { { 4, 8, 6 }, { 7, 9, 6 }, { 10, 8, 6 }, { 5.5, 7, 9.5 }, { 8.5, 8, 9.5 }, { 11.5, 7, 9.5 } };

    public VotiveRackBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!state.getValue(LIT))
            return InteractionResult.PASS;
        if (level instanceof ServerLevel server)
        {
            server.setBlockAndUpdate(pos, state.setValue(LIT, false));
            server.playSound(null, pos, CathedralSounds.VOTIVE_SNUFF, SoundSource.BLOCKS, 1, 1);
            for (var wick : WICKS)
                server.sendParticles(ParticleTypes.SMOKE, pos.getX() + wick[0] / 16, pos.getY() + wick[1] / 16 + 0.1, pos.getZ() + wick[2] / 16, 2, 0.02, 0.05, 0.02, 0.01);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT))
            return;
        var wick = WICKS[random.nextInt(WICKS.length)];
        level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + wick[0] / 16, pos.getY() + wick[1] / 16 + 0.08, pos.getZ() + wick[2] / 16, 0, 0, 0);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param)
    {
        if (id != FLARE)
            return false;
        if (level.isClientSide())
        {
            double turn = param / 256.0 * Math.PI * 2;
            var random = level.getRandom();
            for (var wick : WICKS)
            {
                for (int i = 0; i < 3; i++)
                    level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + wick[0] / 16, pos.getY() + wick[1] / 16 + 0.1, pos.getZ() + wick[2] / 16,
                            Math.cos(turn) * (0.06 + random.nextDouble() * 0.06), 0.02, Math.sin(turn) * (0.06 + random.nextDouble() * 0.06));
            }
            level.playLocalSound(pos, CathedralSounds.VOTIVE_FLARE, SoundSource.BLOCKS, 0.9F, 0.9F + random.nextFloat() * 0.2F, false);
        }
        return true;
    }
}
