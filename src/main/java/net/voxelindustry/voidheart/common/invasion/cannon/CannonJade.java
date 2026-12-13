package net.voxelindustry.voidheart.common.invasion.cannon;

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

/**
 * Jade hand-off for the Contravoid Cannon, called through EnergyJade: what it is set to fire on, whether it fires, the Contravoid it holds, and when its
 * draw goes unmet.
 */
public final class CannonJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "contravoid_cannon");

    private CannonJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), ContravoidCannonTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), ContravoidCannonBlock.class);
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof ContravoidCannonTile cannon))
                return;
            tag.putInt("target", cannon.target().ordinal());
            tag.putBoolean("firing", cannon.isFiring());
            tag.putInt("contravoid", cannon.contravoid());
            tag.putInt("power", cannon.power().ordinal());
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
            if (!data.contains("target"))
                return;
            var target = CannonTarget.byOrdinal(data.getIntOr("target", 0));
            tooltip.add(Component.translatable(MODID + ".jade.contravoid_cannon.target", Component.translatable(MODID + ".contravoid_cannon.target_name." + target.key())));
            if (data.getBooleanOr("firing", false))
                tooltip.add(Component.translatable(MODID + ".jade.contravoid_cannon.firing"));
            int contravoid = data.getIntOr("contravoid", 0);
            tooltip.add(Component.translatable(MODID + ".jade.contravoid_cannon." + (contravoid < CannonBalance.CONTRAVOID_PER_TICK ? "dry"
                    : contravoid < CannonBalance.CONTRAVOID_TANK / 2 ? "low" : "full")));
            var power = MachinePower.byOrdinal(data.getIntOr("power", 0));
            if (power.isStarved())
                tooltip.add(Component.translatable(MODID + ".jade.contravoid_cannon." + (power == MachinePower.WEAK ? "weak" : "unpowered")));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
