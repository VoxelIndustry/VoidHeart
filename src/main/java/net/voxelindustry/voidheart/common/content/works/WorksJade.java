package net.voxelindustry.voidheart.common.content.works;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.util.ProfileUtil;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Who an Officiant works for, the station it serves, and what it is doing: idle, laying a craft out, or waiting on its station.
 */
public final class WorksJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "officiant");

    private WorksJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), OfficiantTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), OfficiantBlock.class);
    }

    private static final class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof OfficiantTile officiant) || !(accessor.getLevel() instanceof ServerLevel level))
                return;
            var owner = officiant.getOwner();
            if (owner != null)
                ProfileUtil.cachedName(level.getServer(), owner).ifPresent(name -> tag.putString("owner", name));

            var kind = officiant.stationKind();
            tag.putString("station", officiant.servesLine() ? "line" : kind == null ? "" : kind.name().toLowerCase(Locale.ROOT));
            tag.putString("energy", officiant.energy().name().toLowerCase(Locale.ROOT));
            var blocker = officiant.blocker();
            if (blocker != null)
                tag.putString("blocker", blocker.name().toLowerCase(Locale.ROOT));
            var claim = officiant.getClaim();
            if (claim == null || owner == null)
                return;
            var serving = officiant.servingKey();
            var recipes = WorksCatalogues.of(level.getServer(), serving, officiant.orderer(), PocketHoard.get(level.getServer()).of(serving)).byId(claim.recipe());
            tag.putString("making", recipes.isEmpty() ? claim.recipe() : recipes.getFirst().outputs().getFirst().item().toStack().getHoverName().getString());
            if (officiant.isLaying())
            {
                tag.putInt("step", officiant.layingStep());
                tag.putInt("steps", officiant.layingSteps());
            }
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    private static final class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("station"))
                return;
            data.getString("owner").ifPresent(name -> tooltip.add(Component.translatable(MODID + ".jade.officiant.owner", name).withStyle(ChatFormatting.GRAY)));
            if (accessor.getBlockEntity() instanceof OfficiantTile officiant && officiant.getWidenedTo() != null)
                tooltip.add(Component.translatable(MODID + ".jade.widened").withStyle(ChatFormatting.DARK_AQUA));
            data.getString("blocker").ifPresent(blocker -> tooltip.add(switch (blocker)
            {
                case "forbidden" -> Component.translatable(MODID + ".hoard.forbidden").withStyle(ChatFormatting.RED);
                case "station_busy" -> Component.translatable(MODID + ".jade.officiant.station_busy").withStyle(ChatFormatting.YELLOW);
                default -> Component.translatable(MODID + ".jade.officiant." + blocker).withStyle(ChatFormatting.RED);
            }));
            var station = data.getStringOr("station", "");
            if (station.isEmpty())
            {
                tooltip.add(Component.translatable(MODID + ".officiant.no_station").withStyle(ChatFormatting.YELLOW));
                return;
            }
            var stationName = Component.translatable(MODID + ".works.station." + station);
            var making = data.getString("making");
            if (making.isEmpty())
            {
                tooltip.add(Component.translatable(MODID + (station.equals("line") ? ".officiant.idle.line" : ".jade.officiant.idle"), stationName).withStyle(ChatFormatting.GRAY));
                var energy = data.getStringOr("energy", "ready");
                if (energy.equals("no_field"))
                    tooltip.add(Component.translatable(MODID + ".officiant.no_field").withStyle(ChatFormatting.RED));
                else if (energy.equals("gathering"))
                    tooltip.add(Component.translatable(MODID + ".officiant.gathering").withStyle(ChatFormatting.AQUA));
            }
            else if (data.contains("step"))
                tooltip.add(Component.translatable(MODID + ".jade.officiant.laying", making.get(), data.getIntOr("step", 0), data.getIntOr("steps", 0)));
            else
                tooltip.add(Component.translatable(MODID + ".jade.officiant.working", making.get(), stationName));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
