package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The black ice that holds the Rime Bastion's ruins together. Slippery like ice, but no heat melts it and breaking it leaves no water, so the dungeon
 * keeps the shape it was built in. Now and then an edge facing the onlooker catches a glint.
 */
public class VoidIceBlock extends HalfTransparentBlock
{
    public VoidIceBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        RimeEffects.glint(state, level, pos, random);
    }
}
