package net.voxelindustry.voidheart.common.content.creation;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Jade hand-off for the Stasis Field, called through EnergyJade: whether time slows in it, and how much it holds.
 */
public final class StasisFieldJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "stasis_field");

    private StasisFieldJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(new Server(), StasisFieldTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(new Client(), StasisFieldBlock.class);
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            if (!(accessor.getBlockEntity() instanceof StasisFieldTile field))
                return;
            tag.putBoolean("working", field.isWorking());
            tag.putInt("held", field.count());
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
            if (!data.contains("held"))
                return;
            tooltip.add(Component.translatable(MODID + ".jade.stasis_field." + (data.getBooleanOr("working", false) ? "working" : "idle"))
                    .withStyle(data.getBooleanOr("working", false) ? ChatFormatting.DARK_AQUA : ChatFormatting.GRAY));
            tooltip.add(Component.translatable(MODID + ".jade.stasis_field.held", data.getIntOr("held", 0), StasisBalance.CAPACITY));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
