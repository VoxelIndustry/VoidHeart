package net.voxelindustry.voidheart.common.content.abomination.perennial;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.function.Consumer;

/**
 * A seed cut of a made creature. It lies inert while its creature lives; once the creature lies fallow, planted on ground a glebe may hold, it grows the
 * cabbage that remakes it. It never decays, but a later seed of the same creature withers it.
 */
public class PerennialSeedItem extends Item
{
    public PerennialSeedItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    public static PerennialSeed seed(ItemStack stack)
    {
        return stack.get(VoidHeartDataComponents.PERENNIAL_SEED);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var seed = seed(stack);
        if (seed == null)
            return;
        var kind = Component.translatable("voidheart.perennial.seed_of", Component.translatable("voidheart.abomination.size." + seed.size().getSerializedName()),
                Component.translatable(seed.form().translationKey()));
        tooltip.accept((seed.name().isPresent() ? Component.literal(seed.name().get()) : kind).withStyle(ChatFormatting.GRAY));
    }
}
