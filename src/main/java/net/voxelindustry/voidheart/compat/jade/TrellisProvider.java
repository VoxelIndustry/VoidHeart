package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Whether a Trellis serves its setter's covenant too, as its block shows. */
public class TrellisProvider implements IBlockComponentProvider
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "trellis");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (accessor.getBlockState().getValue(CovenantLook.COVENANT))
            tooltip.add(Component.translatable(MODID + ".jade.widened").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }
}
