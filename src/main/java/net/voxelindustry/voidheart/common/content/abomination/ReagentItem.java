package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * What a maker cuts from a body to give a creature one part: laid in the organ beside its frame, it is played into the making.
 */
public class ReagentItem extends Item
{
    private final AbominationPart part;

    public ReagentItem(Properties properties, AbominationPart part)
    {
        super(properties);
        this.part = part;
    }

    public AbominationPart part()
    {
        return part;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable("voidheart.reagent.lore").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        tooltip.accept(Component.translatable("voidheart.reagent.part", Component.translatable("voidheart.abomination.part." + part.getSerializedName()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("voidheart.reagent.weight", part.weight()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
