package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The third warp blight, the void spear reforged around a shard: it jabs and throws as the void spear does, but its hole is wider, lasts longer, draws
 * from further and swallows the missiles that fly into it, and while it is open its thrower may fall through it, see {@link FallThrough}. Which hole a
 * throw opens is the thrown spear's to tell from the stack, see {@link ThrownBlightSpear#size}.
 */
public class WarpSpearItem extends BlightSpearItem
{
    public WarpSpearItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".warp_blight_spear.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_spear.use").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_spear.art").withStyle(ChatFormatting.DARK_GRAY));
    }
}
