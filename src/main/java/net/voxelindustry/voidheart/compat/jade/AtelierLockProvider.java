package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whether the lock's socket waits for a Kernacian Core or holds one, which the lock already syncs.
 */
public class AtelierLockProvider implements IBlockComponentProvider
{
    private static final Identifier ATELIER_LOCK = Identifier.fromNamespaceAndPath(MODID, "atelier_lock");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (!(accessor.getBlockEntity() instanceof AtelierLockTile lock))
            return;
        if (lock.hasCore())
            tooltip.add(Component.translatable(MODID + ".atelier_lock.holds_core").withStyle(ChatFormatting.LIGHT_PURPLE));
        else
            tooltip.add(Component.translatable(MODID + ".atelier_lock.wants_core").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Identifier getUid()
    {
        return ATELIER_LOCK;
    }
}
