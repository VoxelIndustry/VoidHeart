package net.voxelindustry.voidheart.common.content.conquest.haul;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

public final class HaulContent
{
    public static Item FIRSTLIGHT;

    private HaulContent()
    {
    }

    public static void registerItems()
    {
        FIRSTLIGHT = VoidHeartItems.registerItem("firstlight", properties -> new LoreItem(properties.rarity(Rarity.EPIC), "voidheart.firstlight.lore"));
    }
}
