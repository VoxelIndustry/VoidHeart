package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
 * Jade hand-off for the Abyss Well, called through EnergyJade: any block of it says what keeps it from forming, what it is doing and what it lacks.
 */
public final class WellJade
{
    private static final Identifier UID = Identifier.fromNamespaceAndPath(MODID, "abyss_well");
    private static final Server     SERVER = new Server();
    private static final Client     CLIENT = new Client();

    private WellJade()
    {
    }

    public static void register(IWailaCommonRegistration registration)
    {
        registration.registerBlockDataProvider(SERVER, WellPartBlock.class);
        registration.registerBlockDataProvider(SERVER, WellHeartTile.class);
        registration.registerBlockDataProvider(SERVER, WellThroatTile.class);
    }

    public static void registerClient(IWailaClientRegistration registration)
    {
        registration.registerBlockComponent(CLIENT, WellPartBlock.class);
        registration.registerBlockComponent(CLIENT, WellHeartBlock.class);
    }

    private static @Nullable WellHeartTile heartOf(BlockAccessor accessor)
    {
        if (accessor.getBlockEntity() instanceof WellHeartTile heart)
            return heart;
        return accessor.getBlock() instanceof WellPartBlock part && accessor.getLevel() instanceof ServerLevel level
                ? WellHeartTile.heartOf(level, accessor.getPosition(), part.kind()) : null;
    }

    public static class Server implements IServerDataProvider<BlockAccessor>
    {
        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor)
        {
            var heart = heartOf(accessor);
            if (heart == null)
                return;
            tag.putInt("problem", heart.problem().ordinal());
            tag.putInt("phase", heart.search().phase().ordinal());
            tag.putInt("lack", heart.lack().ordinal());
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
            if (!data.contains("phase"))
                return;
            var problem = WellHeartTile.Problem.byOrdinal(data.getIntOr("problem", 0));
            if (problem != WellHeartTile.Problem.NONE)
            {
                tooltip.add(Component.translatable(problem.key()).withStyle(ChatFormatting.RED));
                return;
            }
            var lack = WellHeartTile.Lack.byOrdinal(data.getIntOr("lack", 0));
            var line = Component.translatable(WellHeartTile.statusKey(WellSearch.Phase.byOrdinal(data.getIntOr("phase", 0)), lack));
            tooltip.add(lack == WellHeartTile.Lack.NOTHING ? line : line.withStyle(ChatFormatting.RED));
        }

        @Override
        public Identifier getUid()
        {
            return UID;
        }
    }
}
