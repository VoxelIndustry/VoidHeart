package net.voxelindustry.voidheart.client;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.avengingreach.AvengingReach;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A graft of the Avenging Reach tells the player looking at it when its arm has grown in them already, since eating it again would be refused.
 */
public final class AvengingReachTooltip
{
    private static final int TAKEN_COLOR = 0xEF8A98;

    private AvengingReachTooltip()
    {
    }

    public static void register()
    {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> append(stack, lines));
    }

    private static void append(ItemStack stack, List<Component> lines)
    {
        if (AvengingReach.bears(Minecraft.getInstance().player, stack))
            lines.add(taken());
    }

    public static Component taken()
    {
        return Component.translatable(MODID + ".avenging_reach.already").withColor(TAKEN_COLOR);
    }
}
