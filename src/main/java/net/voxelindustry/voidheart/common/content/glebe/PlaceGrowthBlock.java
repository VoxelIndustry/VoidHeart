package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.world.level.block.MultifaceBlock;

/** A far place's wild growth, a patch on the faces of the blocks round it, like glow lichen, that never spreads. */
public class PlaceGrowthBlock extends MultifaceBlock
{
    public final PlaceGrowth growth;

    public PlaceGrowthBlock(PlaceGrowth growth, Properties properties)
    {
        super(properties);
        this.growth = growth;
    }
}
