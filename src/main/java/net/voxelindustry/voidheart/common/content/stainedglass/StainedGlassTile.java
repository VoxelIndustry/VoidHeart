package net.voxelindustry.voidheart.common.content.stainedglass;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;

/** The first tile of a stained glass window, which has the whole window's light drawn. It keeps nothing. */
public class StainedGlassTile extends TileBase
{
    public StainedGlassTile(BlockPos pos, BlockState state)
    {
        super(StainedGlassContent.TILE, pos, state);
    }
}
