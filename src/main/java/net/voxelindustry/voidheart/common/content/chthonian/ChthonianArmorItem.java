package net.voxelindustry.voidheart.common.content.chthonian;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.item.LoreItem;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A Chthonian piece, which says so once it is worn to nothing. */
public class ChthonianArmorItem extends LoreItem
{
    public ChthonianArmorItem(Properties properties)
    {
        super(properties, MODID + ".chthonian_armor.lore");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        if (stack.isBroken())
            tooltip.accept(Component.translatable(MODID + ".chthonian_armor.worn_out").withStyle(ChatFormatting.RED));
        super.appendHoverText(stack, context, display, tooltip, flag);
    }
}
