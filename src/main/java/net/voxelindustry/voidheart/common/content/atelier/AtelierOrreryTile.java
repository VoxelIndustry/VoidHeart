package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing yet: the Great Orrery is drawn from it. */
public class AtelierOrreryTile extends BlockEntity
{
    public AtelierOrreryTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_ORRERY_TILE, pos, state);
    }
}
