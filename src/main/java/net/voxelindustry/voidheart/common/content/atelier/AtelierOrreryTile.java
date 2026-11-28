package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The Great Orrery's boss, which it is drawn from: still and its sun dark until the atelier wakes. */
public class AtelierOrreryTile extends AtelierMachineTile
{
    public AtelierOrreryTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_ORRERY_TILE, pos, state);
    }
}
