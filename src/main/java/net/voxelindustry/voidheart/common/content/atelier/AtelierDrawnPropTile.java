package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** What a prop's renderer draws from: a cradled Dragoon, or a flywheel that turns once the atelier wakes. */
public class AtelierDrawnPropTile extends AtelierMachineTile
{
    public AtelierDrawnPropTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_DRAWN_PROP_TILE, pos, state);
    }
}
