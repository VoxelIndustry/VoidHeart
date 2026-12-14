package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.repair.MendingAltarTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * The durability of the tool laid on the mending altar, read from what the altar syncs to clients.
 */
public class MendingAltarProvider implements IBlockComponentProvider
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "mending_altar");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (!(accessor.getBlockEntity() instanceof MendingAltarTile altar))
            return;

        var tool = altar.getTool();
        if (tool.isEmpty() || !tool.isDamageableItem())
            return;

        int max = tool.getMaxDamage();
        int left = max - tool.getDamageValue();
        var colour = left >= max ? ChatFormatting.GREEN : left * 4 <= max ? ChatFormatting.RED : ChatFormatting.YELLOW;
        tooltip.add(Component.translatable(VoidHeart.MODID + ".jade.mending_altar.durability", tool.getHoverName(), left, max).withStyle(colour));
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }
}
