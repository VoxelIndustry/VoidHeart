package net.voxelindustry.voidheart.common.content.backportal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Carried unbound, it waits for its player's death, which spends it and hands one back bound to where they fell (see {@link BackPortals}). Used bound, it
 * opens after a moment and takes whoever used it back there.
 */
public class EmergencyBackPortalItem extends Item
{
    public EmergencyBackPortalItem(Properties properties)
    {
        super(properties.rarity(Rarity.UNCOMMON).stacksTo(BackPortalRules.STACK_SIZE));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        var mark = BackPortals.mark(stack);
        if (mark == null)
        {
            if (!level.isClientSide())
                player.sendOverlayMessage(Component.translatable(MODID + ".emergency_back_portal.unbound"));
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer serverPlayer)
            BackPortals.open(serverPlayer, mark);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isFoil(ItemStack stack)
    {
        return BackPortals.mark(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".emergency_back_portal.lore").withStyle(ChatFormatting.GRAY));
        if (BackPortals.mark(stack) != null)
        {
            tooltip.accept(Component.translatable(MODID + ".emergency_back_portal.bound").withStyle(ChatFormatting.DARK_AQUA));
            tooltip.accept(Component.translatable(MODID + ".emergency_back_portal.use_bound").withStyle(ChatFormatting.DARK_GRAY));
        }
        else
            tooltip.accept(Component.translatable(MODID + ".emergency_back_portal.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
