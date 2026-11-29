package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.Map;

/**
 * A Knowledge Column a Boundless Memoriam was set into, as it drops when broken. It places a boundless column, so the memoriam is never lost or got back.
 */
public class BoundlessColumnItem extends BlockItem
{
    public BoundlessColumnItem(Block block, Properties properties)
    {
        super(block, properties);
    }

    /** The plain column stays the block's item, so whatever asks the block for its item never gets a boundless one. */
    @Override
    public void registerBlocks(Map<Block, Item> map, Item item)
    {
    }
}
