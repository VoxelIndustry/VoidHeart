package net.voxelindustry.voidheart.common.content.coalescence;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Essence pressed into matter and bound onto a Boundless Vessel. Placed, it stands as the full vessel it was taken from.
 */
public class CoalescedEssenceItem extends BlockItem
{
    private final VesselFill fill;

    public CoalescedEssenceItem(Block vessel, VesselFill fill, Properties properties)
    {
        super(vessel, properties);
        this.fill = fill;
    }

    public VesselFill fill()
    {
        return fill;
    }

    /** The empty vessel's own item stays the block's item, so recipes and the creative tab never take a coalesced one for it. */
    @Override
    public void registerBlocks(Map<Block, Item> map, Item item)
    {
    }

    @Override
    protected @Nullable BlockState getPlacementState(BlockPlaceContext context)
    {
        var state = super.getPlacementState(context);
        return state == null ? null : state.setValue(BoundlessVesselBlock.FILL, fill);
    }
}
