package net.voxelindustry.voidheart.common.content.shores;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPayloads;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** One of the atelier's maker's folios from the Shores, which its finder keeps and reads by using it, as they do the study's leaf. */
public class FolioItem extends LoreItem
{
    public FolioItem(Properties properties)
    {
        super(properties.stacksTo(1), MODID + ".folio.lore");
    }

    public static ItemStack of(ShoresFolio folio)
    {
        var stack = new ItemStack(VoidHeartItems.FOLIO);
        stack.set(VoidHeartDataComponents.FOLIO, folio);
        return stack;
    }

    @Override
    public Component getName(ItemStack stack)
    {
        var folio = stack.get(VoidHeartDataComponents.FOLIO);
        if (folio == null)
            return super.getName(stack);
        return Component.translatable("item." + MODID + ".folio.titled", Component.translatable(folio.leaf() + ".title"));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var folio = player.getItemInHand(hand).get(VoidHeartDataComponents.FOLIO);
        if (folio == null)
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer reader)
            ServerPlayNetworking.send(reader, new AtelierPayloads.Read(folio.leaf()));
        return InteractionResult.SUCCESS;
    }
}
