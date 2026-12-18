package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The fourth warp blight, the void crossbow reforged around a shard: it loads faster and hits harder, its links hold more mobs for longer and run a
 * killing blow on whole, and a left click at the air or a mob draws its link taut, see {@link Cinch}. Which link a bolt makes is the bolt's to tell from
 * the crossbow it was fired from, see {@link EclipseBolt}.
 */
public class WarpCrossbowItem extends BlightCrossbowItem
{
    public WarpCrossbowItem(Properties properties)
    {
        super(properties);
    }

    @Override
    protected int chargeTicks()
    {
        return BlightBalance.WARP_CROSSBOW_CHARGE_TICKS;
    }

    @Override
    protected float boltDamage()
    {
        return BlightBalance.WARP_BOLT_DAMAGE;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".warp_blight_crossbow.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_crossbow.use").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_crossbow.art").withStyle(ChatFormatting.DARK_GRAY));
    }
}
