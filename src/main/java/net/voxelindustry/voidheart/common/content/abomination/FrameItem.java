package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.world.item.Item;

/**
 * A frame for the organ to quicken, of one size and form, bound at the altar from the drops of mobs its size.
 */
public class FrameItem extends Item
{
    private final FrameSize size;
    private final FrameForm form;

    public FrameItem(Properties properties, FrameSize size, FrameForm form)
    {
        super(properties.stacksTo(16));
        this.size = size;
        this.form = form;
    }

    public FrameSize size()
    {
        return size;
    }

    public FrameForm form()
    {
        return form;
    }
}
