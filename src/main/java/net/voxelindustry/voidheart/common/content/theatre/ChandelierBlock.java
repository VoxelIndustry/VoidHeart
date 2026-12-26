package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A chandelier of gilt and crystal hanging from its chain, drawn three blocks wide around this block, its hub, and reaching a block below it. Whoever passes
 * beneath sets it swaying, and it falls once.
 */
public class ChandelierBlock extends Block implements EntityBlock
{
    /** How far the gilt arms spread from the hub, in blocks. */
    public static final int SPREAD = 1;
    // The candles ring the hub one block out and half a block down
    private static final double CANDLE_RADIUS = 1.05;
    private static final double CANDLE_HEIGHT = -0.2;
    private static final int CANDLES = 8;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(5, 0, 5, 11, 6, 11), Block.box(7, 6, 7, 9, 16, 9));

    public ChandelierBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (random.nextInt(2) != 0)
            return;
        double angle = random.nextInt(CANDLES) * Math.PI * 2 / CANDLES;
        level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5 + Math.cos(angle) * CANDLE_RADIUS, pos.getY() + CANDLE_HEIGHT + 0.12,
                pos.getZ() + 0.5 + Math.sin(angle) * CANDLE_RADIUS, 0, 0, 0);
    }

    /**
     * Takes the chandelier off its chain and lets it hang loose, swaying, before it drops.
     */
    public static @Nullable FallingChandelier loosen(ServerLevel level, BlockPos hub)
    {
        if (!(level.getBlockState(hub).getBlock() instanceof ChandelierBlock))
            return null;
        level.setBlock(hub, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, hub, TheatreSounds.CHANDELIER_TINKLE, SoundSource.BLOCKS, 1.2F, 1);
        return FallingChandelier.hang(level, hub);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new ChandelierTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != TheatreContent.CHANDELIER_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((ChandelierTile) tile).tickServer((ServerLevel) tickLevel);
    }
}
