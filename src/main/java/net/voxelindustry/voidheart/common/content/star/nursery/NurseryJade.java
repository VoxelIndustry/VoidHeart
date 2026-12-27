package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Jade hand-off for the nursery, called through EnergyJade: any block of it tells how its star fares, and a sluice whether a signal holds it shut.
 */
public final class NurseryJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "nursery");
    private static final Server     SERVER = new Server();
    private static final Client     CLIENT = new Client();

    private NurseryJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(SERVER, NurseryPartBlock.class);
        registration.registerBlockDataProvider(SERVER, NurseryMouthBlock.class);
        registration.registerBlockDataProvider(SERVER, KindlingLanceTile.class);
        registration.registerBlockDataProvider(SERVER, NurserySluiceTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(CLIENT, NurseryPartBlock.class);
        registration.registerBlockComponent(CLIENT, NurseryMouthBlock.class);
        registration.registerBlockComponent(CLIENT, KindlingLanceBlock.class);
    }

    private static @Nullable KindlingLanceTile lanceOf(BlockAccessor accessor)
    {
        if (accessor.getBlockEntity() instanceof KindlingLanceTile lance)
            return lance;
        var state = accessor.getBlockState();
        return state.is(NurseryContent.NURSERY_MOUTH) ? NurseryMouthBlock.lanceOf(accessor.getLevel(), accessor.getPosition(), state)
                : NurseryPartBlock.lanceOf(accessor.getLevel(), accessor.getPosition(), state);
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            var lance = lanceOf(accessor);
            if (lance == null || !(accessor.getLevel() instanceof ServerLevel level))
                return;
            tag.store("told", ComponentSerialization.CODEC.listOf(), lance.tell(level));
            if (accessor.getBlockEntity() instanceof NurserySluiceTile sluice && sluice.isShut())
                tag.putBoolean("shut", true);
            if (accessor.getBlockEntity() instanceof NurserySluiceTile && lance.awaitsBreeding(level))
                tag.putBoolean("unlearned", true);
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
            data.read("told", ComponentSerialization.CODEC.listOf()).ifPresent(lines -> lines.forEach(tooltip::add));
            if (data.getBooleanOr("shut", false))
                tooltip.add(Component.translatable(MODID + ".nursery.sluice_shut").withStyle(ChatFormatting.GRAY));
            if (data.getBooleanOr("unlearned", false))
                tooltip.add(Component.translatable(MODID + ".nursery.unlearned").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
