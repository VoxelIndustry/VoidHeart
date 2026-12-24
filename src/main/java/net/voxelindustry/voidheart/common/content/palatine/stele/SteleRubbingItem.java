package net.voxelindustry.voidheart.common.content.palatine.stele;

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

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a high stele held, rubbed onto a sheet its reader keeps and reads by using it. */
public class SteleRubbingItem extends LoreItem
{
    public SteleRubbingItem(Properties properties)
    {
        // Read as a folio is
        super(properties.stacksTo(1), MODID + ".folio.lore");
    }

    public static ItemStack of(SteleLeaf leaf)
    {
        var stack = new ItemStack(VoidHeartItems.STELE_RUBBING);
        stack.set(VoidHeartDataComponents.STELE_LEAF, leaf);
        return stack;
    }

    @Override
    public Component getName(ItemStack stack)
    {
        var leaf = stack.get(VoidHeartDataComponents.STELE_LEAF);
        if (leaf == null)
            return super.getName(stack);
        return Component.translatable("item." + MODID + ".stele_rubbing.titled", Component.translatable(leaf.leaf() + ".title"));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var leaf = player.getItemInHand(hand).get(VoidHeartDataComponents.STELE_LEAF);
        if (leaf == null)
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer reader)
            ServerPlayNetworking.send(reader, new AtelierPayloads.Read(leaf.leaf()));
        return InteractionResult.SUCCESS;
    }
}
