package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.item.LoreItem;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a slain Kernacian Dragoon leaves. Held at all, it brings the Underway key's research into sight, since the Core still knows the locks its makers built.
 * Studied in hand, it teaches how it moved the Dragoon, which brings the Void Armor's research into sight. Studying spends nothing, since the frame is built
 * around a Core.
 */
public class KernacianCoreItem extends LoreItem
{
    public KernacianCoreItem(Properties properties)
    {
        super(properties, MODID + ".kernacian_core.lore");
    }

    /**
     * However it came into the inventory: picked up, taken from a chest or given. Runs every tick for every Core held, so it reads the saved state alone
     * rather than settling the player's research as {@link Knowledge#of} does.
     */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot)
    {
        if (!(entity instanceof ServerPlayer player) || KnowledgeState.get(level.getServer()).of(player.getUUID()).knowsBlueprint(Blueprints.UNDERWAY_KEY)
            || !BlessedContraptionItem.learn(player, Blueprints.UNDERWAY_KEY))
            return;
        player.sendOverlayMessage(Component.translatable(MODID + ".kernacian_core.recalled"));
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        if (!(player instanceof ServerPlayer serverPlayer))
            return InteractionResult.SUCCESS;

        if (!BlessedContraptionItem.learn(serverPlayer, Blueprints.VOID_ARMOR))
        {
            serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".kernacian_core.known"));
            return InteractionResult.FAIL;
        }
        serverPlayer.sendOverlayMessage(Component.translatable(MODID + ".kernacian_core.studied"));
        level.playSound(null, serverPlayer.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6F, 0.6F);
        level.playSound(null, serverPlayer.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.8F, 0.5F);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        super.appendHoverText(stack, context, display, tooltip, flag);
        tooltip.accept(Component.translatable(MODID + ".kernacian_core.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
