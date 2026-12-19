package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.voxelindustry.voidheart.common.content.rune.face.FaceInscribing;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A memoriam slate the glyphs of a rune are laid on at the Graving Table. Its size is fixed by what it was made from; set into a staff, it becomes the staff's.
 */
public class RuneSlateItem extends Item
{
    private final SlateSize size;

    public RuneSlateItem(Properties properties, SlateSize size)
    {
        super(properties.stacksTo(16));
        this.size = size;
    }

    public SlateSize size()
    {
        return size;
    }

    public Rune rune(ItemStack stack)
    {
        var rune = stack.get(VoidHeartDataComponents.RUNE);
        return rune != null && rune.slate() == size ? rune : Rune.blank(size);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".rune_slate.size", size.grid(), size.grid()).withStyle(ChatFormatting.GRAY));
        // Read against what its trigger is meant for, so a Wound or Heartbreak slate reads as the rune it is
        var rune = rune(stack);
        var carrier = RuneHolders.meantFor(rune);
        RuneText.tooltip(rune, carrier, tooltip);
        if (carrier == RuneCarrier.FACE && RuneGrammar.reads(rune, carrier))
            tooltip.accept(Component.translatable(MODID + ".rune_slate.face").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        if (context.getPlayer() == null || !context.getPlayer().isSecondaryUseActive())
            return InteractionResult.PASS;
        return FaceInscribing.inscribe(context.getPlayer(), context.getItemInHand(), rune(context.getItemInHand()), context.getClickedPos(),
                context.getClickedFace());
    }
}
