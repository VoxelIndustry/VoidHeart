package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A patch of vein in a Void Temple's floor that breathes on {@link VeinBreath}'s clock, lifting whatever stands over it as it exhales.
 */
public class BreathingVeinBlock extends Block implements EntityBlock
{
    public BreathingVeinBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new BreathingVeinTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != VoidTempleContent.BREATHING_VEIN_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((BreathingVeinTile) tile).tick(tickLevel);
    }
}
