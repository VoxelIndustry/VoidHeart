package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What gathers in the trunk of a canopy that keeps what it bears there, in words, and whether bottles were put in for its sap. */
public class GlebeTrunkProvider implements IBlockComponentProvider
{
    private static final String HOLDS = "holds";
    private static final String FULL = "full";
    private static final String BOTTLES = "bottles";

    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "glebe_trunk");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        var data = accessor.getServerData();
        var holds = data.getStringOr(HOLDS, "");
        if (holds.isEmpty())
            return;
        tooltip.add(Component.translatable(MODID + ".jade.glebe.trunk." + holds).withStyle(ChatFormatting.GRAY));
        if (data.getBooleanOr(FULL, false))
            tooltip.add(Component.translatable(MODID + ".jade.glebe.trunk.full").withStyle(ChatFormatting.GOLD));
        if (data.getBooleanOr(BOTTLES, false))
            tooltip.add(Component.translatable(MODID + ".jade.glebe.trunk.bottles").withStyle(ChatFormatting.GRAY));
    }

    /** The server's half: a trunk has no block entity, so its glebe says what it holds. */
    public static class Data implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getLevel() instanceof ServerLevel level) || !GlebeState.growsIn(level))
                return;
            var larder = GlebeState.get(level).larderAt(level, accessor.getPosition());
            if (larder == null)
                return;
            tag.putString(HOLDS, larder.held() == 0 ? "empty" : larder.sap() ? "sap" : "fruit");
            tag.putBoolean(FULL, larder.full());
            tag.putBoolean(BOTTLES, larder.bottles() > 0);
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
