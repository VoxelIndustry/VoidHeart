package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The brass boss in the crown of the Orrery Hall's dome, which the Great Orrery hangs from. */
public class AtelierOrreryBlock extends Block implements EntityBlock
{
    public AtelierOrreryBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AtelierOrreryTile(pos, state);
    }
}
