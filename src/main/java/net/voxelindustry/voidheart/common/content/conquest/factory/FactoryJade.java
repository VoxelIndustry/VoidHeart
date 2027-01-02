package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterTelling;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Jade hand-off for a line, called through EnergyJade: what any part of a station is at, lacks and holds, and what a soldier is and whom it waits for. */
public final class FactoryJade
{
    private static final Identifier UID     = Identifier.fromNamespaceAndPath(MODID, "line_station");
    private static final Identifier SOLDIER = Identifier.fromNamespaceAndPath(MODID, "soldier");

    private FactoryJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), StationBlock.class);
        registration.registerEntityDataProvider(new SquadServer(), Soldier.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), StationBlock.class);
        registration.registerEntityComponent(new Body(), Soldier.class);
    }

    private static final class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            var station = StationBlock.tileOf(accessor.getLevel(), accessor.getPosition());
            if (station != null && accessor.getLevel() instanceof ServerLevel level)
                tag.store("told", ComponentSerialization.CODEC.listOf(), LineTelling.told(level, station));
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
            accessor.getServerData().read("told", ComponentSerialization.CODEC.listOf()).ifPresent(lines -> lines.forEach(tooltip::add));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    private static final class SquadServer implements IServerDataProvider<EntityAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, EntityAccessor accessor)
        {
            if (accessor.getEntity() instanceof Soldier soldier && accessor.getLevel() instanceof ServerLevel level)
                tag.store("told", ComponentSerialization.CODEC, MusterTelling.told(level, soldier));
        }

        @Override
        public Identifier getUid()
        {
            return SOLDIER;
        }
    }

    private static final class Body implements IEntityComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config)
        {
            if (!(accessor.getEntity() instanceof Soldier soldier))
                return;
            var design = soldier.design();
            tooltip.add(SoldierScoreItem.kind(design).copy().withStyle(ChatFormatting.GRAY));
            if (!design.parts().isEmpty())
                tooltip.add(ComponentUtils.formatList(design.parts(), Component.literal(", "), part -> Component.translatable(part.translationKey())).withStyle(ChatFormatting.GRAY));
            accessor.getServerData().read("told", ComponentSerialization.CODEC).ifPresent(tooltip::add);
        }

        @Override
        public Identifier getUid()
        {
            return SOLDIER;
        }
    }
}
