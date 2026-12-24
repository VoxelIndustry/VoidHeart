package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;
import java.util.stream.Collectors;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whether a Trellis serves its setter's covenant too, as its block shows, whether strains meet at it whose hedge crosses come up beside it, and the bower
 * round it: what it does and whether it is asleep, or what a garden begun for one still lacks.
 */
public class TrellisProvider implements IBlockComponentProvider
{
    private static final String TRAINS = "trains";
    private static final String BOWERS = "bowers";
    private static final String ASLEEP = "asleep";
    private static final String LACKS  = "lacks";

    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "trellis");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
    {
        if (accessor.getBlockState().getValue(CovenantLook.COVENANT))
            tooltip.add(Component.translatable(MODID + ".jade.widened").withStyle(ChatFormatting.DARK_AQUA));
        if (accessor.getServerData().getBooleanOr(TRAINS, false))
            tooltip.add(Component.translatable(MODID + ".jade.trellis.trains").withStyle(ChatFormatting.GREEN));
        for (var id : split(accessor.getServerData(), BOWERS))
        {
            var bower = Bower.byId(id);
            if (bower == null)
                continue;
            tooltip.add(Component.translatable(bower.nameKey()).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable(bower.lineKey()).withStyle(ChatFormatting.GRAY));
        }
        if (accessor.getServerData().getBooleanOr(ASLEEP, false))
            tooltip.add(Component.translatable(MODID + ".jade.trellis.asleep").withStyle(ChatFormatting.RED));
        for (var lack : split(accessor.getServerData(), LACKS))
            tooltip.add(Component.translatable(MODID + ".jade.trellis.lacks." + lack).withStyle(ChatFormatting.GRAY));
    }

    private static String[] split(CompoundTag data, String key)
    {
        var words = data.getStringOr(key, "");
        return words.isEmpty() ? new String[0] : words.split(",");
    }

    /** The server's half: a Trellis has no block entity, so its level's glebes say what meets at it. */
    public static class Data implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getLevel() instanceof ServerLevel level) || !GlebeState.growsIn(level))
                return;
            var state = GlebeState.get(level);
            if (state.trainsAt(level, accessor.getPosition()))
                tag.putBoolean(TRAINS, true);
            var told = state.bowers().told(accessor.getPosition());
            if (!told.does().isEmpty())
            {
                tag.putString(BOWERS, told.does().stream().map(Bower::id).collect(Collectors.joining(",")));
                tag.putBoolean(ASLEEP, !told.awake());
            }
            if (!told.lacks().isEmpty())
                tag.putString(LACKS, told.lacks().stream().map(lack -> lack.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(",")));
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
