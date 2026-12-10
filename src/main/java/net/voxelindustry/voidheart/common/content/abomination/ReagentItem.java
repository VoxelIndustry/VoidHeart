package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.world.item.Item;

/**
 * What a maker cuts from a body to give a creature one part: laid in the organ beside its frame, it is played into the making.
 */
public class ReagentItem extends Item
{
    private final AbominationPart part;

    public ReagentItem(Properties properties, AbominationPart part)
    {
        super(properties);
        this.part = part;
    }

    public AbominationPart part()
    {
        return part;
    }
}
