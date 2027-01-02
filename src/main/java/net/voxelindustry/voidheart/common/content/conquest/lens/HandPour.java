package net.voxelindustry.voidheart.common.content.conquest.lens;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.essence.ContravoidAmpouleItem;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Essence poured by hand into a table with a Dominion Lens in it, out of an ampoule or a storage carried with what it held. */
public final class HandPour
{
    private HandPour()
    {
    }

    public static boolean pours(ItemStack stack)
    {
        return stack.is(VoidHeartItems.CONTRAVOID_AMPOULE) || stack.getCount() == 1 && stack.has(VoidHeartDataComponents.ESSENCE_STORAGE);
    }

    public static InteractionResult pour(ItemStack stack, Level level, BlockPos pos, Player player)
    {
        if (level.isClientSide())
            return InteractionResult.SUCCESS;
        var tile = OculusTableStructure.getTile(level, pos);
        if (tile == null)
            return InteractionResult.PASS;
        boolean ampoule = stack.is(VoidHeartItems.CONTRAVOID_AMPOULE);
        var held = ampoule ? null : stack.get(VoidHeartDataComponents.ESSENCE_STORAGE).copy();
        var essence = ampoule ? EssenceRegistry.CONTRAVOID : held.type();
        int most = ampoule ? tile.spaceFor(essence) < ContravoidAmpouleItem.AMOUNT ? 0 : ContravoidAmpouleItem.AMOUNT : held.amount();
        int poured = tile.receive(essence, most);
        if (poured <= 0)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".conquest.pour.refused"));
            // Anything less and the game goes on to set the storage down on the table
            return InteractionResult.CONSUME;
        }
        if (ampoule)
            stack.consume(1, player);
        else
        {
            held.drain(essence, poured);
            // An empty one is a plain item again, so that it stacks
            if (held.amount() > 0)
                stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, held);
            else
                stack.remove(VoidHeartDataComponents.ESSENCE_STORAGE);
        }
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 0.6F);
        return InteractionResult.SUCCESS_SERVER;
    }
}
