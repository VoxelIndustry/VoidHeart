package net.voxelindustry.voidheart.gametest;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Takes a dying player's whole pack where grave mods such as Universal Graves do, just before it would drop. Works only while a test holds it open. */
public final class GraveStandIn
{
    private static final List<ItemStack> BURIED = new ArrayList<>();
    private static volatile boolean open;

    private GraveStandIn()
    {
    }

    public static void open()
    {
        BURIED.clear();
        open = true;
    }

    public static void close()
    {
        open = false;
        BURIED.clear();
    }

    public static List<ItemStack> buried()
    {
        return List.copyOf(BURIED);
    }

    /** Called by the mixin before a player's equipment drops. */
    public static void bury(Player player)
    {
        if (!open)
            return;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty())
                continue;
            BURIED.add(stack.copy());
            inventory.setItem(slot, ItemStack.EMPTY);
        }
    }
}
