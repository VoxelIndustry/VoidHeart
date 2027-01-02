package net.voxelindustry.voidheart.common.content.body;

import net.minecraft.world.item.Item;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

public final class BodyContent
{
    public static Item FAR_HAND, SHED_SKIN, BEARING, UNFINISHED_FLESH;

    private BodyContent()
    {
    }

    public static void registerItems()
    {
        FAR_HAND = VoidHeartItems.registerItem("far_hand", properties -> new ExtensionItem(properties, BodyExtension.FAR_HAND));
        SHED_SKIN = VoidHeartItems.registerItem("shed_skin", properties -> new ExtensionItem(properties, BodyExtension.SHED_SKIN));
        BEARING = VoidHeartItems.registerItem("bearing", properties -> new ExtensionItem(properties, BodyExtension.BEARING));
        UNFINISHED_FLESH = VoidHeartItems.registerItem("unfinished_flesh", properties -> new ExtensionItem(properties, BodyExtension.UNFINISHED_FLESH));
    }
}
