package net.voxelindustry.voidheart.common.content.trawler;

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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryMenu;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A thread wound off a world a trawler tore apart: knowledge in a form that keeps. Taken in, it gives {@link TrawlBalance#THREAD_KNOWLEDGE} knowledge
 * as far as the player's archive holds, and is refused by a full one.
 */
public class WorldThreadItem extends Item
{
    public WorldThreadItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer))
            return InteractionResult.SUCCESS;

        var server = serverPlayer.level().getServer();
        var knowledge = Knowledge.of(server, serverPlayer.getUUID());
        double cap = knowledge.cap(Knowledge.rules(), Knowledge.tree(server.registryAccess()));
        double room = cap - knowledge.getKnowledge();
        int gained = (int) Math.min(TrawlBalance.THREAD_KNOWLEDGE, Math.floor(room));
        if (gained <= 0)
        {
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".knowledge.full"));
            return InteractionResult.FAIL;
        }
        knowledge.addKnowledge(gained);
        KnowledgeState.get(server).setDirty();
        if (serverPlayer.containerMenu instanceof KnowledgeRepositoryMenu)
            Knowledge.sendSnapshot(serverPlayer);

        serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".world_thread.gained", gained));
        world.playSound(null, serverPlayer.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 0.5F);
        world.playSound(null, serverPlayer.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.6F, 0.6F);
        stack.consume(1, serverPlayer);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".world_thread.holds", TrawlBalance.THREAD_KNOWLEDGE).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".insight_loot.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
