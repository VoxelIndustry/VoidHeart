package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/**
 * A Knowledge Column a Boundless Memoriam was set into, as it drops when broken. It places a boundless column, so the memoriam is never lost or got back.
 */
public class BoundlessColumnItem extends BlockItem
{
    public BoundlessColumnItem(Block block, Properties properties)
    {
        super(block, properties);
    }
}
