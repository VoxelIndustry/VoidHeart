package net.voxelindustry.voidheart.common.content.shores.window;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;

/** Holds nothing: it is only there for {@code TideWindowRender} to draw its pane's starry dark. */
public class TideWindowTile extends BlockEntity
{
    public TideWindowTile(BlockPos pos, BlockState state)
    {
        super(ShoresContent.TIDE_WINDOW_TILE, pos, state);
    }

    /** The pane is gone however it was taken, neighbours told or not, so no table looks through it after. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel server)
            TideWindows.get(server).remove(pos);
        super.preRemoveSideEffects(pos, state);
    }
}
