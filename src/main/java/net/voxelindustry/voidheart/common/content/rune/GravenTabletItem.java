package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneRubbings;
import net.voxelindustry.voidheart.common.content.rune.face.ComplexInscribing;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A slate of slates: a memoriam tablet that slates are set into at the Graving Table, each one a rune of a complex, joined by edges drawn between them. Used on
 * a block face it shows where the complex would lie, and used there again it lays it. It stays a template, so one tablet lays the same complex many times.
 * A blank one used on a laid rune takes a rubbing of its complex.
 */
public class GravenTabletItem extends Item
{
    public GravenTabletItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    public static ComplexDesign design(ItemStack stack)
    {
        return stack.getOrDefault(VoidHeartDataComponents.RUNE_COMPLEX, ComplexDesign.EMPTY);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var design = design(stack);
        if (design.isEmpty())
        {
            var rubbing = stack.get(VoidHeartDataComponents.RUNE_RUBBING);
            tooltip.accept(rubbing == null ? Component.translatable(MODID + ".graven_tablet.empty").withStyle(ChatFormatting.DARK_GRAY)
                                           : Component.translatable(MODID + ".graven_tablet.rubbing", RuneRubbings.describe(rubbing)).withStyle(ChatFormatting.GRAY));
            tooltip.accept(Component.translatable(MODID + ".graven_tablet." + (rubbing == null ? "rub" : "rubbed")).withStyle(ChatFormatting.DARK_AQUA));
            return;
        }
        tooltip.accept(Component.translatable(MODID + ".graven_tablet.holds", design.size(), design.edges().size(), design.weight()).withStyle(ChatFormatting.GRAY));
        for (int node = 0; node < design.size(); node++)
        {
            var rune = design.nodes().get(node);
            var line = Component.literal((node + 1) + ". ").append(rune.isEmpty() ? Component.translatable(MODID + ".rune.blank") : RuneText.describe(rune));
            tooltip.accept(line.withStyle(RuneGrammar.reads(rune, RuneCarrier.COMPLEX_NODE) ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        }
        tooltip.accept(Component.translatable(MODID + ".graven_tablet.use").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        if (context.getPlayer() == null)
            return InteractionResult.PASS;
        return ComplexInscribing.use(context.getPlayer(), context.getItemInHand(), context.getClickedPos(), context.getClickedFace());
    }
}
