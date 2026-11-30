package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.world.item.Rarity;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/**
 * Startup registrar for the Boundless Memoriam, which a memoriam cradle grows on its owner's stored knowledge near their repository, and for the boundless
 * Knowledge Column it makes. The Boundless Archive teaches both, and cuts the growth of insight prices for good.
 */
public final class BoundlessContent
{
    public static BoundlessMemoriamItem BOUNDLESS_MEMORIAM;
    public static BoundlessColumnItem   BOUNDLESS_KNOWLEDGE_COLUMN;

    private BoundlessContent()
    {
    }

    public static void register()
    {
        BOUNDLESS_MEMORIAM = VoidHeartItems.registerItem("boundless_memoriam", properties -> new BoundlessMemoriamItem(properties.rarity(Rarity.EPIC)));
        BOUNDLESS_KNOWLEDGE_COLUMN = VoidHeartItems.registerItem("boundless_knowledge_column",
                properties -> new BoundlessColumnItem(VoidHeartBlocks.KNOWLEDGE_COLUMN, properties.rarity(Rarity.RARE)));
    }
}
