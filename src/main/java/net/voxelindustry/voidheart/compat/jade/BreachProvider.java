package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.invasion.BreachCoreTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What still holds a breach's tear open: the sky tear over it and what to do about that first, then its ribs, then how much of its suture is paid.
 */
public class BreachProvider implements IServerDataProvider<BlockAccessor>
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "breach");
    private static final String     KEY = MODID + ".jade.breach.";

    @Override
    public Identifier getUid()
    {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor)
    {
        if (accessor.getBlockEntity() instanceof BreachCoreTile core)
            write(tag, core);
    }

    public static void write(CompoundTag tag, BreachCoreTile core)
    {
        var breach = core.breach();
        if (breach == null)
            return;
        tag.putInt("ribs", breach.ribsUnbroken());
        tag.putInt("paid", breach.siege().paid());
        tag.putInt("cost", breach.sutureCost());
        tag.putBoolean("sky", breach.holdsSkyTearOpen());
        tag.putBoolean("tentacle", breach.hangsTentacle());
        tag.putBoolean("docked", breach.isDocked());
        tag.putBoolean("closing", breach.siege().isClosing());
    }

    public static class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            lines(accessor.getServerData()).forEach(tooltip::add);
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }

        public static List<Component> lines(CompoundTag data)
        {
            var lines = new ArrayList<Component>();
            if (!data.contains("cost"))
                return lines;
            if (data.getBooleanOr("closing", false))
            {
                lines.add(Component.translatable(KEY + "closing").withStyle(ChatFormatting.GRAY));
                return lines;
            }
            if (data.getBooleanOr("sky", false))
            {
                lines.add(Component.translatable(KEY + "sky").withStyle(ChatFormatting.RED));
                // Its valves hang only on a docked one, so one still lowering or searching has none to burst yet
                var first = !data.getBooleanOr("tentacle", false) ? "cannon" : data.getBooleanOr("docked", false) ? "tentacle" : "lowering";
                lines.add(Component.translatable(KEY + first).withStyle(ChatFormatting.GRAY));
            }
            int ribs = data.getIntOr("ribs", 0);
            if (ribs > 0)
                lines.add(Component.translatable(KEY + (ribs == 1 ? "rib" : "ribs"), ribs).withStyle(ChatFormatting.GRAY));
            int cost = data.getIntOr("cost", 0);
            if (cost > 0)
                lines.add(Component.translatable(KEY + "suture", data.getIntOr("paid", 0), cost).withStyle(ChatFormatting.LIGHT_PURPLE));
            return lines;
        }
    }
}
