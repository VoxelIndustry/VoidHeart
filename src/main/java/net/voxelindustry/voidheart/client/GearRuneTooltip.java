package net.voxelindustry.voidheart.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.RuneText;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Reads out the rune set in a weapon, an armor piece or an addon's carrier and how full its charge is, in words, under the item's name. The staff writes its own.
 */
public final class GearRuneTooltip
{
    private GearRuneTooltip()
    {
    }

    public static void append(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines)
    {
        var carrier = RuneHolders.carrierOf(stack);
        // The staff and the frame's modules write their own; an item named a staff by its component doesn't
        if (carrier == null || carrier.kind() != null && carrier != RuneCarrier.WEAPON && carrier != RuneCarrier.ARMOR
                               && !(carrier == RuneCarrier.STAFF && !(stack.getItem() instanceof RuneStaffItem)))
            return;
        var rune = RuneHolders.rune(stack);
        if (rune == null)
            return;
        var added = new ArrayList<Component>();
        RuneText.tooltip(rune, carrier, added::add);
        if (!rune.isEmpty() && RuneHolders.keepsCharge(stack))
            added.add(Component.translatable(MODID + ".rune_staff.charge." + RuneHolders.fillWord(stack)).withStyle(ChatFormatting.DARK_AQUA));
        lines.addAll(Math.min(1, lines.size()), added);
    }
}
