package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

/**
 * The surf's black glass. On the Shores, glass with its top open to the tide of nothing soaks into tide glass while the tide covers it, on random ticks,
 * so a high tide turns most of what it lies over; glass carried there and laid on the strand soaks the same.
 */
public class BlackGlassBlock extends Block
{
    public BlackGlassBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (soaks(level, pos))
        {
            level.setBlockAndUpdate(pos, ShoresContent.TIDE_GLASS.defaultBlockState());
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.4F, 0.5F + random.nextFloat() * 0.2F);
        }
    }

    public static boolean soaks(ServerLevel level, BlockPos pos)
    {
        if (level.dimension() != VoidShores.WORLD_KEY || !level.getBlockState(pos).is(ShoresContent.BLACK_GLASS))
            return false;
        var above = pos.above();
        if (level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN))
            return false;
        return ShoresTide.coversBlockTop(level.getGameTime() + ShoresClocks.get(level.getServer()).tideShift(), pos.getY(), pos.getZ());
    }
}
