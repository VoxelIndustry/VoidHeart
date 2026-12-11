package net.voxelindustry.voidheart.common.content.hoard;

import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.callback.TrinketCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Opens its holder's own hoard from wherever they stand, used in hand or, worn in its trinket slot, by a key.
 */
public class HoardBagItem extends Item implements TrinketCallback
{
    public HoardBagItem(Properties properties)
    {
        super(properties.rarity(Rarity.UNCOMMON).stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        if (player instanceof ServerPlayer serverPlayer)
            open(serverPlayer);
        return InteractionResult.SUCCESS;
    }

    public static void open(ServerPlayer player)
    {
        if (!VoidPocketState.getVoidPocketState(player.level()).hasPocket(player.getUUID()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".hoard_bag.no_pocket"));
            return;
        }
        if (HoardMenu.openCarried(player))
            player.level().playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.6F, 0.7F);
    }

    public static boolean wearing(Player player)
    {
        var attachment = TrinketsApi.getAttachment(player);
        return attachment != null && attachment.isEquipped(stack -> stack.getItem() instanceof HoardBagItem, true);
    }

    /** Whether the player holds a bag anywhere on them, on the cursor included, which a carried hoard needs to stay open. */
    public static boolean carries(Player player)
    {
        return wearing(player) || player.getInventory().contains(stack -> stack.getItem() instanceof HoardBagItem)
               || player.containerMenu.getCarried().getItem() instanceof HoardBagItem;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".hoard_bag.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".hoard_bag.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
