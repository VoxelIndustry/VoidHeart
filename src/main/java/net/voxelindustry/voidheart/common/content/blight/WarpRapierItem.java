package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The first warp blight, the void rapier reforged around a shard: its punctures unseam sooner and harder and run on to the nearest foe when theirs dies,
 * and right click steps its wielder through the seam, see {@link Seamstep}.
 */
public class WarpRapierItem extends BlightRapierItem
{
    public WarpRapierItem(Properties properties)
    {
        super(properties, BlightBalance.WARP_RAPIER_DAMAGE);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker)
    {
        RapierStrikes.onHit(target, attacker, true);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack))
            return InteractionResult.FAIL;
        if (!(player instanceof ServerPlayer serverPlayer))
            return InteractionResult.SUCCESS;
        if (!Seamstep.step(serverPlayer))
            return InteractionResult.FAIL;
        player.getCooldowns().addCooldown(stack, BlightBalance.SEAMSTEP_COOLDOWN_TICKS);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".warp_blight_rapier.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_rapier.use", Wound.WARP_HITS).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable(MODID + ".warp_blight_rapier.art").withStyle(ChatFormatting.DARK_GRAY));
    }
}
