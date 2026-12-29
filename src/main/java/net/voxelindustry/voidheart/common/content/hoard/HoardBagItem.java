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
 * Opens its holder's own hoard, with their covenant's below it, from wherever they stand, used in hand or, worn in its trinket slot, by a key. A
 * Reckoning Bag opens them as a Reckoning, with the works beside them.
 */
public class HoardBagItem extends Item implements TrinketCallback
{
    /** Whether it opens the hoard as a Reckoning. */
    private final boolean reckons;

    public HoardBagItem(Properties properties)
    {
        this(properties, false);
    }

    public HoardBagItem(Properties properties, boolean reckons)
    {
        super(properties.rarity(reckons ? Rarity.RARE : Rarity.UNCOMMON).stacksTo(1));
        this.reckons = reckons;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        if (player instanceof ServerPlayer serverPlayer)
            open(serverPlayer, reckons);
        return InteractionResult.SUCCESS;
    }

    /**
     * @param reckons whether it opens as a Reckoning
     */
    public static void open(ServerPlayer player, boolean reckons)
    {
        if (!VoidPocketState.getVoidPocketState(player.level()).hasPocket(player.getUUID()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".hoard_bag.no_pocket"));
            return;
        }
        if (HoardMenu.openCarried(player, reckons))
            player.level().playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.6F, 0.7F);
    }

    public static boolean wearing(Player player)
    {
        return wearing(player, false);
    }

    /**
     * @param reckoning whether only a Reckoning Bag counts
     */
    public static boolean wearing(Player player, boolean reckoning)
    {
        var attachment = TrinketsApi.getAttachment(player);
        return attachment != null && attachment.isEquipped(stack -> is(stack, reckoning), true);
    }

    /**
     * Whether the player holds a bag anywhere on them, on the cursor included, which a carried hoard needs to stay open.
     *
     * @param reckoning whether only a Reckoning Bag counts, as a carried Reckoning needs one
     */
    public static boolean carries(Player player, boolean reckoning)
    {
        return wearing(player, reckoning) || player.getInventory().contains(stack -> is(stack, reckoning))
               || is(player.containerMenu.getCarried(), reckoning);
    }

    private static boolean is(ItemStack stack, boolean reckoning)
    {
        return stack.getItem() instanceof HoardBagItem bag && (!reckoning || bag.reckons);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var name = reckons ? ".reckoning_bag" : ".hoard_bag";
        tooltip.accept(Component.translatable(MODID + name + ".lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + name + ".use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
