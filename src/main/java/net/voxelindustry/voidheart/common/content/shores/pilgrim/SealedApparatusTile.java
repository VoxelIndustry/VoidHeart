package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;

public class SealedApparatusTile extends TileBase
{
    public SealedApparatusTile(BlockPos pos, BlockState state)
    {
        super(ShoresContent.SEALED_APPARATUS_TILE, pos, state);
    }
}
