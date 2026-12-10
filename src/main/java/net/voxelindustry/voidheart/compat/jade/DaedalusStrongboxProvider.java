package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxBlock;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Why a sealed strongbox stays shut, read from its block state. An open one says nothing more than a barrel would.
 */
public class DaedalusStrongboxProvider implements IBlockComponentProvider
{
    private static final Identifier DAEDALUS_STRONGBOX = Identifier.fromNamespaceAndPath(MODID, "daedalus_strongbox");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (accessor.getBlockState().getValue(DaedalusStrongboxBlock.SEALED))
            tooltip.add(Component.translatable(MODID + ".daedalus_strongbox.sealed"));
    }

    @Override
    public Identifier getUid()
    {
        return DAEDALUS_STRONGBOX;
    }
}
