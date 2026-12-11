package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.underway.UnderwayLockerBlock;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Why a sealed locker stays shut, read from its block state. An open one says nothing more than a barrel would.
 */
public class UnderwayLockerProvider implements IBlockComponentProvider
{
    private static final Identifier UNDERWAY_LOCKER = Identifier.fromNamespaceAndPath(MODID, "underway_section_locker");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (accessor.getBlockState().getValue(UnderwayLockerBlock.SEALED))
            tooltip.add(Component.translatable(MODID + ".underway_section_locker.sealed"));
    }

    @Override
    public Identifier getUid()
    {
        return UNDERWAY_LOCKER;
    }
}
