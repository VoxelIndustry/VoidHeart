package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * On a Shatter Forge's source pillar, the aspects the forge can't gather enough of, read from what the forge syncs to clients.
 */
public class VoidPillarProvider implements IBlockComponentProvider
{
    private static final Identifier VOID_PILLAR = Identifier.fromNamespaceAndPath(MODID, "void_pillar");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (!(accessor.getBlockEntity() instanceof VoidPillarTile pillar) || pillar.getSourceOfForge() == null)
            return;
        if (accessor.getLevel().getBlockEntity(pillar.getSourceOfForge()) instanceof ShatterForgeTile forge)
            ShatterForgeProvider.appendUnreached(tooltip, forge);
    }

    @Override
    public Identifier getUid()
    {
        return VOID_PILLAR;
    }
}
