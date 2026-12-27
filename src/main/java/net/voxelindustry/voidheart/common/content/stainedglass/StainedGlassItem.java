package net.voxelindustry.voidheart.common.content.stainedglass;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/** A whole window, which says how large an opening it fills, and says so again where it doesn't fit. */
public class StainedGlassItem extends BlockItem // java_guard: ok.
{
    private final StainedGlass glass;

    public StainedGlassItem(StainedGlass glass, Block block, Properties properties)
    {
        super(block, properties);
        this.glass = glass;
    }

    @Override
    public InteractionResult place(BlockPlaceContext context)
    {
        var result = super.place(context);
        if (!result.consumesAction() && context.getLevel().isClientSide() && context.getPlayer() != null)
            context.getPlayer().sendOverlayMessage(Component.translatable("voidheart.stained_glass.no_room", glass.width(), glass.height()));
        return result;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state)
    {
        if (state.getBlock() instanceof StainedGlassBlock window)
            window.clearFor(context.getLevel(), context.getClickedPos(), state);
        return super.placeBlock(context, state);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable("voidheart.stained_glass.size", glass.width(), glass.height()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
