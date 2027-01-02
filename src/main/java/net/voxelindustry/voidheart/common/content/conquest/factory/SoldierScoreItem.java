package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/** A soldier's design written out at the organ, which a Score Drum plays over and over without ever using it up. */
public class SoldierScoreItem extends Item
{
    public SoldierScoreItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    public static ItemStack of(AbominationDesign design)
    {
        var score = new ItemStack(ConquestContent.SOLDIER_SCORE);
        score.set(VoidHeartDataComponents.SOLDIER_SCORE, design);
        return score;
    }

    /** What is written on one, or null on a blank one or on anything else. */
    public static @Nullable AbominationDesign written(ItemStack stack)
    {
        return stack.get(VoidHeartDataComponents.SOLDIER_SCORE);
    }

    public static Component kind(AbominationDesign design)
    {
        return Component.translatable("voidheart.organ.roster.kind", Component.translatable("voidheart.abomination.size." + design.size().getSerializedName()),
                Component.translatable(design.form().translationKey()), BodyShape.roleOf(design));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var design = written(stack);
        if (design == null)
        {
            tooltip.accept(Component.translatable("voidheart.score.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.accept(kind(design).copy().withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("voidheart.blood." + design.blood().getSerializedName()).withStyle(ChatFormatting.GRAY));
        for (var part : design.parts())
            tooltip.accept(Component.translatable(part.translationKey()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
