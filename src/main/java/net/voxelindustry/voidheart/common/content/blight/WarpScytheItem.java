package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The second warp blight, the void scythe reforged around a shard: any blow of it raises what it kills, as do the wraiths it raises, and right click
 * calls them to the Gathering, see {@link Gathering}. It costs nothing but the wraiths it spends.
 */
public class WarpScytheItem extends BlightScytheItem
{
    public WarpScytheItem(Properties properties)
    {
        super(properties, BlightBalance.WARP_SCYTHE_DAMAGE);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        // Only the server knows whose wraiths are whose, so the client waits for its word, and the swing comes back with it. It consumes the click
        // without a swing, so the off hand's item isn't used too
        if (!(player instanceof ServerPlayer wielder) || !(level instanceof ServerLevel serverLevel))
            return InteractionResult.CONSUME;
        if (!Gathering.call(serverLevel, wielder))
            return InteractionResult.FAIL;
        player.swing(hand, SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".warp_blight_scythe.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_scythe.use", BlightBalance.WARP_WRAITH_MAX).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_scythe.art").withStyle(ChatFormatting.DARK_GRAY));
    }
}
