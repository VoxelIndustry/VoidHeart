package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;

/** A prop a renderer draws more of, a Dragoon in its cradle or a turning wheel, from the block at its first corner. */
public class AtelierDrawnPropBlock extends AtelierPropBlock implements EntityBlock
{
    protected AtelierDrawnPropBlock(Properties properties, AtelierProp prop)
    {
        super(properties, prop);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return piece(state) == 0 ? new AtelierDrawnPropTile(pos, state) : null;
    }
}
