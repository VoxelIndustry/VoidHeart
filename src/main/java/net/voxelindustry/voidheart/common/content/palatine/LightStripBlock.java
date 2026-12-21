package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.world.level.block.state.BlockState;

/**
 * A slot of dark glass with a fine filament of light threaded through it. The filament runs on into each strip beside it, so a line of strips draws
 * one thin line however wide it is laid; each face shows the joins that lie in its own plane.
 */
public class LightStripBlock extends JoiningBlock
{
    public LightStripBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected boolean joinsTo(BlockState neighbour)
    {
        return neighbour.getBlock() instanceof LightStripBlock;
    }
}
