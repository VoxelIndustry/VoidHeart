package net.voxelindustry.voidheart.common.content.palatine.mask;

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

/** A keeper's mask, carried in the relic slot beside no other relic and worn over the face. What each does is {@link KeeperMasks}'. */
public class KeeperMaskItem extends Item implements TrinketCallback
{
    private final KeeperMask mask;

    public KeeperMaskItem(Properties properties, KeeperMask mask)
    {
        super(properties.rarity(Rarity.EPIC).stacksTo(1));
        this.mask = mask;
    }

    public KeeperMask mask()
    {
        return mask;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + "." + mask.id() + ".lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + "." + mask.id() + ".use").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public boolean canEquipFromUse(ItemStack stack, LivingEntity entity)
    {
        return true;
    }
}
