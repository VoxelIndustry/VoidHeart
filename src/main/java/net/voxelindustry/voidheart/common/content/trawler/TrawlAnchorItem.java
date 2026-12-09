package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A World Trawler's anchor, made in its bay and charged there with Contravoid: each depth charged lights one of its rings. Carried into a bubble no deeper
 * than its rings reach, it is set where the trawler's grapple can find it.
 */
public class TrawlAnchorItem extends Item
{
    public TrawlAnchorItem(Properties properties)
    {
        super(properties);
    }

    /** The depth its rings reach, 0 when none is lit or it carries no charge. */
    public static int depth(ItemStack stack)
    {
        var charge = stack.get(TrawlerContent.ANCHOR_CHARGE);
        return charge == null ? 0 : charge.depth();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".trawl_anchor.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".trawl_anchor.rings." + depth(stack)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
