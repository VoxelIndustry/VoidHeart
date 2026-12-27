package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Jade hand-off for the Scorpion Dock, called through EnergyJade: how the one on it fills. Every piece of the plate says what its middle knows. */
public final class ScorpionJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "scorpion_dock");

    private ScorpionJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), ScorpionDockBlock.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), ScorpionDockBlock.class);
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            BlockPos middle = ScorpionDockBlock.middle(accessor.getPosition(), accessor.getBlockState());
            if (!(accessor.getLevel().getBlockEntity(middle) instanceof ScorpionDockTile dock))
                return;
            var docked = dock.docked();
            tag.putInt("percent", docked == null ? -1 : (int) (docked.charged() * 100));
            tag.putInt("power", dock.power().ordinal());
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }

    public static class Client implements IBlockComponentProvider
    {
        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            if (!data.contains("percent"))
                return;
            int percent = data.getIntOr("percent", -1);
            var says = percent < 0 ? "empty" : switch (MachinePower.byOrdinal(data.getIntOr("power", 0)))
            {
                case IDLE -> "full";
                case POWERED -> "filling";
                case WEAK -> "weak";
                case UNPOWERED -> "unpowered";
            };
            tooltip.add(Component.translatable(MODID + ".jade.scorpion_dock." + says, percent));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
