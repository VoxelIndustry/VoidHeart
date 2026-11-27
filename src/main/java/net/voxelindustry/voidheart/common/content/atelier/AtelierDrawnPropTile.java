package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing: it is only there so a prop's renderer is drawn. */
public class AtelierDrawnPropTile extends BlockEntity
{
    public AtelierDrawnPropTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_DRAWN_PROP_TILE, pos, state);
    }
}
