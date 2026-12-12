package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import eu.pb4.trinkets.api.callback.TrinketCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The Lamplighter's relic, carried in the relic slot and tucked through the belt at the back. What it does is {@link LamplightersSnuffer}'s. */
public class LamplightersSnufferItem extends Item implements TrinketCallback
{
    public LamplightersSnufferItem(Properties properties)
    {
        super(properties.rarity(Rarity.EPIC).stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".lamplighters_snuffer.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".lamplighters_snuffer.use").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public boolean canEquipFromUse(ItemStack stack, LivingEntity entity)
    {
        return true;
    }
}
