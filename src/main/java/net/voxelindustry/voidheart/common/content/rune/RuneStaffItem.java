package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A staff with a memoriam core that holds one slate, set into it at the Graving Table. Casting comes with the rune effects.
 */
public class RuneStaffItem extends Item
{
    public RuneStaffItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    /**
     * The rune of the slate set in the staff, or null while its core is empty.
     */
    public static @Nullable Rune rune(ItemStack stack)
    {
        var rune = stack.get(VoidHeartDataComponents.RUNE);
        return rune != null && rune.slate().fitsWithin(RuneCarrier.STAFF.largest()) ? rune : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var rune = rune(stack);
        if (rune == null)
            tooltip.accept(Component.translatable(MODID + ".rune_staff.empty").withStyle(ChatFormatting.DARK_GRAY));
        else
            RuneText.tooltip(rune, RuneCarrier.STAFF, tooltip);
    }
}
