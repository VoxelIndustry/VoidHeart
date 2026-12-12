package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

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

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Jade hand-off for the Contravoid Pylon, called through EnergyJade. It says whether it deploys, stands or folds, and when its draw goes unmet.
 */
public final class PylonJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "contravoid_pylon");

    private PylonJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), ContravoidPylonTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), ContravoidPylonBlock.class);
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof ContravoidPylonTile pylon))
                return;
            tag.putInt("stage", pylon.rise().stage().ordinal());
            tag.putInt("power", pylon.power().ordinal());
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
            if (!data.contains("stage"))
                return;
            var stages = PylonRise.Stage.values();
            var stage = stages[Math.clamp(data.getIntOr("stage", 0), 0, stages.length - 1)];
            var power = MachinePower.byOrdinal(data.getIntOr("power", 0));
            boolean starved = power.isStarved() && stage != PylonRise.Stage.FOLDING;
            // Up but starved, its field is wavering or down, which the power line says alone
            if (!(starved && stage == PylonRise.Stage.UP))
                tooltip.add(Component.translatable(MODID + ".jade.contravoid_pylon." + stage.name().toLowerCase(Locale.ROOT)));
            if (starved)
                tooltip.add(Component.translatable(MODID + ".jade.contravoid_pylon." + (power == MachinePower.WEAK ? "weak" : "unpowered")));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
