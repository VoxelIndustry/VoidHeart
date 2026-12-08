package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The quiet lines at the foot of an item's tooltip: how to use it, shown while Shift is held, and which key reads its research page. Both are usage
 * text, never lore, and fold into one dark line until asked for.
 */
public final class TooltipHints
{
    /** The translation key holding an item's usage, one line per line of text. */
    public static final String USAGE_SUFFIX = ".usage";

    private TooltipHints()
    {
    }

    public static void register()
    {
        ItemTooltipCallback.EVENT.register(TooltipHints::append);
    }

    public static String usageKey(Item item)
    {
        return item.getDescriptionId() + USAGE_SUFFIX;
    }

    private static void append(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines)
    {
        var minecraft = Minecraft.getInstance();
        var key = usageKey(stack.getItem());
        boolean usage = Language.getInstance().has(key);
        boolean read = VoidHeartConfig.HANDLER.instance().researchReadHint && !ReadKey.READ.isUnbound() && !(minecraft.gui.screen() instanceof ResearchScreen)
                       && ReadKey.readable(stack) != null;
        if (!usage && !read)
            return;

        if (usage && minecraft.hasShiftDown())
        {
            for (var line : Language.getInstance().getOrDefault(key).split("\n"))
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            if (read)
                lines.add(Component.translatable(MODID + ".research.read_hint", ReadKey.READ.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (usage && read)
            lines.add(Component.translatable(MODID + ".hint.usage_and_read", ReadKey.READ.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_GRAY));
        else if (usage)
            lines.add(Component.translatable(MODID + ".hint.usage").withStyle(ChatFormatting.DARK_GRAY));
        else
            lines.add(Component.translatable(MODID + ".research.read_hint", ReadKey.READ.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
