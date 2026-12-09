package net.voxelindustry.voidheart.client.screen;

import net.minecraft.world.item.ItemStack;

/**
 * A screen drawing items outside its slots, telling the read key which one is under the cursor.
 */
public interface HoveredItem
{
    /**
     * The item under the cursor in the last frame drawn, or an empty stack.
     */
    ItemStack hoveredItem();
}
