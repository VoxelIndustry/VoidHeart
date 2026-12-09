package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameTile;
import net.voxelindustry.voidheart.common.energy.machine.MachineEnergyBalance;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whether a linked portal is open or dark, read from its core whether the core or one of its frames is looked at, and why an unlinked one can't open.
 */
public class PortalCoreProvider implements IServerDataProvider<BlockAccessor>
{
    private static final Identifier PORTAL_CORE = Identifier.fromNamespaceAndPath(MODID, "portal_core");

    @Override
    public Identifier getUid()
    {
        return PORTAL_CORE;
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor)
    {
        var core = coreOf(accessor);
        if (core == null)
            return;

        if (!core.isLinked())
        {
            // A frame block no portal was formed from is only a building block, and says nothing
            if (core.isBroken())
                tag.putString("unlinked", "broken");
            else if (!core.isFormed())
                tag.putString("unlinked", "incomplete");
            else if (!core.canBeLinked())
                tag.putString("unlinked", "blocked");
            else
                tag.putString("unlinked", "unlinked");
            return;
        }

        tag.putBoolean("dark", core.isDark());
        tag.putInt("power", core.getPower().ordinal());
        if (!core.isFarSideLoaded())
            tag.putBoolean("far_unloaded", true);
    }

    /**
     * @return the core looked at, or the core a frame belongs to, a linked one first
     */
    private static PortalFrameCoreTile coreOf(BlockAccessor accessor)
    {
        if (accessor.getBlockEntity() instanceof PortalFrameCoreTile core)
            return core;
        if (!(accessor.getBlockEntity() instanceof PortalFrameTile frame))
            return null;
        PortalFrameCoreTile unlinked = null;
        for (var pos : frame.getLinkedCores())
        {
            var core = accessor.getLevel().getBlockEntity(pos, VoidHeartTiles.PORTAL_FRAME_CORE);
            if (core.isEmpty())
                continue;
            if (core.get().isLinked())
                return core.get();
            if (unlinked == null)
                unlinked = core.get();
        }
        return unlinked;
    }

    public static class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            var unlinked = data.getString("unlinked");
            if (unlinked.isPresent())
            {
                tooltip.add(Component.translatable(MODID + ".jade.portal." + unlinked.get())
                        .withStyle(unlinked.get().equals("unlinked") ? ChatFormatting.YELLOW : ChatFormatting.RED));
                return;
            }
            if (!data.contains("dark"))
                return;

            if (data.getBooleanOr("dark", false))
                tooltip.add(Component.translatable(MODID + ".jade.portal.dark").withStyle(ChatFormatting.RED));
            else if (MachinePower.byOrdinal(data.getIntOr("power", 0)).isStarved())
                tooltip.add(Component.translatable(MODID + ".jade.portal.failing").withStyle(ChatFormatting.YELLOW));
            else
                tooltip.add(Component.translatable(MODID + ".jade.portal.open", MachineEnergyBalance.PORTAL_HOLD).withStyle(ChatFormatting.GRAY));
            if (data.getBooleanOr("far_unloaded", false))
                tooltip.add(Component.translatable(MODID + ".jade.portal.far_unloaded").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid()
        {
            return PORTAL_CORE;
        }
    }
}
