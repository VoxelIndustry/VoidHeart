package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.JadeUI;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Jade hand-off for a conquest portal, called through EnergyJade: what its core is at, told of any part of it. */
public final class GateJade
{
    private static final Identifier GATE = Identifier.fromNamespaceAndPath(MODID, "conquest_core");

    private GateJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        var server = new Server();
        registration.registerBlockDataProvider(server, ConquestFrameBlock.class);
        registration.registerBlockDataProvider(server, ConquestVeilBlock.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        var told = new Told();
        registration.registerBlockComponent(told, ConquestFrameBlock.class);
        registration.registerBlockComponent(told, ConquestVeilBlock.class);
        registration.registerBlockIcon(told, ConquestFrameBlock.class);
        registration.registerBlockIcon(told, ConquestVeilBlock.class);
    }

    private static final class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            var core = Gates.of(accessor.getLevel(), accessor.getPosition());
            if (core == null)
                return;
            tag.store("told", ComponentSerialization.CODEC, GateTelling.told(core));
            tag.putBoolean("troubled", GateTelling.state(core).troubled());
            tag.putBoolean("share", core.hold() != null && core.hold().sharesOf(accessor.getPlayer().getUUID()) > 0);
        }

        @Override
        public Identifier getUid()
        {
            return GATE;
        }
    }

    private static final class Told implements IBlockComponentProvider
    {
        @Override
        public Element getIcon(BlockAccessor accessor, IPluginConfig config, Element icon)
        {
            return JadeUI.item(new ItemStack(GateContent.CORE));
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config)
        {
            var data = accessor.getServerData();
            var color = data.getBooleanOr("troubled", false) ? ChatFormatting.RED : ChatFormatting.GRAY;
            data.read("told", ComponentSerialization.CODEC).ifPresent(told -> tooltip.add(told.copy().withStyle(color)));
            if (data.getBooleanOr("share", false))
                tooltip.add(Gates.told("share.waits").copy().withStyle(ChatFormatting.GOLD));
        }

        @Override
        public Identifier getUid()
        {
            return GATE;
        }
    }
}
