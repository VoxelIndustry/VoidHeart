package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Set down it follows the last one its player set. Used on a mark or a perch it goes on from there instead, or sneaking has the last one lead there. */
public class WaymarkItem extends BlockItem
{
    public WaymarkItem(Block block, Properties properties)
    {
        super(block, properties);
    }

    /** The mark or the perch a block belongs to. */
    static @Nullable BlockPos node(Level level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof WaymarkBlock ? pos : state.getBlock() instanceof PerchBlock perch ? perch.foot(pos, state) : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var node = node(context.getLevel(), context.getClickedPos());
        var player = context.getPlayer();
        if (node == null || player == null)
            return super.useOn(context);
        if (!(context.getLevel() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        var sights = MusterState.of(level).sights();
        var last = sights.last(player);
        boolean joins = player.isSecondaryUseActive() && last != null && !last.equals(node);
        String told = !joins ? "goes_on" : Musters.join(level, last, node) ? "joined" : "apart";
        if (!told.equals("apart"))
            sights.goOn(player, node);
        player.sendOverlayMessage(Component.translatable(MODID + ".waymark." + told));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".waymark.use").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".waymark.use.join").withStyle(ChatFormatting.GRAY));
    }
}
