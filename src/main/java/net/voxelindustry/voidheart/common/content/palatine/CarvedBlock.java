package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.world.level.block.state.BlockState;

/**
 * Stone carved with a raised band outlined by grooves, lit or dark. A band runs on into each carved neighbour, lit or dark, so a line of them draws one band across a wall, turning its corners, and the light may stop partway along it; each face shows the joins that lie in its own plane.
 */
public class CarvedBlock extends JoiningBlock
{
    public CarvedBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected boolean joinsTo(BlockState neighbour)
    {
        return neighbour.getBlock() instanceof CarvedBlock;
    }
}
