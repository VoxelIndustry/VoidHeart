package net.voxelindustry.voidheart.common.content.travelanchor;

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

/** Used in the depths, it draws its holder home after a moment, beside the portal they last took into them (see {@link TravelAnchors}). Never spent. */
public class TravelAnchorItem extends Item
{
    public TravelAnchorItem(Properties properties)
    {
        super(properties.rarity(Rarity.RARE).stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        if (player instanceof ServerPlayer serverPlayer)
            return TravelAnchors.use(serverPlayer, player.getItemInHand(hand)) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".travel_anchor.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".travel_anchor.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
