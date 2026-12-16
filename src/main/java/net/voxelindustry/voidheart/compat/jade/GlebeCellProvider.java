package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a glebe cell shows of its strain, read from its block state: how ripe it is, what feeds it and, once grown, what it gives. Its other genes only
 * show in what it does, or on a scion cut from it. The server says whether the cell is fed, so a cell waiting on its feed, such as a Void-fed one whose
 * pylons give too little, says so.
 */
public class GlebeCellProvider implements IBlockComponentProvider
{
    private static final String FED = "fed";

    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "glebe_cell");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        var state = accessor.getBlockState();
        if (!(state.getBlock() instanceof GlebeCellBlock))
            return;
        int stage = state.getValue(GlebeCellBlock.STAGE);
        tooltip.add(Component.translatable("voidheart.jade.glebe.stage." + stage).withStyle(stage == 2 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        var feed = Allele.of(Locus.FEED).get(state.getValue(GlebeCellBlock.FEED));
        tooltip.add(Component.translatable("voidheart.jade.glebe.feed", allele(feed)).withStyle(ChatFormatting.GRAY));
        var yield = Allele.of(Locus.YIELD).get(state.getValue(GlebeCellBlock.YIELD));
        if (stage > 0 && yield != Allele.NOTHING)
            tooltip.add(Component.translatable("voidheart.jade.glebe.yield", allele(yield)).withStyle(ChatFormatting.GRAY));
        var data = accessor.getServerData();
        if (data.contains(FED) && !data.getBooleanOr(FED, true))
            tooltip.add(Component.translatable(feed == Allele.VOID ? "voidheart.jade.glebe.unfed.void" : "voidheart.jade.glebe.unfed").withStyle(ChatFormatting.RED));
    }

    /** The server's half: whether the cell is fed. */
    public static class Data implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (accessor.getLevel() instanceof ServerLevel level && GlebeState.growsIn(level))
            {
                var fed = GlebeState.get(level).fedAt(level, accessor.getPosition());
                if (fed != null)
                    tag.putBoolean(FED, fed);
            }
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    private static Component allele(Allele allele)
    {
        return Component.translatable("voidheart.glebe.allele." + allele.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public Identifier getUid()
    {
        return UID;
    }
}
