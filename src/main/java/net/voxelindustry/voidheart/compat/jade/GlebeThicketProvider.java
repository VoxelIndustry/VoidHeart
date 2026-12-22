package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.glebe.GlebeThicketTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Whether a glebe's thicket lets whoever looks at it through, which each client already knows of its own player. */
public class GlebeThicketProvider implements IBlockComponentProvider
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "glebe_thicket");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (!(accessor.getBlockEntity() instanceof GlebeThicketTile thicket))
            return;
        boolean passes = thicket.passes(accessor.getPlayer());
        tooltip.add(Component.translatable("voidheart.jade.glebe.thicket." + (passes ? "passes" : "bars")).withStyle(passes ? ChatFormatting.GRAY : ChatFormatting.RED));
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }
}
