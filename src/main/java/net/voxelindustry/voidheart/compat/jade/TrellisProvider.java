package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Whether a Trellis serves its setter's covenant too, as its block shows, and whether strains meet at it whose hedge crosses come up beside it. */
public class TrellisProvider implements IBlockComponentProvider
{
    private static final String TRAINS = "trains";

    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "trellis");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (accessor.getBlockState().getValue(CovenantLook.COVENANT))
            tooltip.add(Component.translatable(MODID + ".jade.widened").withStyle(ChatFormatting.DARK_AQUA));
        if (accessor.getServerData().getBooleanOr(TRAINS, false))
            tooltip.add(Component.translatable(MODID + ".jade.trellis.trains").withStyle(ChatFormatting.GREEN));
    }

    /** The server's half: a Trellis has no block entity, so its level's glebes say what meets at it. */
    public static class Data implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (accessor.getLevel() instanceof ServerLevel level && GlebeState.growsIn(level) && GlebeState.get(level).trainsAt(level, accessor.getPosition()))
                tag.putBoolean(TRAINS, true);
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }
}
