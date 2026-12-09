package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.item.LoreItem;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The atelier maker's astrolabe, taken from its vault. Held, its rings show how the void drags worlds in, and the player recalls the World Trawler's
 * design.
 */
public class PortolanItem extends LoreItem
{
    public PortolanItem(Properties properties)
    {
        super(properties, MODID + ".portolan.lore", MODID + ".portolan.idle");
    }

    /**
     * However it came into the inventory. Runs every tick for every Portolan held, so it reads the saved state alone, as the Kernacian Core does.
     */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot)
    {
        if (!(entity instanceof ServerPlayer player) || KnowledgeState.get(level.getServer()).of(player.getUUID()).knowsBlueprint(Blueprints.WORLD_TRAWLER)
            || !BlessedContraptionItem.learn(player, Blueprints.WORLD_TRAWLER))
            return;
        player.sendOverlayMessage(Component.translatable(MODID + ".portolan.recalled"));
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.45F);
    }
}
